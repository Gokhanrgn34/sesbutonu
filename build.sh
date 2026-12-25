#!/bin/sh
# APK derler. Gerekenler (Ubuntu): android-sdk-platform-23 aapt dalvik-exchange zipalign apksigner + JDK
# Kullanım: KEYSTORE=imza.keystore KEYPASS=parola ./build.sh
set -eu
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf build && mkdir -p build/gen build/classes
aapt2 compile --dir app/src/main/res -o build/res.zip
aapt2 link -I "$JAR" --manifest app/src/main/AndroidManifest.xml --java build/gen \
  --min-sdk-version 26 --target-sdk-version 33 --version-code 2 --version-name 1.1 \
  -o build/base.apk build/res.zip
javac -nowarn -encoding utf-8 -source 8 -target 8 -bootclasspath "$JAR" -d build/classes \
  $(find app/src/main/java build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -q base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass "pass:$KEYPASS" --out build/SesButonu.apk build/aligned.apk
apksigner verify build/SesButonu.apk && echo "Hazır: build/SesButonu.apk"
