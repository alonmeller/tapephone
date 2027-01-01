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
def home(): sh("shell", "input", "keyevent", "HOME"); time.sleep(1.6)
def fake(**k): a = ["shell", "am", "start", "-n", "com.example.fakeplayer/.FakeActivity"]; [a.extend(["--ez" if isinstance(v, bool) else "--ei", x, str(v).lower()]) for x, v in k.items()]; sh(*a); time.sleep(1.5)

say(sh("shell", "getprop", "ro.build.version.release"), sh("shell", "wm", "size"), sh("shell", "wm", "density"), sh("shell", "getprop", "persist.sys.locale"))
say(sh("install", "-r", "-g", "tapephone.apk")); say(sh("install", "-r", "-g", "fake.apk")); sh("logcat", "-c"); sh("shell", "settings", "put", "global", "hide_error_dialogs", "1"); sh("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS"); say("apps", [l[8:] for l in sh("shell", "pm", "list", "packages").splitlines() if re.search("youtube|spotify|music|podcast", l)])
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
home(); time.sleep(3); shot("home_widget"); r = dump(); k = {d: find(desc=d, r=r) for d in ("הקודם", "ניגון", "השהיה", "הבא", "התא הנסתר", "מסך מלא", "שולחן העיצוב")}; say("widget parts", k); check(all(k.values()), "widget is on the home screen with all its keys")
say("widgets", sh("shell", "dumpsys", "appwidget")[:1500])
if all(k.values()):
    sh("shell", "screenrecord", "--time-limit", "4", "/sdcard/a.mp4", t=30); sh("pull", "/sdcard/a.mp4", f"{OUT}/reels.mp4")
    c = len(player()); tap(k["הבא"]); time.sleep(.25); shot("next_pressed"); time.sleep(1.6); shot("next_done"); check(any("next" in l for l in player()[c:]), "next key reaches the player")
    c = len(player()); tap(k["השהיה"]); time.sleep(1.2); shot("paused"); check(any("pause" in l for l in player()[c:]), "pause key reaches the player")
    c = len(player()); tap(k["ניגון"]); time.sleep(1.2); shot("playing"); check(any("play" in l for l in player()[c:]), "play key reaches the player")
    tap(k["התא הנסתר"]); time.sleep(1.6); shot("drawer"); L = k["התא הנסתר"]; say("strip", L)
    H = k["ניגון"][1] - L[3]; c = len(player()); hh = L[3] - L[1]; sh("shell", "input", "tap", str(int(L[0] + (L[2] - L[0]) * .30)), str(int(L[1] - hh * .95))); time.sleep(1.2); shot("seek"); check(any("seek" in l for l in player()[c:]), "touching the bar seeks")
    sh("shell", "screenrecord", "--time-limit", "4", "/sdcard/b.mp4", t=30); sh("pull", "/sdcard/b.mp4", f"{OUT}/drawer.mp4"); fake(at=3); time.sleep(2); shot("drawer_long_title"); tap(k["התא הנסתר"]); time.sleep(1)
    fake(at=0); sh("shell", "screenrecord", "--time-limit", "5", "/sdcard/c.mp4", t=30) if False else None
    tape = [L[0], L[1] - int((L[3] - L[1]) * 7), L[2], L[1] - int((L[3] - L[1]) * 2)]; tap(tape); time.sleep(1.6); shot("card"); c = len(player()); tap(tape, .5, .75); time.sleep(1.6); shot("card_row"); check(any("item" in l for l in player()[c:]), "touching a song on the card plays it")
    b = None; w = [e for e in nodes(dump()) if e.get("package") == PK]; say("nodes in widget", len(w)); full = k["מסך מלא"]; tap([k["הבא"][0], k["הבא"][1], k["הבא"][2], k["הבא"][3]], .55, .80); time.sleep(1.5); shot("card_closed")
    # a tape change, filmed
    rec = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "6", "/sdcard/d.mp4"]); time.sleep(1.5); fake(at=6); rec.wait(timeout=40); sh("pull", "/sdcard/d.mp4", f"{OUT}/swap.mp4"); home(); shot("other_album")
    # 3. full screen
    r = dump(); full = find(desc="מסך מלא", r=r); full and tap(full); time.sleep(5); shot("full_desk"); w, h = [int(v) for v in re.findall(r"\d+", sh("shell", "wm", "size"))[-2:]]
    for s in ("beach", "street", "black", "home"): sh("shell", "input", "swipe", str(int(w * .9)), str(int(h * .93)), str(int(w * .1)), str(int(h * .93)), "180"); time.sleep(2.6); shot("full_" + s)
    sh("shell", "input", "swipe", str(int(w * .9)), str(int(h * .93)), str(int(w * .1)), str(int(h * .93)), "180"); time.sleep(2); sh("shell", "settings", "put", "system", "accelerometer_rotation", "0"); sh("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(4); shot("full_landscape"); sh("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(2)
    sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5); shot("after_back")
