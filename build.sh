#!/bin/sh
# Every check, then the debug and release apps. The hooks run this on a copy.
# The build cache is only on here: GitHub's code scanning must see the Kotlin being compiled.
set -eu
cd "$(dirname "$0")"
ANDROID_HOME=${ANDROID_HOME:-$HOME/Library/Android/sdk}
export ANDROID_HOME
./gradlew --build-cache --console=plain -q check assembleDebug assembleRelease
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
for app in app/build/outputs/apk/release/*.apk; do
    sh test/apk.sh "$app" "$tools"
    ls -l "$app"
done
