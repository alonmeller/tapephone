#!/bin/bash
# Puts the full edition of Tapephone on an Android phone that is connected to this Mac with a cable.
# One line in Terminal:  curl -fsSL https://raw.githubusercontent.com/alonmeller/tapephone/main/install.sh | bash
#
# What it does: brings Google's own tool (adb) and the app into a temporary folder, installs the app on the phone, lets it see what is playing and stay
# on top while a music app starts, opens it, and deletes the temporary folder. Nothing stays on the Mac and nothing else on the phone is touched.
main() {
  set -u
  PK=com.alonmeller.tapephone; RAW=${TAPE_RAW:-https://raw.githubusercontent.com/alonmeller/tapephone/main}
  SUM=48e73ea165ddc19bbfeb52fd323b067ea1c72beb2707265fff4bdca07c36d026
  T=$(mktemp -d); MINE=; done_() { [ -n "$MINE" ] && "$MINE" kill-server > /dev/null 2>&1 < /dev/null; rm -rf "$T"; }; trap done_ EXIT
  say() { printf '\n  %s\n' "$*"; }; stop() { say "$@"; exit 1; }
  sum() { if command -v shasum > /dev/null; then shasum -a 256 "$1"; else sha256sum "$1"; fi | cut -d' ' -f1; }

  say "שלב 1 מתוך 3: מביא את הכלי של גוגל ואת הווקמן"
  A=${TAPE_ADB:-$(command -v adb || true)}
  if [ -z "$A" ]; then
    case $(uname -s) in Darwin) K=darwin;; *) K=linux;; esac
    curl -fsSL --retry 3 -o "$T/tools.zip" "https://dl.google.com/android/repository/platform-tools-latest-$K.zip" && (cd "$T" && unzip -q tools.zip) || stop "הכלי של גוגל לא ירד. כדאי לבדוק שהמק מחובר לאינטרנט, ולהריץ שוב את אותה שורה."
    A=$T/platform-tools/adb; MINE=$A
  fi
  F=${TAPE_APK:-$T/tapephone.apk}
  if [ -z "${TAPE_APK:-}" ]; then curl -fsSL --retry 3 -o "$F" "$RAW/dist/Tapephone-full.apk" || stop "הווקמן לא ירד מגיטהאב. כדאי להריץ שוב את אותה שורה."; [ "$(sum "$F")" = "$SUM" ] || stop "הקובץ שירד לא שלם. כדאי להריץ שוב את אותה שורה."; fi

  say "שלב 2 מתוך 3: מחפש את הטלפון"
  "$A" start-server > /dev/null 2>&1 < /dev/null; was=; S=; left=${TAPE_WAIT:-600}
  while [ "$left" -gt 0 ]; do
    L=$("$A" devices 2> /dev/null < /dev/null | tail -n +2 | grep -v '^$' || true); S=$(printf '%s\n' "$L" | awk '$2 == "device" { print $1; exit }'); [ -n "$S" ] && break
    if printf '%s' "$L" | grep -q unauthorized; then now=ask; elif [ -n "$L" ]; then now=wait; else now=none; fi
    if [ "$now" != "$was" ]; then was=$now
      case $now in
        ask) say "בטלפון מופיעה שאלה אם לאשר ניפוי באגים מהמחשב הזה. מאשרים אותה.";;
        none) say "מחברים את הטלפון למק בכבל. אם הוא כבר מחובר, מדליקים בו ניפוי באגים ב-USB (הגדרות, אפשרויות למפתחים)."; say "אני מחכה כאן.";;
      esac
    fi
    sleep 2; left=$((left - 2))
  done
  [ -n "$S" ] || stop "לא מצאתי טלפון. אחרי שמחברים אותו, מריצים שוב את אותה שורה."
  a() { "$A" -s "$S" "$@" < /dev/null 2>&1; }
  V=$(a shell getprop ro.build.version.sdk | tr -d '\r'); [ "${V:-0}" -ge 31 ] 2> /dev/null || stop "הווקמן צריך אנדרואיד 12 ומעלה. בטלפון הזה יש גרסה ישנה יותר."
  say "נמצא: $(a shell getprop ro.product.model | tr -d '\r')"

  say "שלב 3 מתוך 3: מתקין"
  O=$(a install -r "$F"); if ! printf '%s' "$O" | grep -q Success; then
    printf '%s\n' "$O"
    case $O in
      *UPDATE_INCOMPATIBLE*) stop "בטלפון יש טייפון שנחתם אחרת. מוחקים אותו מהטלפון ומריצים שוב את אותה שורה.";;
      *USER_RESTRICTED*) stop "הטלפון לא הרשה להתקין. באפשרויות למפתחים מדליקים גם התקנה דרך USB, ומריצים שוב.";;
      *VERIFICATION_FAILURE*) stop "Google Play Protect עצרה את ההתקנה מהמחשב.";;
      *VERSION_DOWNGRADE*) stop "בטלפון כבר יש גרסה חדשה יותר.";;
      *) stop "ההתקנה לא הצליחה. הסיבה כתובה כאן למעלה.";;
    esac
  fi
  a shell cmd notification allow_listener "$PK/$PK.TapeListener" > /dev/null; a shell appops set "$PK" SYSTEM_ALERT_WINDOW allow > /dev/null
  ok=; for _ in 1 2 3 4 5 6; do a shell settings get secure enabled_notification_listeners | grep -q "$PK" && ok=1 && break; sleep 1; done
  [ -n "$ok" ] || say "נשאר צעד אחד בטלפון: בפתיחת הווקמן נוגעים ב׳לפתוח את ההרשאה׳ ומדליקים את טייפון."
  a shell am start -n "$PK/.MainActivity" > /dev/null
  say "מוכן. הווקמן פתוח עכשיו בטלפון, ואפשר לנתק את הכבל."
}
main "$@"
