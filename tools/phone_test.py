#!/usr/bin/env python3
"""Drives the app on an emulator with a pretend player, takes pictures at every step and fails on any crash."""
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
def pref(k): m = re.search(rf'name="{k}"[^>]*?(?:value="([^"]*)"|>([^<]*)<)', sh("shell", "cat", f"/data/data/{PK}/shared_prefs/tapephone.xml")); return None if m is None else m.group(1) or m.group(2)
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
def front(): m = re.search(r"topResumedActivity[=:].*? (\S+)/(\S+)", sh("shell", "dumpsys", "activity", "activities")); return "" if m is None else m.group(2).rstrip("}").split(".")[-1]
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
    for d in (0, 1, 1, -1, -1, -1):
        if d: swipe(SW * (.18 if d > 0 else .82), SH * .62, SW * (.82 if d > 0 else .18), SH * .62, 200); time.sleep(1.4)
        r = dump()
        if find(desc="ניגון", r=r) or find(text="ניגון", r=r): return r
    return dump()
def burst(name, k=8):
    sh("shell", f"for i in $(seq 1 {k}); do screencap -p /sdcard/b$i.png; done", t=60)
    for i in range(1, k + 1): sh("pull", f"/sdcard/b{i}.png", f"{OUT}/{name}_{i}.png")
def fake(**k): a = ["shell", "am", "start", "-n", "com.example.fakeplayer/.FakeActivity"]; [a.extend(["--ez" if isinstance(v, bool) else "--ei", x, str(v).lower()]) for x, v in k.items()]; sh(*a); time.sleep(1.5)

