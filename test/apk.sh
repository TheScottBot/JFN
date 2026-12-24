#!/bin/sh
# Checks the built app itself: what Android will see, before it reaches a phone.
set -eu
apk=$1 tools=$2
manifest=$("$tools/aapt2" dump xmltree --file AndroidManifest.xml "$apk")
badging=$("$tools/aapt2" dump badging "$apk")
count=0
has() { printf '%s' "$2" | grep -qF "$3" || { echo "FAILED: $1" >&2; exit 1; }; count=$((count + 1)); }
has "appears in the share list" "$manifest" '"android.intent.action.SEND"'
has "takes shared text" "$manifest" '"text/plain"'
has "opens geo links" "$manifest" '"geo"'
has "share list name" "$("$tools/aapt2" dump strings "$apk")" "JFN"
has "app ID" "$badging" "package: name='fyi.punkdev.jfn'"
has "app name" "$badging" "application: label='Just Fucking Navigate'"
has "can see Wahoo" "$manifest" '"com.wahoofitness.fitness"'
has "screen survived shrinking" "$("$tools/dexdump" "$apk")" "'Lfyi/punkdev/jfn/ShareActivity;'"
permissions=$(printf '%s\n' "$badging" | grep '^uses-permission')
[ "$permissions" = "uses-permission: name='android.permission.INTERNET'" ] ||
    { echo "FAILED: internet is the only permission: $permissions" >&2; exit 1; }
echo "$((count + 1)) app checks passed"
