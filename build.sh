#!/bin/sh
# Every check, then the debug and release apps. The hooks run this on a copy.
set -eu
cd "$(dirname "$0")"
ANDROID_HOME=${ANDROID_HOME:-$HOME/Library/Android/sdk}
export ANDROID_HOME
./gradlew --console=plain -q check assembleDebug assembleRelease
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
for app in app/build/outputs/apk/release/*.apk; do
    sh test/apk.sh "$app" "$tools"
    ls -l "$app"
done
