#!/usr/bin/env python3
"""The Walkman with a pretend music app that is built on the real Media3 library, with that library's own rules about whom a player obeys.
The question of every step: does the album play, and was the music app ever seen? Its screen is bright pink, and the whole time is filmed."""
import glob, shutil
from phone import *
from PIL import Image

M = "com.example.fakemusic"; LIGHT = len(sys.argv) > 1 and sys.argv[1] == "light"
def told(): return [x.split("FakeMusic: ", 1)[1] for x in sh("logcat", "-d", "-s", "FakeMusic:I").splitlines() if "FakeMusic: " in x]
def diary(): return [x.split("diary: ", 1)[1] for x in sh("logcat", "-d", "-s", "Tapephone:I").splitlines() if "diary: " in x]
def flags(**k):
    a = ["shell", "am", "broadcast", "-n", f"{M}/.Flags", "--ez", "reset", "true"]
    for x, v in k.items(): a += ["--ez" if isinstance(v, bool) else "--ei", x, str(v).lower()]
    sh(*a); time.sleep(.5)
def quit(): sh("shell", "am", "force-stop", M); time.sleep(1.5)
def pink(f): i = Image.open(f).convert("RGB").resize((90, 195)); return sum(1 for r, g, b in i.getdata() if r > 180 and g < 95 and b > 180) / 17550
class Film:
    def __init__(s, name): s.name = name; sh("shell", "rm", "-f", "/sdcard/film.mp4"); s.p = subprocess.Popen(["adb", "shell", "screenrecord", "--size", "540x1170", "--bit-rate", "6000000", "--time-limit", "60", "/sdcard/film.mp4"]); time.sleep(1.5)
    def end(s):
        """The largest part of a frame that was pink, and when."""
        sh("shell", "pkill", "-INT", "screenrecord"); time.sleep(2); s.p.wait(timeout=30); sh("pull", "/sdcard/film.mp4", f"{OUT}/{s.name}.mp4"); shutil.rmtree("frames", ignore_errors=True); os.makedirs("frames"); subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f"{OUT}/{s.name}.mp4", "-vf", "fps=15,scale=270:-2", "frames/%04d.png"]); l = sorted(glob.glob("frames/*.png")); v = [pink(f) for f in l]; top = max(v) if v else -1
        if top > .02: k = v.index(top); shutil.copy(l[k], f"{OUT}/{s.name}_pink.png"); say("   pink", f"{top:.0%}", "at", f"{k / 15:.1f} s,", sum(1 for x in v if x > .02), "of", len(v), "frames")
        else: say("   film of", len(v), "frames, never pink")
        return top
def shelf():
    if front() == "FullActivity": press(*KEY["eject"]); time.sleep(3.2)
    if front() != "MainActivity": sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(3)
    return albums()
def sleeve(name):
    for b, d in shelf():
        if d.startswith(name + ","): return b
def take(name, tag, s=24, rest=2.5, until=None):
    """Takes an album off the shelf under the camera. Returns what the music app said, our own notes, and how much of it was seen."""
    a = sleeve(name); c, e = len(told()), len(diary()); f = Film(tag); tap(a); got = wait(until or (lambda: "sounds" in told()[c:]), s, .7); time.sleep(rest); top = f.end(); t, n_ = told()[c:], diary()[e:]; say(f"-- {tag}:", "ok" if got else "no answer"); say("   app :", " | ".join(t)); say("   we  :", " | ".join(n_)); shot(tag); return t, n_, top
def after(f): c = len(told()); f(); time.sleep(1.7); return told()[c:]
def setpref(k, v): sh("shell", "am", "force-stop", PK); x = f"/data/data/{PK}/shared_prefs/tapephone.xml"; sh("shell", f"sed -i '/name=\"{k}\"/d' {x}; sed -i 's#</map>#<boolean name=\"{k}\" value=\"{str(v).lower()}\" /></map>#' {x}"); say(k, pref(k))
def back_to(name): sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(4); b = find(desc="אומנים בעברית, א עד ת"); b and tap(b); time.sleep(1.5); jump(.47, name); return enter(name)

