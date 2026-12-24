#!/bin/zsh
# End to end checks on a connected, unlocked phone with Wahoo installed. Run by hand, never by a hook:
# each case opens Wahoo's prompt, then closes it. Do not tap Navigate while it runs.
#     test/phone.sh [LAT,LNG]
set -eu
at=${1:-51.500729,-0.124625}
link="https://www.google.com/maps/search/?api=1&query=${at/,/%2C}"
failed=0

fail() { echo "FAILED: $1"; failed=1; }
adb shell dumpsys window | grep -q isKeyguardShowing=false || { echo "Unlock the phone first"; exit 1; }

prompt_shows() {
    adb shell 'uiautomator dump /sdcard/jfn.xml >/dev/null; cat /sdcard/jfn.xml; rm -f /sdcard/jfn.xml' |
        grep -qF 'Share location to ELEMNT?'
}
share() { adb shell "am start -n local.roamshare/.ShareActivity $1" >/dev/null; sleep 2; }
opens() {
    share "$2"
    if prompt_shows || prompt_shows; then echo "ok: $1"; adb shell input keyevent KEYCODE_BACK; sleep 2
    else fail "$1: no prompt (or it was closed by hand)"; fi
}
send="-a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT"

prompt_shows && { echo "Close Wahoo's prompt first"; exit 1; }
opens "Google link" "$send '$link'"
opens "coordinates" "$send '$at'"
opens "geo link" "-a android.intent.action.VIEW -d 'geo:0,0?q=$at'"
share "$send 'hello there'"
if prompt_shows; then fail "text with no link opened Wahoo"; else echo "ok: text with no link"; fi
exit $failed