# 4. the bench, tab by tab
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(5)
for i, t in enumerate(("טייפ", "קסטה", "צבע", "אור", "מדבקות", "זכוכית", "כרטיס", "עוד")):
    b = find(desc=t)
    if b is None: sh("shell", "input", "swipe", "200", "1130", "900", "1130", "250"); time.sleep(.8); b = find(desc=t)
    if b: tap(b); time.sleep(3.2); shot(f"tab{i}")
    else: say("tab not found", t)
b = find(desc="מדבקות")
if b: tap(b); time.sleep(2); g = find(desc="ברק"); g and tap(g); time.sleep(1); g = find(desc="תגביר"); g and tap(g); time.sleep(2); shot("stickers_on")
b = find(desc="טייפ")
if b is None: sh("shell", "input", "swipe", "900", "1130", "200", "1130", "250"); time.sleep(.8); b = find(desc="טייפ")
if b: tap(b); time.sleep(3); g = find(desc="אגוז"); g and tap(g); time.sleep(2.5); shot("walnut"); home(); time.sleep(2.5); shot("home_walnut")
# 5. no queue, then no player at all, then play brings it back
fake(noqueue=True); home(); r = dump(); L = find(desc="התא הנסתר", r=r)
if L: tap([L[0], L[1] - int((L[3] - L[1]) * 7), L[2], L[1] - int((L[3] - L[1]) * 2)]); time.sleep(1.6); shot("card_no_queue"); N = find(desc="הבא", r=r); N and tap(N, .55, .80); time.sleep(1)
sh("shell", "am", "force-stop", "com.example.fakeplayer"); time.sleep(2); home(); shot("player_gone"); c = len(player()); b = find(desc="ניגון"); b and tap(b); time.sleep(4); shot("woken"); check(any("play" in l for l in player()[c:]), "play wakes a closed player")
# 6. the real YouTube app, with an open-licensed film
sh("shell", "pm", "grant", "com.google.android.youtube", "android.permission.POST_NOTIFICATIONS"); sh("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", "https://www.youtube.com/watch?v=aqz-KE-bpKQ", "-p", "com.google.android.youtube"); time.sleep(25); shot("youtube"); ms = sh("shell", "dumpsys", "media_session"); i = ms.find("Sessions Stack"); say(ms[i:i + 2500]); sh("shell", "am", "start", "-n", f"{PK}/.FullActivity"); time.sleep(4); shot("youtube_full"); sh("shell", "input", "keyevent", "BACK"); home(); shot("youtube_home")
# 7. restart of our own process
sh("shell", "am", "kill", PK); time.sleep(1); sh("shell", "am", "crash", PK) if False else None; home(); time.sleep(2); shot("after_kill")
lc = sh("logcat", "-d", "-v", "brief", t=60); open(f"{OUT}/logcat.txt", "w").write(lc); crash = [l for l in lc.splitlines() if re.search(r"FATAL EXCEPTION|ANR in " + re.escape(PK), l)]; ours = [l for l in lc.splitlines() if "Tapephone" in l or "couldn't add widget" in l.lower() or "RemoteViews" in l and "rror" in l or "ActionException" in l]; say("crash lines", crash[:10]); say("our warnings", *ours[:30], sep="\n") if False else say("our warnings\n" + "\n".join(ours[:40])); check(not crash, "no crash"); i = lc.find("FATAL EXCEPTION")
if i >= 0: say(lc[i - 200:i + 3500])
say(sh("shell", "dumpsys", "meminfo", PK)[:1800]); say("RESULT", "FAILED: " + "; ".join(bad) if bad else "all passed"); sys.exit(1 if bad else 0)
