#!/usr/bin/env python3
"""Builds the app without Gradle: resources -> java -> dex -> aligned and signed APK.

  python3 tools/build.py [app folder] [output.apk]

With ANDROID_HOME set it uses the official SDK. The signing key is read from signing/ (kept out of the repository);
without one, a throwaway test key is made. With TAPE_CATALOG set to an address, the app asks that address instead of
the real catalogue; the tests use it with test/catalog/server.py. Never set it for a build that somebody will use.
TAPE_APPLE and TAPE_SPOTIFY name the packages that the tests use in place of the two real music apps; same rule.
The app talks to Spotify through Spotify's own library, which needs Gson. Both are fetched from their GitHub
repositories once and checked; they are not kept in this repository.
With TAPE_LIGHT=1 the service that needs notification access is left out: Google Play Protect blocks apps that are
installed from a file and can ask for it. That edition hears whether music sounds and presses media keys.
"""
import glob, hashlib, os, re, shutil, struct, subprocess, sys, zipfile
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else f"{ROOT}/app"
OUT = os.path.abspath(sys.argv[2]) if len(sys.argv) > 2 else f"{ROOT}/build/tapephone.apk"
B = f"{ROOT}/build/{os.path.basename(APP)}"; MIN, TARGET = "31", "34"
SDK = os.environ.get("ANDROID_HOME"); T = os.environ.get("TP_TOOLS", "/home/claude/tools")
def newest(p): return sorted(glob.glob(p), key=lambda s: [int(x) if x.isdigit() else 0 for x in os.path.basename(s).replace("-", ".").split(".")])[-1]
if SDK:
    bt = newest(f"{SDK}/build-tools/3*"); AAPT = [f"{bt}/aapt2"]; D8 = [f"{bt}/d8"]; JAR = f"{SDK}/platforms/android-{os.environ.get('TP_API', '34')}/android.jar"
else:
    bt = f"{T}/bundletool-1.18.3.jar"; AAPT = [f"{T}/aapt2.sh"]; D8 = ["java", "-cp", bt, "com.android.tools.r8.D8"]; JAR = "/home/claude/src_ext/android-platforms/android-34/android.jar"
def run(c, **k):
    r = subprocess.run(c, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, **k); o = "\n".join(l for l in r.stdout.splitlines() if "Picked up" not in l and "ld.so.preload" not in l and not l.startswith("Note:"))
    if o.strip(): print(o)
    if r.returncode: sys.exit("failed: " + " ".join(c)[:200])