A, B, C = "סיפורי פוגי", "פוגי בפיתה", "צפוף באוזן"
def plant(x): d = f"/data/data/{PK}/shared_prefs"; say("prefs", sh("shell", f"mkdir -p {d} && echo '<map>{x}</map>' > {d}/tapephone.xml && chown -R $(stat -c %u:%g /data/data/{PK}) {d} && chmod 771 {d} && chmod 660 {d}/tapephone.xml && restorecon -R {d} && cat {d}/tapephone.xml"))
def awake(): sh("shell", "am", "start", "-n", f"{M}/.OpenActivity"); time.sleep(3); sh("shell", "input", "keyevent", "HOME"); time.sleep(1.5)
def choose(): b = find(desc="Fake music"); b and tap(b); time.sleep(1.5); return b

boot("tapephone.apk", "fakemusic.apk"); catalogue(True)
if not LIGHT: say(sh("shell", "cmd", "notification", "allow_listener", f"{PK}/{PK}.TapeListener"))
if not LIGHT:
    # 0. why the line to the music app is there: before it was ever taken, the player cannot see who asks, and does not obey
    plant('<boolean name="tie" value="false" />'); over("deny"); flags(); awake(); l = back_to("כוורת"); choose(); t, n_, top = take(A, "no_line", 30, 1.5, lambda: find(desc="לתת את האישור") is not None and front() == "FullActivity"); say("INFO without the line:", [x for x in t if "trusted" in x]); check(any("trusted=false" in x for x in t) and "now 10010000" not in t, "without the line the player does not trust us"); check("screen opened" not in t, "and nothing is opened without asking"); setpref("tie", True)
over("allow"); say("over", sh("shell", "appops", "get", PK, "SYSTEM_ALERT_WINDOW")); flags(); quit(); l = back_to("כוורת"); say("albums", [x[1] for x in l]); check(choose() is not None, "the music app is offered on the shelf"); shot("shelf")
if not l: finish()

if not LIGHT:
    # 1. the music app is closed: it wakes without a screen and plays exactly this album
    t, n_, top = take(A, "asleep"); check("asked by id: 100100" in t and "now 10010000" in t, "a closed app plays the album, asked by its number"); check("screen opened" not in t and top < .02, "the music app was never opened"); check(any("connect " + PK + " trusted=true" in x for x in t), "the music app trusts us"); check(front() == "FullActivity", "the Walkman is in front")
    # 2. keys
    check("now 10010001" in after(lambda: press(*KEY["next"])), "next"); check("silent" in after(lambda: press(*KEY["pause"])), "pause"); check("sounds" in after(lambda: press(*KEY["play"])), "play"); press(36, 75); time.sleep(1.6); shot("songs"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1)
    # 3. it is open in the background and plays something else
    t, n_, top = take(B, "awake"); check("asked by id: 100101" in t and "now 10010100" in t, "another album follows"); check("screen opened" not in t and top < .02, "again without a screen"); check(not any("song" in x for x in n_), "the album number was enough")
    # 4. a player that knows only single songs: the Walkman keeps the order itself
    flags(noalbums=True, secs=9); t, n_, top = take(C, "songs"); check("asked by id: 10010200" in t, "the first song is asked for"); c = len(told()); time.sleep(21); q = [x for x in told()[c:] if x.startswith("now 100102")]; q = [x for i, x in enumerate(q) if i == 0 or q[i - 1] != x]; say("   then:", [x for x in told()[c:] if x.startswith("now")]); check(len(q) >= 2 and all(int(y[4:]) == int(x[4:]) + 1 for x, y in zip(q, q[1:])), "the songs follow in their order"); last = int(([x for x in told() if x.startswith("now 100102")])[-1][4:]); x = after(lambda: press(*KEY["next"])); say("   next:", x); check(f"now {last + 1}" in x, "next goes to the following song"); x = after(lambda: press(*KEY["prev"])); say("   prev:", x); check(f"now {last}" in x, "and back to the one before"); check(top < .02, "without a screen"); press(36, 75); time.sleep(1.6); shot("songs_card"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1)
