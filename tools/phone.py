#!/usr/bin/env python3
"""Hands and eyes on a virtual phone: touching, looking, taking pictures, and the pretend player's log."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET
OUT = "shots"; os.makedirs(OUT, exist_ok=True); PK = "com.alonmeller.tapephone"; log = open(f"{OUT}/steps.txt", "w"); bad = []
def sh(*a, t=90, raw=False):
    try: r = subprocess.run(["adb"] + list(a), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=t)
    except subprocess.TimeoutExpired: return b"" if raw else "TIMEOUT"
    return r.stdout if raw else r.stdout.decode("utf-8", "replace").strip()
def say(*a): s = " ".join(str(x) for x in a); print(s, flush=True); log.write(s + "\n"); log.flush()
def check(ok, what): say("PASS" if ok else "FAIL", what); ok or bad.append(what)
n = [0]
def shot(name): n[0] += 1; open(f"{OUT}/{n[0]:02d}_{name}.png", "wb").write(sh("exec-out", "screencap", "-p", raw=True))
def dump():
    for _ in range(3):
        o = sh("shell", "uiautomator", "dump", "/sdcard/u.xml"); x = sh("exec-out", "cat", "/sdcard/u.xml", raw=True)
        try: return ET.fromstring(x)
        except ET.ParseError: say("dump retry", o[:200]); time.sleep(1)
    return None
def nodes(r): return [] if r is None else list(r.iter("node"))
def box(e): return [int(v) for v in re.findall(r"-?\d+", e.get("bounds"))]
def find(text=None, desc=None, pkg=None, cls=None, r=None, exact=True):
    for e in nodes(r if r is not None else dump()):
        t, d = e.get("text", ""), e.get("content-desc", "")
        if pkg and e.get("package") != pkg: continue
        if cls and cls not in e.get("class", ""): continue
        if text is not None and not (t == text if exact else text in t): continue
        if desc is not None and not (d == desc if exact else desc in d): continue
        return box(e)
def tap(b, fx=.5, fy=.5): sh("shell", "input", "tap", str(int(b[0] + (b[2] - b[0]) * fx)), str(int(b[1] + (b[3] - b[1]) * fy)))
def player(): return [l for l in sh("logcat", "-d", "-s", "FakePlayer:I").splitlines() if "FakePlayer" in l]
def size(): return [int(v) for v in re.findall(r"\d+", sh("shell", "wm", "size"))[-2:]]
SW, SH = size()
def swipe(x1, y1, x2, y2, ms): sh("shell", "input", "swipe", str(int(x1)), str(int(y1)), str(int(x2)), str(int(y2)), str(ms))
def pref(k, f="tapephone"): m = re.search(rf'name="{k}"[^>]*?(?:value="([^"]*)"|>([^<]*)<)', sh("shell", "cat", f"/data/data/{PK}/shared_prefs/{f}.xml")); return None if m is None else m.group(1) or m.group(2)
TABS = ("טייפ", "קסטה", "צבע", "אור", "מדבקות", "זכוכית", "כרטיס", "עוד")
def tab(t):
    """Opens one of the tape tabs, pulling the strip sideways when it is out of sight."""
    for _ in range(4):
        r = dump(); seen = {q: find(desc=q, r=r) for q in TABS}; b = seen[t]
        if b and b[2] - b[0] > SW * .05: tap(b); time.sleep(3.2); return True
        on = [q for q in TABS if seen[q]]
        if not on: return False
        y = sum(seen[on[0]][1::2]) / 2; later = TABS.index(t) > TABS.index(on[len(on) // 2]); swipe(SW * (.25 if later else .75), y, SW * (.75 if later else .25), y, 300); time.sleep(1)
    return False
MM = SW / 72; MM = SH / 148.4 if SH < 148.4 * MM else MM; TALL = min(SH / MM, 187.2); CUT = (187.2 - TALL) / 3; X0 = (SW - 72 * MM) / 2; Y0 = (SH - TALL * MM) / 2
def wy(v):
    c = 0
    for a, b in ((14.5, 27.5), (124.5, 137.5), (146.5, 159.5)): m = (a + b) / 2; c += CUT if v >= m + CUT / 2 else max(0, v - (m - CUT / 2))
    return Y0 + (v - c) * MM
def press(x, y): sh("shell", "input", "tap", str(int(X0 + x * MM)), str(int(wy(y))))
KEY = {"prev": (9.8, 171), "play": (22.9, 171), "pause": (36, 171), "next": (49.1, 171), "eject": (62.2, 171)}
def front():
    o = sh("shell", "dumpsys", "activity", "activities"); m = re.search(r"topResumedActivity[=:]\s*ActivityRecord\{\S+ \S+ (\S+?)/(\S+)", o) or re.search(r"[rR]esumedActivity[=:]\s*ActivityRecord\{\S+ \S+ (\S+?)/(\S+)", o); return "" if m is None else m.group(2).rstrip("}").split(".")[-1]
def pinned(): return re.search(r"[mM]ode=pinned", sh("shell", "dumpsys", "activity", "activities")) is not None
def wait(f, s=15, step=.5):
    t = time.time()
    while time.time() - t < s:
        if f(): return True
        time.sleep(step)
    return False
def music(): m = re.search(r"volume is (\d+)", sh("shell", "cmd", "media_session", "volume", "--stream", "3", "--get")); return -1 if m is None else int(m.group(1))
def shut():
    """Closes the card on the home screen with its own button."""
    for q in ("לסגור", "סגירה", "לסגור את הכרטיס"):
        b = find(desc=q)
        if b: tap(b); time.sleep(1.5); return True
    return False
def home():
    """Goes to the home screen page that holds the widget, and returns what is on it."""
    sh("shell", "input", "keyevent", "HOME"); time.sleep(1.6)
    for d in (0, 1, 1, -1, -1, -1, 1, 1):
        if d: swipe(SW * (.18 if d > 0 else .82), SH * .62, SW * (.82 if d > 0 else .18), SH * .62, 260); time.sleep(1.8)
        r = dump()
        if find(desc="ניגון", r=r) or find(text="ניגון", r=r): return r
    return dump()
def burst(name, k=8):
    sh("shell", f"for i in $(seq 1 {k}); do screencap -p /sdcard/b$i.png; done", t=60)
    for i in range(1, k + 1): sh("pull", f"/sdcard/b{i}.png", f"{OUT}/{name}_{i}.png")
def fake(**k): a = ["shell", "am", "start", "-n", "com.example.fakeplayer/.FakeActivity"]; [a.extend(["--ez" if isinstance(v, bool) else "--ei", x, str(v).lower()]) for x, v in k.items()]; sh(*a); time.sleep(1.5)

# ---- the shop, with the sample catalogue on this computer
PORT = 8099; srv = None
def catalogue(on):
    global srv
    if on and srv is None: srv = subprocess.Popen([sys.executable, "test/catalog/server.py", str(PORT)], stdout=open(f"{OUT}/catalog.txt", "a"), stderr=subprocess.STDOUT); time.sleep(1); say("reverse", sh("reverse", f"tcp:{PORT}", f"tcp:{PORT}"))
    elif not on and srv is not None: srv.terminate(); srv.wait(); srv = None
def albums(): return [(box(e), e.get("content-desc")) for e in nodes(dump()) if e.get("package") == PK and re.search(r", (19|20)\d\d$", e.get("content-desc", ""))]
def rows(): return [e.get("content-desc") for e in nodes(dump()) if e.get("package") == PK and "View" in e.get("class", "") and e.get("content-desc")]
def card(name):
    for e in nodes(dump()):
        if e.get("package") == PK and e.get("content-desc") == name and "EditText" not in e.get("class", ""): return box(e)
def enter(name, more=1):
    b = card(name)
    if b is None: return []
    tap(b, .5, .3); wait(lambda: len(albums()) > more, 25, 1); time.sleep(4); return albums()
def jump(at, name):
    """Touches a letter on the post and goes down through the cards until the name is there."""
    b = find(desc="קפיצה לאות")
    if b: tap(b, .5, at); time.sleep(1.2)
    for _ in range(16):
        if card(name): return True
        swipe(SW * .5, SH * .72, SW * .5, SH * .42, 500); time.sleep(.7)
    return False
def over(v): sh("shell", "appops", "set", PK, "SYSTEM_ALERT_WINDOW", v)
def into(a, tag):
    """Takes an album off the shelf while the camera runs, and waits until the player is asked for it."""
    c = len(player()); rec = subprocess.Popen(["adb", "shell", f"sleep .7; input tap {(a[0] + a[2]) // 2} {(a[1] + a[3]) // 2}"]); burst(tag, 24); rec.wait(timeout=60); got = wait(lambda: any("asked for" in x for x in player()[c:]), 10); say(*player()[c:][:3]); return got

# ---- beginning and end
def boot(*apks):
    """Installs the apps and quiets everything that could cover the screen."""
    say(sh("shell", "getprop", "ro.build.version.release"), sh("shell", "wm", "size"), sh("shell", "wm", "density"), sh("shell", "getprop", "persist.sys.locale"))
    for a in apks: say(sh("install", "-r", "-g", a).splitlines()[-1:])
    sh("logcat", "-c"); sh("shell", "settings", "put", "global", "hide_error_dialogs", "1"); sh("shell", "settings", "put", "secure", "immersive_mode_confirmations", "confirmed"); sh("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS"); say("apps", [l[8:] for l in sh("shell", "pm", "list", "packages").splitlines() if re.search("youtube|spotify|music|podcast", l)])
def pin():
    """Puts the widget on the home screen with the app's own button."""
    b = find(desc="להוסיף למסך הבית"); check(b is not None, "add button exists")
    if b: tap(b); time.sleep(3); shot("pin_dialog")
    r = dump(); p = None
    for e in nodes(r):
        t = e.get("text", "") + e.get("content-desc", "")
        if e.get("package") != PK and e.get("clickable") == "true" and re.search(r"Add to home|הוספה למסך|הוסף למסך|הוספה אוט|Add automatically|ADD", t, re.I): p = box(e)
    say("pin button", p)
    if p: tap(p); time.sleep(3)
