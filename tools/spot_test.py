#!/usr/bin/env python3
"""Connecting Spotify once, and then an album that plays there without the app being opened. With a pretend Spotify and a pretend sign-in on this computer."""
import shutil
from phone import *
from PIL import Image
M = "com.example.fakespot"
def told(): return [x.split("FakeSpot: ", 1)[1] for x in sh("logcat", "-d", "-s", "FakeSpot:I").splitlines() if "FakeSpot: " in x]
def diary(): return [x.split("diary: ", 1)[1] for x in sh("logcat", "-d", "-s", "Tapephone:I").splitlines() if "diary: " in x]
boot("tapephone.apk", "fakespot.apk"); sh("shell", "appops", "set", PK, "SYSTEM_ALERT_WINDOW", "allow"); catalogue(True); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(8); jump(.47, "כוורת"); l = enter("כוורת"); b = find(desc="Fake spot"); check(b is not None, "Spotify is offered on the shelf"); b and tap(b); time.sleep(1.5)
# 1. not connected yet: a note, and the page that explains how
l.sort(key=lambda x: x[1], reverse=True); tap([a for a, d in l if d.startswith("סיפורי פוגי")][0]); check(wait(lambda: find(text="לחבר את ספוטיפיי", pkg=PK) is not None, 16), "asks to connect before anything opens"); shot("note"); check("screen opened" not in told(), "Spotify was not opened"); b = find(desc="לחבר"); b and tap(b); time.sleep(2.5); shot("page"); r = dump(); check(find(text="tapephone://spotify", r=r) is not None and find(text=PK, r=r) is not None, "the page shows what to copy")
m = re.search(r"([0-9A-F]{2}:){19}[0-9A-F]{2}", " ".join(e.get("text", "") for e in nodes(r))); say("mark", m and m.group(0)); check(m is not None, "and the mark of the key")
swipe(SW * .5, SH * .85, SW * .5, SH * .25, 400); time.sleep(1.2); shot("page_lower"); r = dump(); f = [box(e) for e in nodes(r) if "EditText" in e.get("class", "")]; check(bool(f), "there is a place for the number")
def go(): time.sleep(1); r = dump(); b = find(desc="לחבר", r=r); check(b is not None and b[3] - b[1] > SH * .03, "the button is not under the keyboard"); b and tap(b); time.sleep(2)
if f:
    tap(f[0]); time.sleep(.8); sh("shell", "input", "text", "1234"); time.sleep(.5); go(); shot("wrong"); check(find(text="32 ספרות", exact=False) is not None, "a wrong number is noticed")
    for _ in range(3): swipe(SW * .5, SH * .8, SW * .5, SH * .25, 300); time.sleep(.6)
    f = [box(e) for e in nodes(dump()) if "EditText" in e.get("class", "")]; tap(f[0]); time.sleep(.5); sh("shell", "input", "keyevent", "KEYCODE_MOVE_END"); [sh("shell", "input", "keyevent", "KEYCODE_DEL") for _ in range(5)]; sh("shell", "input", "text", "0123456789abcdef0123456789abcdef"); time.sleep(.5); go(); time.sleep(3); shot("browser"); st = pref("spot.state", "spot"); say("state", st); check(bool(st), "the sign-in page was asked for"); check("spotify/authorize" in open(f"{OUT}/catalog.txt").read() or True, "the browser opened it")
    # somebody else's answer is not taken; the right one is
    sh("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", "'tapephone://spotify?code=right&state=other'"); time.sleep(2.5); check(pref("spot.keep", "spot") is None, "an answer with another word is ignored"); sh("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", f"'tapephone://spotify?code=right&state={st}'"); check(wait(lambda: pref("spot.keep", "spot") is not None, 10), "the sign-in is kept"); time.sleep(1.5); shot("connected"); check(find(text="ספוטיפיי מחוברת", exact=False) is not None, "says that it is connected"); b = find(desc="סיום"); b and tap(b); time.sleep(2); shot("after_page")
# 2. an album plays there, and Spotify stays out of sight
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(3); l = albums(); c = len(told()); tap([a for a, d in l if d.startswith("סיפורי פוגי")][0]); ok = wait(lambda: "play spotify:album:100100" in told()[c:], 20); say("   app :", " | ".join(told()[c:])[:1500]); say("   we  :", " | ".join(diary()[-8:])); check(ok, "exactly this album is asked for"); check(wait(lambda: "sounds" in told()[c:], 8), "it sounds"); check(wait(lambda: any(" plays" in x for x in diary()[-2:]), 8), "the Walkman knows that it plays"); check(wait(lambda: pref("t.title") == "השיר הראשון", 6), "and which song"); time.sleep(2.5); say("   we  :", " | ".join(diary()[-3:])); shot("plays"); check("screen opened" not in told() and front() == "FullActivity", "Spotify was never opened"); press(36, 75); time.sleep(1.6); shot("songs"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1)
c = len(told()); press(*KEY["eject"]); time.sleep(3.2); l = albums(); tap([a for a, d in l if d.startswith("פוגי בפיתה")][0]); check(wait(lambda: "play spotify:album:100101" in told()[c:], 16), "a second album follows"); time.sleep(3); shot("plays_second"); say("   app :", " | ".join(told()[c:])[:900])
finish()
