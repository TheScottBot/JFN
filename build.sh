#!/bin/zsh
# Builds and signs build/roamshare.apk using the Android SDK, a JDK and Android Studio's Kotlin compiler.
set -e
cd "${0:A:h}"
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/36.0.0 JAR=$SDK/platforms/android-34/android.jar
KOTLIN=${KOTLIN_HOME:-/Applications/Android Studio.app/Contents/plugins/Kotlin/kotlinc}
STDLIB=$KOTLIN/lib/kotlin-stdlib.jar
kotlin() { sh "$KOTLIN/bin/kotlinc" -jvm-target 17 -nowarn "$@"; }
rm -rf build && mkdir -p build/test build/classes build/dex

kotlin -d build/test src/local/roamshare/{MapLink,Resolver}.kt test/local/roamshare/*.kt & tests=$!
kotlin -cp $JAR -d build/classes src/local/roamshare/*.kt & app=$!
wait $tests; wait $app
java -cp "build/test:$STDLIB" local.roamshare.MainKt

(cd build/classes && zip -qr ../classes.jar .)
java -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api 29 --lib $JAR \
    --pg-conf shrink.pro --output build/dex build/classes.jar "$STDLIB"
$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -I $JAR --manifest AndroidManifest.xml -o build/base.apk build/res.zip
(cd build/dex && zip -q ../base.apk classes.dex)
$BT/zipalign -f 4 build/base.apk build/roamshare.apk
$BT/apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android build/roamshare.apk
sh test/apk.sh build/roamshare.apk $BT
$BT/apksigner verify build/roamshare.apk && ls -l build/roamshare.apk