def libs():
    """Spotify's remote library and Gson, as jars. Fetched once."""
    L = f"{ROOT}/build/libs"; spot, gson = f"{L}/spotify-app-remote.jar", f"{L}/gson.jar"; os.makedirs(L, exist_ok=True)
    if not os.path.exists(spot):
        aar = f"{L}/spotify.aar"; here = "/home/claude/spotify/android-sdk/app-remote-lib/spotify-app-remote-release-0.8.0.aar"
        if os.path.exists(here): shutil.copy(here, aar)
        else: run(["curl", "-fsSL", "--retry", "4", "-o", aar, "https://raw.githubusercontent.com/spotify/android-sdk/master/app-remote-lib/spotify-app-remote-release-0.8.0.aar"])
        assert hashlib.sha256(open(aar, "rb").read()).hexdigest() == "b5a6dd880eaf01f63a871cba9ef7af77c341f8a94ffc8fdf2e9021f9a9d4c198", "another file than expected"
        with zipfile.ZipFile(aar) as z: open(spot, "wb").write(z.read("classes.jar"))
    if not os.path.exists(gson):
        src = "/home/claude/spotify/gson"
        if not os.path.isdir(src): src = f"{L}/gson-src"; shutil.rmtree(src, ignore_errors=True); run(["git", "-c", "advice.detachedHead=false", "clone", "-q", "--depth", "1", "--branch", "gson-parent-2.9.1", "https://github.com/google/gson", src])
        k = f"{L}/gson-build"; shutil.rmtree(k, ignore_errors=True); os.makedirs(f"{k}/src/com/google/gson/internal"); os.makedirs(f"{k}/out"); c = open(f"{src}/gson/src/main/java-templates/com/google/gson/internal/GsonBuildConfig.java").read().replace("${project.version}", "2.9.1"); open(f"{k}/src/com/google/gson/internal/GsonBuildConfig.java", "w").write(c)
        run(["javac", "-nowarn", "-Xlint:none", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-bootclasspath", JAR, "-d", f"{k}/out", f"{k}/src/com/google/gson/internal/GsonBuildConfig.java"] + glob.glob(f"{src}/gson/src/main/java/com/**/*.java", recursive=True))
        run([sys.executable, f"{ROOT}/tools/strip_params.py"] + glob.glob(f"{k}/out/**/*.class", recursive=True))
        with zipfile.ZipFile(gson, "w", zipfile.ZIP_DEFLATED) as z:
            for f in sorted(glob.glob(f"{k}/out/**/*.class", recursive=True)): z.write(f, os.path.relpath(f, f"{k}/out"))
    return [spot, gson]
def align(src, dst):
    zi = zipfile.ZipFile(src); raw = open(src, "rb").read()
    with open(dst, "wb") as f:
        cd = b""; n = 0
        for i in zi.infolist():
            nl, el = struct.unpack("<HH", raw[i.header_offset + 26:i.header_offset + 30]); at = i.header_offset + 30 + nl + el; data = raw[at:at + i.compress_size]; name = i.filename.encode(); off = f.tell(); extra = b"\0" * ((-(off + 30 + len(name))) % 4) if i.compress_type == 0 else b""; dd = (1 << 9) | (1 << 5) | 1
            f.write(struct.pack("<IHHHHHIIIHH", 0x04034b50, 20, 0x800, i.compress_type, 0, dd, i.CRC, i.compress_size, i.file_size, len(name), len(extra)) + name + extra + data)
            cd += struct.pack("<IHHHHHHIIIHHHHHII", 0x02014b50, 20, 20, 0x800, i.compress_type, 0, dd, i.CRC, i.compress_size, i.file_size, len(name), 0, 0, 0, 0, 0, off) + name; n += 1
        o = f.tell(); f.write(cd); f.write(struct.pack("<IHHHHIIH", 0x06054b50, 0, 0, n, n, len(cd), o, 0))
def main():
    for d in ("gen", "classes", "dex"): shutil.rmtree(f"{B}/{d}", ignore_errors=True); os.makedirs(f"{B}/{d}")
    man, java = f"{APP}/AndroidManifest.xml", f"{APP}/src"; other = os.environ.get("TAPE_CATALOG")
    if os.environ.get("TAPE_LIGHT") and os.path.basename(APP) == "app":
        t = open(man, encoding="utf-8").read(); n = re.sub(r'\s*<service android:name="\.TapeListener".*?</service>', "", t, flags=re.S); n = re.sub(r'\s*<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />', "", n); assert n != t and "NotificationListener" not in n and "NOTIFICATION_LISTENER" not in n; man = f"{B}/AndroidManifest.xml"; open(man, "w", encoding="utf-8").write(n); print("edition without notification access")
    if other and os.path.basename(APP) == "app":
        shutil.rmtree(f"{B}/src", ignore_errors=True); shutil.copytree(java, f"{B}/src"); java = f"{B}/src"; f = glob.glob(f"{java}/**/Catalog.java", recursive=True)[0]; t = open(f, encoding="utf-8").read(); assert t.count('"https://itunes.apple.com/"') == 1; open(f, "w", encoding="utf-8").write(t.replace('"https://itunes.apple.com/"', f'"{other}"'))
        f = glob.glob(f"{java}/**/Spot.java", recursive=True)[0]; t = open(f, encoding="utf-8").read(); assert t.count('"https://accounts.spotify.com/api/token"') == 1 and t.count('"https://api.spotify.com/v1/"') == 1; open(f, "w", encoding="utf-8").write(t.replace('"https://accounts.spotify.com/api/token"', f'"{other}spotify/token"').replace('"https://api.spotify.com/v1/"', f'"{other}spotify/v1/"').replace('"https://accounts.spotify.com/authorize"', f'"{other}spotify/authorize"'))
        f = glob.glob(f"{java}/**/Apps.java", recursive=True)[0]; t = open(f, encoding="utf-8").read()
        for name, real in (("TAPE_APPLE", "com.apple.android.music"), ("TAPE_SPOTIFY", "com.spotify.music")):
            if os.environ.get(name): t = t.replace(f'"{real}"', f'"{os.environ[name]}"'); print("TEST BUILD:", real, "is", os.environ[name])
        open(f, "w", encoding="utf-8").write(t)
        if os.environ.get("TAPE_SPOTIFY"): os.makedirs(f"{java}/com/spotify"); d = open(f"{ROOT}/test/locator/DebugSpotifyLocator.java", encoding="utf-8").read().replace("com.alonmeller.tapephone.BuildFlags.SPOT", f'"{os.environ["TAPE_SPOTIFY"]}"'); open(f"{java}/com/spotify/DebugSpotifyLocator.java", "w", encoding="utf-8").write(d)
        t = open(man, encoding="utf-8").read(); man = f"{B}/AndroidManifest.xml"; open(man, "w", encoding="utf-8").write(t.replace("<application ", '<application android:usesCleartextTraffic="true" ', 1)); print("TEST BUILD: the catalogue is", other)
    run(AAPT + ["compile", "--dir", f"{APP}/res", "-o", f"{B}/res.zip"]); c = AAPT + ["link", "-I", JAR, "--manifest", man, "-o", f"{B}/base.apk", "--java", f"{B}/gen", "--min-sdk-version", MIN, "--target-sdk-version", TARGET, "--auto-add-overlay", "-0", "wav", "-0", "ttf", "-0", "webp"]
    if os.path.isdir(f"{APP}/assets"): c += ["-A", f"{APP}/assets"]
    run(c + [f"{B}/res.zip"]); src = glob.glob(f"{java}/**/*.java", recursive=True) + glob.glob(f"{B}/gen/**/*.java", recursive=True)
    lib = libs() if os.path.basename(APP) == "app" else []
    run(["javac", "-nowarn", "-Xlint:-options", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-bootclasspath", f"{ROOT}/tools/stubs:{JAR}", "-d", f"{B}/classes"] + (["-classpath", ":".join(lib)] if lib else []) + src)
    cls = glob.glob(f"{B}/classes/**/*.class", recursive=True); run([sys.executable, f"{ROOT}/tools/strip_params.py"] + cls); run(D8 + ["--release", "--min-api", MIN, "--lib", JAR, "--output", f"{B}/dex"] + cls + lib); shutil.copy(f"{B}/base.apk", f"{B}/raw.apk")
    with zipfile.ZipFile(f"{B}/raw.apk", "a", zipfile.ZIP_DEFLATED) as z:
        for d in sorted(glob.glob(f"{B}/dex/*.dex")): z.write(d, os.path.basename(d))
    align(f"{B}/raw.apk", f"{B}/aligned.apk"); key = f"{ROOT}/signing/tapephone.p12"; pw = f"{ROOT}/signing/password.txt"
    if not os.path.exists(key):
        key = f"{ROOT}/build/test.p12"; pw = f"{ROOT}/build/test.txt"
        if not os.path.exists(key): open(pw, "w").write("testonly"); run(["keytool", "-genkeypair", "-keystore", key, "-storetype", "PKCS12", "-storepass:file", pw, "-alias", "tapephone", "-keyalg", "RSA", "-keysize", "2048", "-validity", "9000", "-dname", "CN=Test"])
    if SDK: run([f"{bt}/apksigner", "sign", "--ks", key, "--ks-pass", f"file:{pw}", "--ks-key-alias", "tapephone", "--out", OUT, f"{B}/aligned.apk"]); run([f"{bt}/apksigner", "verify", "-v", OUT])
    else:
        if not os.path.exists(f"{ROOT}/build/tools/SignApk.class"): os.makedirs(f"{ROOT}/build/tools", exist_ok=True); run(["javac", "-cp", bt, "-d", f"{ROOT}/build/tools", f"{ROOT}/tools/SignApk.java"])
        run(["java", "-cp", f"{bt}:{ROOT}/build/tools", "SignApk", f"{B}/aligned.apk", OUT, key, "tapephone", pw])
    print(OUT, os.path.getsize(OUT))
main()