say(sh("shell", "getprop", "ro.build.version.release"), sh("shell", "wm", "size"), sh("shell", "wm", "density"), sh("shell", "getprop", "persist.sys.locale"))
say(sh("install", "-r", "-g", "tapephone.apk")); say(sh("install", "-r", "-g", "fake.apk")); sh("logcat", "-c"); sh("shell", "settings", "put", "global", "hide_error_dialogs", "1"); sh("shell", "settings", "put", "secure", "immersive_mode_confirmations", "confirmed"); sh("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS"); say("apps", [l[8:] for l in sh("shell", "pm", "list", "packages").splitlines() if re.search("youtube|spotify|music|podcast", l)])
# 1. first run, before access is given
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(9); shot("first_run"); r = dump(); check(find(text="לחבר את המוזיקה", r=r) is not None, "setup card is shown before access")
sh("shell", "cmd", "notification", "allow_listener", f"{PK}/{PK}.TapeListener"); time.sleep(1); fake(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(5); shot("shop_step2")
# 2. put the widget on the home screen with the app's own button
b = find(desc="להוסיף למסך הבית"); check(b is not None, "add button exists")
if b: tap(b); time.sleep(3); shot("pin_dialog")
r = dump(); p = None
for e in nodes(r):
    t = e.get("text", "") + e.get("content-desc", "")
    if e.get("package") != PK and e.get("clickable") == "true" and re.search(r"Add to home|הוספה למסך|הוסף למסך|הוספה אוט|Add automatically|ADD", t, re.I): p = box(e)
say("pin button", p)
if p: tap(p); time.sleep(3)
r = home(); time.sleep(2); shot("home_widget"); PARTS = ("הקודם", "ניגון", "השהיה", "הבא", "התא הנסתר", "מסך מלא", "שולחן העיצוב"); k = {d: find(desc=d, r=r) for d in PARTS}; say("widget parts", k); check(all(k.values()), "widget is on the home screen with all its keys")
if all(k.values()):
    burst("reels", 5); c = len(player()); tap(k["הבא"]); time.sleep(.2); burst("next", 4); time.sleep(1); shot("next_done"); check(any("next" in l for l in player()[c:]), "next key reaches the player")
    c = len(player()); tap(k["השהיה"]); time.sleep(2); shot("paused"); check(any("pause" in l for l in player()[c:]), "pause key reaches the player")
    c = len(player()); tap(k["ניגון"]); time.sleep(2); shot("playing"); check(any("play" in l for l in player()[c:]), "play key reaches the player")
    L = k["התא הנסתר"]; hh = L[3] - L[1]; tape = [L[0], L[1] - int(hh * 7), L[2], L[1] - int(hh * 2)]
    tap(L); time.sleep(1.8); shot("drawer"); c = len(player()); sh("shell", "input", "tap", str(int(L[0] + (L[2] - L[0]) * .30)), str(int(L[1] - hh * .95))); time.sleep(1.5); shot("seek"); check(any("seek" in l for l in player()[c:]), "touching the bar seeks")
    fake(at=3); home(); time.sleep(2); burst("roll", 4); tap(L); time.sleep(1.2); shot("drawer_closed"); fake(at=0); home(); tap(tape); time.sleep(2); shot("card"); c = len(player()); tap(tape, .5, .75); time.sleep(2); shot("card_row"); check(any("item" in l for l in player()[c:]), "touching a song on the card plays it")
    check(shut(), "the card closes with its own button"); shot("card_closed"); rec = subprocess.Popen(["adb", "shell", "sleep 1; am start -n com.example.fakeplayer/.FakeActivity --ei at 6"]); burst("swap", 14); rec.wait(timeout=40); time.sleep(1); shot("other_album"); sh("shell", "input", "keyevent", "HOME"); home()
    # 3. full screen: the Walkman first, then the other places
    tap(k["מסך מלא"]); time.sleep(5); g = find(text="הבנתי"); g and tap(g); time.sleep(2); shot("walk"); check(front() == "FullActivity" and pref("place") in (None, "0"), "full screen opens on the Walkman")
    for key, word in (("next", "next"), ("prev", "previous"), ("pause", "pause"), ("play", "play")): c = len(player()); press(*KEY[key]); time.sleep(1.3); check(any(word in l for l in player()[c:]), f"Walkman key {key} reaches the player"); key == "pause" and shot("walk_paused")
    v0 = music(); swipe(X0 + 16 * MM, wy(9.3), X0 + 22.5 * MM, wy(9.3), 400); time.sleep(.6); v1 = music(); swipe(X0 + 22.5 * MM, wy(9.3), X0 + 10 * MM, wy(9.3), 400); time.sleep(.6); v2 = music(); say("volume", v0, v1, v2); check(v1 > v2 >= 0, "the slider changes the volume"); shot("walk_quiet")
    press(36, 75); time.sleep(1.5); shot("walk_card"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1.2); check(front() == "FullActivity", "back closes the card first"); c = subprocess.Popen(["adb", "shell", "sleep 1; am start -n com.example.fakeplayer/.FakeActivity --ei at 1"]); burst("lid", 16); c.wait(timeout=40); time.sleep(2); shot("walk_other_album")
    w, h = SW, SH; sh("shell", "am", "start", "-n", f"{PK}/.FullActivity"); time.sleep(3)
    for n_, s in enumerate(("desk", "beach", "street", "black", "home")): swipe(w * .9, h * .62, w * .1, h * .62, 400 if n_ != 2 else 120) if n_ == 0 else swipe(w * .9, h * .93, w * .1, h * .93, 400 if n_ != 2 else 120); time.sleep(3); shot("full_" + s); check(pref("place") == str(n_ + 1), f"swiping changes the place to {s}")
    swipe(w * .82, h * .34, w * .2, h * .345, 400); time.sleep(2); check(pref("place") == "0", "a drag that starts on the tape changes the place too"); shot("full_back_to_walk")
    swipe(w * .9, h * .62, w * .1, h * .62, 400); time.sleep(2); sh("shell", "settings", "put", "system", "accelerometer_rotation", "0"); sh("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(4); sh("emu", "sensor", "set", "acceleration", "9.8:0:0"); time.sleep(4); shot("full_landscape"); sh("emu", "sensor", "set", "acceleration", "0:9.8:0"); sh("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(3)
    sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5); shot("after_back")
# 3b. the shop: letters, a shelf, and an album that goes into the Walkman. The albums come from the sample catalogue on this computer.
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
    """Slides to a letter on the post and looks for a name behind it."""
    b = find(desc="קפיצה לאות")
    for d in (0, .03, -.03, .06, -.06):
        if b: tap(b, .5, at + d); time.sleep(1.2)
        for _ in range(4):
            if card(name): return True
            if d: break
            swipe(SW * .5, SH * .7, SW * .5, SH * .45, 400); time.sleep(1)
    return False
def into(a, tag):
    """Takes an album off the shelf while the camera runs, and waits until the player is asked for it."""
    c = len(player()); rec = subprocess.Popen(["adb", "shell", f"sleep .7; input tap {(a[0] + a[2]) // 2} {(a[1] + a[3]) // 2}"]); burst(tag, 24); rec.wait(timeout=60); got = wait(lambda: any("asked for" in x for x in player()[c:]), 10); say(*player()[c:][:3]); return got
catalogue(True)
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(4); shot("shop_he"); b = find(desc="קפיצה לאות"); check(b is not None, "letters are there")
if b: first = rows(); tap(b, .5, .62); time.sleep(1); check(rows() != first, "a letter jumps through the bin"); shot("shop_he_letter")
check(jump(.47, "כוורת"), "כוורת is in the bin"); shot("shop_he_k"); l = enter("כוורת"); say("albums", [x[1] for x in l]); shot("shelf_he"); check(len(l) == 3, "her three albums stand on the shelf")
if l:
    check(into(l[0][0], "fly"), "the album is asked for by name"); time.sleep(4); shot("walk_album"); check(front() == "FullActivity", "the Walkman is open with the album"); time.sleep(3); shot("walk_album_later")
    c = len(player()); press(*KEY["eject"]); time.sleep(.45); shot("ejecting"); time.sleep(2.5); check(front() == "MainActivity", "eject goes back to the shelf"); check(any("pause" in x for x in player()[c:]), "eject stops the music"); shot("shelf_again")
b = find(desc="חזרה לאומנים"); b and tap(b); time.sleep(1.5); check(jump(.03, "אריק איינשטיין"), "אריק איינשטיין is in the bin"); l = enter("אריק איינשטיין"); shot("shelf_arik"); check(len(l) >= 4, "a longer shelf"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5); check(find(desc="קפיצה לאות") is not None, "back leaves the shelf, not the app")
b = find(desc="אומנים באנגלית, A עד Z"); b and tap(b); time.sleep(1.5); check("ABBA" in rows(), "the other side has the latin names"); shot("shop_en")
# no network, then an artist the catalogue does not know
catalogue(False); b = card("ABBA"); b and tap(b, .5, .3); off = wait(lambda: find(desc="אין חיבור לרשת", exact=False) is not None, 20, 1); shot("shelf_offline"); check(off, "says that there is no network"); catalogue(True); tap([0, SH * .3, SW, SH * .5], .75, .5); check(wait(lambda: find(desc="לא נמצאו אלבומים", exact=False) is not None, 30, 1), "touching tries again"); shot("shelf_empty"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5)
# search: one that is here already, one from the catalogue
b = find(desc="חיפוש"); b and tap(b); time.sleep(1.5); sh("shell", "input", "text", "Queen"); time.sleep(4); shot("find"); check(card("Queen") is not None and card("Queensrÿche") is not None, "the search finds artists here and in the catalogue"); l = enter("Queen"); say("albums", [x[1] for x in l]); shot("shelf_en"); check(len(l) > 1, "the shelf fills with albums")
if l:
    for _ in range(3): swipe(SW * .5, SH * .8, SW * .5, SH * .35, 300); time.sleep(1.2)
    time.sleep(1.5); shot("shelf_lower"); l = albums() or l; check(not any("Single" in x[1] or "Remaster" in x[1] or "Edition" in x[1] for x in l), "one sleeve per album, no singles")
    # a music app that ignores quiet requests is opened, and the Walkman comes back when the music starts
    sh("shell", "am", "force-stop", "com.example.fakeplayer"); fake(deaf=True); sh("shell", "input", "keyevent", "KEYCODE_MEDIA_PAUSE"); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); l = albums() or l; c = len(player())
    tap(l[-1][0]); opened = wait(lambda: any("opened by name" in x for x in player()[c:]), 16); check(opened, "a deaf music app is opened on the album"); time.sleep(.6); shot("player_open"); check(wait(lambda: front() == "FullActivity", 9), "the Walkman comes back when the music starts"); time.sleep(1.5); shot("walk_back"); say(*player()[c:][:5])
    sh("shell", "am", "force-stop", "com.example.fakeplayer"); fake(); say("vibrations " + " | ".join(x.strip()[:200] for x in sh("shell", "dumpsys", "vibrator_manager").splitlines() if PK in x)[-900:])
