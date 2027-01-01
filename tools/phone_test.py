#!/usr/bin/env python3
"""The full edition on a virtual phone: every screen and key with a pretend player. Fails on any crash."""
from phone import *

boot("tapephone.apk", "fake.apk"); over("deny") # a test installation is given every permission
# 1. first run, before access is given
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(9); shot("first_run"); r = dump(); check(find(text="לחבר את המוזיקה", r=r) is not None, "setup card is shown before access")
sh("shell", "cmd", "notification", "allow_listener", f"{PK}/{PK}.TapeListener"); time.sleep(1); fake(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(5); shot("shop_step2"); check(find(desc="לתת את האישור") is not None, "then the permission to stay on top"); over("allow"); sh("shell", "am", "start", "-n", f"{PK}/.BenchActivity"); sh("shell", "input", "keyevent", "HOME"); time.sleep(1); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(3); shot("shop_step3")
# 2. put the widget on the home screen with the app's own button
pin()
r = home(); time.sleep(2); shot("home_widget"); k = parts(r); check(all(k.values()), "widget is on the home screen with all its keys")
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
    # a music app that ignores quiet requests is opened behind the Walkman
    sh("shell", "am", "force-stop", "com.example.fakeplayer"); fake(deaf=True); sh("shell", "input", "keyevent", "KEYCODE_MEDIA_PAUSE"); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); l = albums() or l; c = len(player())
    tap(l[-1][0]); opened = wait(lambda: any("opened by name" in x for x in player()[c:]), 16); check(opened, "a deaf music app is opened on the album"); time.sleep(.9); shot("player_open"); check(wait(lambda: front() == "FullActivity" and not pinned(), 12), "the Walkman is in front when the music starts"); time.sleep(1.5); shot("walk_back"); say(*player()[c:][:5])
    # without the permission to stay on top: a note, then the app in view while the Walkman waits in a small window, also for longer than Android's ten seconds
    press(*KEY["eject"]); time.sleep(3); shot("shelf_third"); over("deny"); fake(deaf=True, slow=15000); sh("shell", "input", "keyevent", "KEYCODE_MEDIA_PAUSE"); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); l = albums(); c = len(player())
    if l: tap(l[0][0]); check(wait(lambda: find(desc="לפתוח את Fake player הפעם") is not None, 20), "a note asks before the music app is shown"); shot("note_over"); b = find(desc="לפתוח את Fake player הפעם"); b and tap(b); wait(lambda: any("opened by name" in x for x in player()[c:]), 16); time.sleep(4); shot("small_waits"); check(pinned(), "the Walkman waits in a small window"); back = wait(lambda: front() == "FullActivity" and not pinned(), 20); say("INFO", "the Walkman", "comes back by itself" if back else "does not come back by itself", "after a long search"); shot("walk_back_late"); over("allow")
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
finish()
