#!/usr/bin/env python3
"""The edition without notification access on a virtual phone: it must do with the sound it hears and the keys of a headset."""
from phone import *

def opened(c): return [x for x in player()[c:] if "opened by name" in x]
def quiet(): sh("shell", "cmd", "media_session", "dispatch", "pause"); sh("shell", "input", "keyevent", "KEYCODE_MEDIA_PAUSE"); time.sleep(1)
boot("tapephone-light.apk", "fake.apk"); over("allow")
o = sh("shell", "dumpsys", "package", PK); check("NOTIFICATION_LISTENER" not in o and "NotificationListener" not in o, "the app cannot ask for notification access")
# 1. first run: nothing to set up, the widget is only offered
catalogue(True); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(9); shot("first_run"); r = dump(); check(find(text="לחבר את המוזיקה", r=r) is None, "asks for no access"); pin(); r = home(); time.sleep(2); shot("home_empty"); k = parts(r); check(all(k.values()), "the widget is on the home screen")
# 2. an album from the shelf goes into the Walkman, the music app opens, and the Walkman comes back when it hears music
fake(slow=3000); quiet(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(4); shot("shop_he"); check(jump(.47, "כוורת"), "כוורת is in the bin"); shot("shop_he_k"); l = enter("כוורת"); say("albums", [x[1] for x in l]); b = find(desc="Fake player"); check(b is not None, "the music app can be chosen on the shelf"); b and tap(b); time.sleep(1); shot("shelf_he"); check(len(l) == 3, "three albums stand on the shelf")
if l:
    a = l[0][0]; c = len(player()); rec = subprocess.Popen(["adb", "shell", f"sleep .7; input tap {(a[0] + a[2]) // 2} {(a[1] + a[3]) // 2}"]); burst("fly", 24); rec.wait(timeout=60); check(wait(lambda: opened(c), 12), "the music app is opened on the album"); say(*opened(c)[:2]); shot("player_open"); check(wait(lambda: front() == "FullActivity" and not pinned(), 16), "the Walkman comes back when the music starts"); time.sleep(2.5); shot("walk_album")
    for key, word in (("next", "next"), ("prev", "previous"), ("pause", "pause"), ("play", "play")): c = len(player()); press(*KEY[key]); time.sleep(1.6); check(any(word in x for x in player()[c:]), f"Walkman key {key} reaches the music app"); key == "pause" and shot("walk_paused")
    shot("walk_playing"); press(36, 75); time.sleep(2); shot("walk_songs"); sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5)
    # a player that announces its songs to the whole phone, like Spotify can
    sh("shell", "am", "broadcast", "-a", "com.spotify.music.playbackstatechanged", "--ez", "playing", "true", "--ei", "playbackPosition", "61000"); sh("shell", "am", "broadcast", "-a", "com.spotify.music.metadatachanged", "--es", "track", "Window", "--es", "artist", "Norna", "--es", "album", "Lighthouse", "--ei", "length", "200000", "--ez", "playing", "true"); time.sleep(4.5); shot("walk_announced"); sh("shell", "am", "broadcast", "-a", "com.spotify.music.playbackstatechanged", "--ez", "playing", "false"); time.sleep(5)
    c = len(player()); press(*KEY["eject"]); time.sleep(3.2); check(front() == "MainActivity", "eject goes back to the shelf"); check(any("pause" in x for x in player()[c:]), "eject stops the music"); shot("shelf_again")
    # 3. an app that stays silent when asked by name: a note, and from there the app itself
    fake(slow=40000); quiet(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); l = albums() or l; c = len(player()); tap(l[-1][0]); wait(lambda: opened(c), 16); time.sleep(3); shot("behind"); check(wait(lambda: find(desc="לפתוח את Fake player") is not None, 24), "a note says that it did not start"); shot("note"); b = find(desc="לפתוח את Fake player"); b and tap(b); time.sleep(2.5); shot("small_waits"); check(wait(lambda: front() == "FullActivity" and not pinned(), 20), "the Walkman comes back after the second try"); time.sleep(1); shot("walk_second")
    # 4. the home screen: the same cassette, and keys that work
    r = home(); time.sleep(2); k = parts(r); shot("home_playing")
    if all(k.values()):
        c = len(player()); tap(k["השהיה"]); time.sleep(2.2); shot("home_paused"); check(any("pause" in x for x in player()[c:]), "pause on the home screen"); c = len(player()); tap(k["ניגון"]); time.sleep(2.2); shot("home_play"); check(any("play" in x for x in player()[c:]), "play on the home screen"); c = len(player()); tap(k["הבא"]); time.sleep(1.5); check(any("next" in x for x in player()[c:]), "next on the home screen"); quiet(); time.sleep(3); shot("home_silence"); tap(k["התא הנסתר"]); time.sleep(2); shot("home_drawer"); tap(k["התא הנסתר"]); time.sleep(1)
        tap(k["מסך מלא"]); time.sleep(4); shot("full_from_home"); check(front() == "FullActivity", "full screen from the widget")
        # 5. the music app is gone: the play key brings the album back
        sh("shell", "am", "force-stop", "com.example.fakeplayer"); time.sleep(4); c = len(player()); press(*KEY["play"]); check(wait(lambda: opened(c), 12), "play opens the album again when nothing answers"); check(wait(lambda: front() == "FullActivity" and not pinned(), 16), "and the Walkman comes back"); time.sleep(1.5); shot("walk_revived")
        swipe(SW * .9, SH * .62, SW * .1, SH * .62, 400); time.sleep(3.5); shot("desk"); swipe(SW * .1, SH * .93, SW * .9, SH * .93, 400); time.sleep(3)