PARTS = ("הקודם", "ניגון", "השהיה", "הבא", "התא הנסתר", "מסך מלא", "שולחן העיצוב")
def parts(r): k = {d: find(desc=d, r=r) for d in PARTS}; say("widget parts", k); return k
def finish():
    """Reads the log for crashes and ends with the verdict."""
    lc = sh("logcat", "-d", "-v", "brief", t=60); open(f"{OUT}/logcat.txt", "w").write(lc); crash = [l for l in lc.splitlines() if re.search(r"FATAL EXCEPTION|ANR in " + re.escape(PK), l)]; ours = [l for l in lc.splitlines() if "Tapephone" in l or "couldn't add widget" in l.lower() or "RemoteViews" in l and "rror" in l or "ActionException" in l]; say("crash lines", crash[:10]); say("our warnings\n" + "\n".join(ours[:40])); check(not crash, "no crash"); i = lc.find("FATAL EXCEPTION")
    if i >= 0: say(lc[i - 200:i + 3500])
    say("vibrations " + " | ".join(x.strip()[:200] for x in sh("shell", "dumpsys", "vibrator_manager").splitlines() if PK in x)[-900:]); say(sh("shell", "dumpsys", "meminfo", PK)[:1800]); say("RESULT", "FAILED: " + "; ".join(bad) if bad else "all passed"); sys.exit(1 if bad else 0)