# 6. a music app that takes no orders at all has to be opened: behind the Walkman
flags(deaf=True); quit(); t, n_, top = take(A, "hidden", 30); check("screen opened" in t and "now 10010000" in t, "a deaf app is opened and plays the album"); check(top < .02, "nobody saw it"); check(wait(lambda: front() == "FullActivity", 8), "the Walkman is in front again"); time.sleep(1); shot("after_hidden"); check(not any("Tapephone}" in x for x in sh("shell", "dumpsys", "window", "windows").splitlines() if "Window #" in x), "the cover is gone")
x = after(lambda: press(*KEY["next"])); check("now 10010001" in x, "its keys still work")
# 7. it cannot start by itself: a note, and only then, if the owner wants, the app
flags(deaf=True, nosearch=True); quit(); t, n_, top = take(B, "silent", 34, 1.5, lambda: find(text="לא התחילה לנגן", exact=False) is not None); check(find(text="לא התחילה לנגן", exact=False) is not None, "a note says that it did not start"); check(top < .02, "still nobody saw the app"); b = find(desc="לפתוח את Fake music"); check(b is not None, "the app can be opened from the note")
if b:
    c = len(told()); tap(b); wait(lambda: any("shows album 100101" in x for x in told()[c:]), 12); time.sleep(1.5); shot("in_view"); check("shows album 100101" in told()[c:], "it opens on the album"); tap([0, SH * .55, SW * .6, SH * .6]); check(wait(lambda: front() == "FullActivity" and not pinned(), 14), "after a touch there the Walkman comes back"); time.sleep(1); shot("back_from_view")
# 8. home while it starts: nothing jumps back
flags(deaf=True, slow=9500); quit(); a = sleeve(C); c = len(told()); tap(a); wait(lambda: any("opened by name" in x for x in told()[c:]), 20); time.sleep(.6); shot("cover"); early = "sounds" not in told()[c:]; sh("shell", "input", "keyevent", "HOME"); time.sleep(2); check(front() not in ("FullActivity", "MainActivity", "OpenActivity"), "home is home" + ("" if early else " (the music was faster)")); shot("went_home"); wait(lambda: "sounds" in told()[c:], 16); time.sleep(2); check(front() not in ("FullActivity", "MainActivity"), "and nothing jumps in front later"); shot("still_home")
# 8b. the cassette is taken out while the app is still starting: it stays silent
flags(deaf=True, slow=5000); quit(); a = sleeve(A); c = len(told()); tap(a); wait(lambda: any("opened by name" in x for x in told()[c:]), 20); time.sleep(1); press(*KEY["eject"]); time.sleep(2.5); shot("ejected_early"); check(front() == "MainActivity", "eject leads to the shelf even then"); time.sleep(5); say("   app :", " | ".join(told()[c:])); check("sounds" not in told()[c:] or told()[c:][-1] == "silent", "and the music does not go on without a cassette")
# 9. without the permission to stay on top: a note first
over("deny"); flags(deaf=True); quit(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(3); t, n_, top = take(B, "not_allowed", 26, 1.5, lambda: find(desc="לתת את האישור", pkg=PK) is not None and front() == "FullActivity"); check(front() == "FullActivity" and find(desc="לתת את האישור") is not None, "the permission is asked for before anything opens"); check(top < .02, "nothing opened"); b = find(desc="לפתוח את Fake music הפעם")
if b: c = len(told()); tap(b); check(wait(lambda: "sounds" in told()[c:], 16), "this once it may be seen"); check(wait(lambda: front() == "FullActivity" and not pinned(), 12), "and the Walkman comes back"); time.sleep(1); shot("once")
# 10. the settings keep the notes of the last album
over("allow"); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); b = find(desc="חזרה לאומנים"); b and tap(b); time.sleep(1.5); shot("bin"); b = find(desc="שולחן העיצוב"); b and tap(b); time.sleep(4); tab("עוד")
for _ in range(6):
    if find(desc="להעתיק את הרישום"): break
    swipe(SW * .5, SH * .9, SW * .5, SH * .58, 350); time.sleep(1.2)
shot("settings"); check(find(desc="להעתיק את הרישום") is not None, "the notes can be copied")
finish()
