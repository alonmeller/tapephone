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
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(7); shot("first_run"); r = dump(); check(find(text="לחבר את המוזיקה", r=r) is not None, "setup card is shown before access")
sh("shell", "cmd", "notification", "allow_listener", f"{PK}/{PK}.TapeListener"); time.sleep(1); fake(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(5); shot("bench_connected")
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
    b = k["הבא"]; tap(b, .55, .80); time.sleep(1.5); shot("card_closed"); rec = subprocess.Popen(["adb", "shell", "sleep 1; am start -n com.example.fakeplayer/.FakeActivity --ei at 6"]); burst("swap", 14); rec.wait(timeout=40); time.sleep(1); shot("other_album"); sh("shell", "input", "keyevent", "HOME"); home()
    # 3. full screen
    tap(k["מסך מלא"]); time.sleep(4); g = find(text="הבנתי"); g and tap(g); time.sleep(3); shot("full_desk"); w, h = SW, SH
    for n_, s in enumerate(("beach", "street", "black", "home")): swipe(w * .9, h * .93, w * .1, h * .93, 500 if n_ != 1 else 120); time.sleep(3); shot("full_" + s); check(pref("scene") == str(n_ + 1), f"swiping changes the place to {s}")
    swipe(w * .82, h * .34, w * .2, h * .345, 400); time.sleep(2); check(pref("scene") == "0", "a drag that starts on the tape changes the place too"); shot("full_back_to_desk")
    tap([0, int(h * .30), w, int(h * .40)]); time.sleep(2); shot("full_card"); sh("shell", "input", "tap", str(int(w * .5)), str(int(h * .95))); time.sleep(1.5); shot("full_card_closed")
    sh("shell", "settings", "put", "system", "accelerometer_rotation", "0"); sh("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(4); sh("emu", "sensor", "set", "acceleration", "9.8:0:0"); time.sleep(4); shot("full_landscape"); sh("emu", "sensor", "set", "acceleration", "0:9.8:0"); sh("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(3)
    sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5); shot("after_back")
# 4. the bench, tab by tab
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(5)
for i, t in enumerate(TABS): check(tab(t), f"tab {t} opens"); shot(f"tab{i}")
if tab("מדבקות"): g = find(desc="ברק"); g and tap(g); time.sleep(1); g = find(desc="תגביר"); g and tap(g); time.sleep(2); shot("stickers_on")
if tab("טייפ"): g = find(desc="אגוז"); g and tap(g); time.sleep(2.5); shot("walnut"); check(pref("deck") not in (None, "3"), "another player can be chosen"); home(); time.sleep(2.5); shot("home_walnut")
# 5. no queue, then no player at all, then play brings it back
fake(noqueue=True); r = home(); L = find(desc="התא הנסתר", r=r)
if L: tap([L[0], L[1] - int((L[3] - L[1]) * 7), L[2], L[1] - int((L[3] - L[1]) * 2)]); time.sleep(1.6); shot("card_no_queue"); N = find(desc="הבא", r=r); N and tap(N, .55, .80); time.sleep(1)
sh("shell", "am", "force-stop", "com.example.fakeplayer"); time.sleep(2); r = home(); shot("player_gone"); c = len(player()); b = find(desc="ניגון", r=r); b and tap(b); time.sleep(4); shot("woken"); check(any("play" in l for l in player()[c:]), "play wakes a closed player")
# 7. restart of our own process
sh("shell", "am", "kill", PK); time.sleep(1); sh("shell", "am", "crash", PK) if False else None; home(); time.sleep(2); shot("after_kill")
lc = sh("logcat", "-d", "-v", "brief", t=60); open(f"{OUT}/logcat.txt", "w").write(lc); crash = [l for l in lc.splitlines() if re.search(r"FATAL EXCEPTION|ANR in " + re.escape(PK), l)]; ours = [l for l in lc.splitlines() if "Tapephone" in l or "couldn't add widget" in l.lower() or "RemoteViews" in l and "rror" in l or "ActionException" in l]; say("crash lines", crash[:10]); say("our warnings", *ours[:30], sep="\n") if False else say("our warnings\n" + "\n".join(ours[:40])); check(not crash, "no crash"); i = lc.find("FATAL EXCEPTION")
if i >= 0: say(lc[i - 200:i + 3500])
say(sh("shell", "dumpsys", "meminfo", PK)[:1800]); say("RESULT", "FAILED: " + "; ".join(bad) if bad else "all passed"); sys.exit(1 if bad else 0)
