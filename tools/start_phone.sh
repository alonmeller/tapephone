#!/bin/bash
# Starts the virtual phone "phone" in Hebrew and waits until it is really ready. Used by the tests on GitHub.
set -u; export PATH=$PATH:$ANDROID_HOME/platform-tools
nohup "$ANDROID_HOME/emulator/emulator" -avd phone -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim -cores 4 -memory 4096 > emulator.log 2>&1 &
up() { for _ in $(seq 1 150); do [ "$(timeout 10 adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && return 0; sleep 3; done; echo "the phone did not start"; tail -30 emulator.log; exit 1; }
up; for _ in 1 2 3 4 5 6; do adb root | grep -q -v -i "unable\|offline\|error" && break; sleep 5; done; sleep 4; timeout 60 adb wait-for-device; up
timeout 60 adb shell "setprop persist.sys.locale he-IL; stop; sleep 2; start"; sleep 20; up; sleep 45
adb shell input keyevent 82; adb shell settings put system screen_off_timeout 1800000; adb shell svc power stayon true; echo "ready: Android $(adb shell getprop ro.build.version.release)"