# 4. the bench, tab by tab
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); b = find(desc="חזרה לאומנים"); b and tap(b); time.sleep(1.5); b = find(desc="לסגור את החיפוש"); b and tap(b); time.sleep(1); b = find(desc="שולחן העיצוב"); check(b is not None, "the workbench opens from the shop"); b and tap(b); time.sleep(5)
for i, t in enumerate(TABS): check(tab(t), f"tab {t} opens"); shot(f"tab{i}")
if tab("מדבקות"): g = find(desc="ברק"); g and tap(g); time.sleep(1); g = find(desc="תגביר"); g and tap(g); time.sleep(2); shot("stickers_on")
if tab("טייפ"): g = find(desc="אגוז"); g and tap(g); time.sleep(2.5); shot("walnut"); check(pref("deck") not in (None, "3"), "another player can be chosen"); home(); time.sleep(2.5); shot("home_walnut")
# 5. no queue, then no player at all, then play brings it back
fake(noqueue=True); r = home(); L = find(desc="התא הנסתר", r=r)
if L: tap([L[0], L[1] - int((L[3] - L[1]) * 7), L[2], L[1] - int((L[3] - L[1]) * 2)]); time.sleep(1.6); shot("card_no_queue"); shut()
sh("shell", "am", "force-stop", "com.example.fakeplayer"); time.sleep(2); r = home(); shot("player_gone"); c = len(player()); b = find(desc="ניגון", r=r); b and tap(b); time.sleep(4); shot("woken"); check(any("play" in l for l in player()[c:]), "play wakes a closed player")
# 7. restart of our own process
sh("shell", "am", "kill", PK); time.sleep(1); sh("shell", "am", "crash", PK) if False else None; home(); time.sleep(2); shot("after_kill")
lc = sh("logcat", "-d", "-v", "brief", t=60); open(f"{OUT}/logcat.txt", "w").write(lc); crash = [l for l in lc.splitlines() if re.search(r"FATAL EXCEPTION|ANR in " + re.escape(PK), l)]; ours = [l for l in lc.splitlines() if "Tapephone" in l or "couldn't add widget" in l.lower() or "RemoteViews" in l and "rror" in l or "ActionException" in l]; say("crash lines", crash[:10]); say("our warnings", *ours[:30], sep="\n") if False else say("our warnings\n" + "\n".join(ours[:40])); check(not crash, "no crash"); i = lc.find("FATAL EXCEPTION")
if i >= 0: say(lc[i - 200:i + 3500])
say(sh("shell", "dumpsys", "meminfo", PK)[:1800]); say("RESULT", "FAILED: " + "; ".join(bad) if bad else "all passed"); sys.exit(1 if bad else 0)
