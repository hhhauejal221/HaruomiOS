#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
: "${JAVA_HOME:?Set JAVA_HOME to your JDK 17 home}"
export PATH="$JAVA_HOME/bin:$PATH"
TOOLS="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-34.0.0}"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
OUT="$PWD/build"
mkdir -p "$OUT"
TEMP=$(mktemp -d "$OUT/work.XXXXXX")
trap 'rm -rf "$TEMP"' EXIT
mkdir -p "$TEMP"/{classes,dex}
cp web/*.webp web/*.mp3 native/assets/
"$TOOLS/aapt2" compile --dir native/res -o "$OUT/resources.zip"
manifest=native/AndroidManifest.xml
if [[ ${HARU_GLASS_BUILD:-0} == 1 ]]; then
    # Install alongside the stable launcher without sharing data or task affinities.
    sed -e 's/package="jp.haruomi.space"/package="jp.haruomi.space.glass"/' \
        -e 's/android:name="\./android:name="jp.haruomi.space./g' \
        -e 's/android:taskAffinity="jp.haruomi.space\./android:taskAffinity="jp.haruomi.space.glass./g' \
        -e 's/android:label="HaruomiOS"/android:label="HaruomiOS Glass"/g' "$manifest" >"$TEMP/AndroidManifest.xml"
    manifest="$TEMP/AndroidManifest.xml"
fi
"$TOOLS/aapt2" link --manifest "$manifest" -I "$JAR" -A native/assets -o "$OUT/base.apk" "$OUT/resources.zip"
javac --release 8 -encoding UTF-8 -classpath "$JAR" -d "$TEMP/classes" native/src/jp/haruomi/space/*.java
jar cf "$OUT/java.jar" -C "$TEMP/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 29 --release --output "$TEMP/dex" "$OUT/java.jar"
(cd "$TEMP/dex"; "$TOOLS/aapt" add "$OUT/base.apk" classes.dex)
"$TOOLS/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
KEY="${HARU_KEY:-$OUT/local.p12}"
export HARU_PASS="${HARU_PASS:-android}"
if [[ ! -e "$KEY" ]]; then
    keytool -genkeypair -storetype PKCS12 -keystore "$KEY" -storepass:env HARU_PASS -keypass:env HARU_PASS -alias haru -keyalg RSA -keysize 3072 -validity 9000 -dname "CN=HaruomiOS Local Build"
fi
"$TOOLS/apksigner" sign --ks "$KEY" --ks-pass env:HARU_PASS --out "$OUT/HaruomiOS.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --verbose "$OUT/HaruomiOS.apk"