# 6. the rest of the shop
sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(2); b = find(desc="חזרה לאומנים"); b and tap(b); time.sleep(1.5); check(jump(.03, "אריק איינשטיין"), "אריק איינשטיין is in the bin"); l = enter("אריק איינשטיין"); shot("shelf_arik"); check(len(l) >= 4, "a longer shelf")
if l: sh("shell", "input", "keyevent", "BACK"); time.sleep(1.5); check(find(desc="קפיצה לאות") is not None, "back leaves the shelf, not the app")
b = find(desc="אומנים באנגלית, A עד Z"); b and tap(b); time.sleep(1.5); check("ABBA" in rows(), "the other side has the latin names"); shot("shop_en")
b = find(desc="חיפוש"); b and tap(b); time.sleep(1.5); sh("shell", "input", "text", "Queen"); time.sleep(4); shot("find"); l = enter("Queen"); shot("shelf_en"); check(len(l) > 1, "an artist from the search has a shelf")
b = find(desc="חזרה לאומנים"); b and tap(b); time.sleep(1.5); b = find(desc="לסגור את החיפוש"); b and tap(b); time.sleep(1); b = find(desc="שולחן העיצוב"); b and tap(b); time.sleep(5); check(tab("עוד"), "the settings open"); shot("settings"); swipe(SW * .5, SH * .9, SW * .5, SH * .62, 400); time.sleep(1.5); shot("settings_lower"); b = find(text="חזק") or find(desc="רגיל"); shot("settings_force")
# 7. the owner prefers to start the album himself, and takes longer than the ten seconds Android gives
sh("shell", "am", "force-stop", PK); sh("shell", "sed -i 's#</map>#<boolean name=\"auto\" value=\"false\" /></map>#' /data/data/" + PK + "/shared_prefs/tapephone.xml"); say("auto", pref("auto")); sh("shell", "am", "force-stop", "com.example.fakeplayer"); fake(slow=15000); quiet(); sh("shell", "am", "start", "-n", f"{PK}/.MainActivity"); time.sleep(4); b = find(desc="אומנים בעברית, א עד ת"); b and tap(b); time.sleep(1.5); jump(.47, "כוורת"); l = enter("כוורת")
if l: c = len(player()); tap(l[1][0]); wait(lambda: opened(c), 12); time.sleep(2); shot("long_wait"); check(pinned(), "the small window waits for the owner"); back = wait(lambda: front() == "FullActivity" and not pinned(), 26); say("INFO the Walkman", "comes back by itself" if back else "does not come back by itself", "after a long search"); shot("long_back")
sh("shell", "am", "kill", PK); home(); time.sleep(2.5); shot("after_kill")
finish()
