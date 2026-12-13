#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export PATH="$JAVA_HOME/bin:$PATH"
tools="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-34.0.0}"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
tmp=$(mktemp -d "$PWD/build/check.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/dex" "$tmp/classes"
manifest=tests/android/AndroidManifest.xml
if [[ ${HARU_GLASS_BUILD:-0} == 1 ]]; then
    sed -e 's/package="jp.haruomi.space.check"/package="jp.haruomi.space.glass.check"/' \
        -e 's/android:targetPackage="jp.haruomi.space"/android:targetPackage="jp.haruomi.space.glass"/' \
        "$manifest" >"$tmp/AndroidManifest.xml"
    manifest="$tmp/AndroidManifest.xml"
fi
"$tools/aapt2" link -o "$tmp/test.apk" -I "$sdk" --manifest "$manifest"
javac --release 8 -classpath "$sdk:build/java.jar" -d "$tmp/classes" tests/android/HomeCheck.java
jar cf "$tmp/test.jar" -C "$tmp/classes" .
"$tools/d8" --min-api 29 --lib "$sdk" --classpath build/java.jar --output "$tmp/dex" "$tmp/test.jar"
(cd "$tmp/dex"; "$tools/aapt" add "$tmp/test.apk" classes.dex)
"$tools/zipalign" -f 4 "$tmp/test.apk" "$tmp/aligned.apk"
export HARU_PASS="${HARU_PASS:-android}"
"$tools/apksigner" sign --ks "${HARU_KEY:-$PWD/build/local.p12}" --ks-pass env:HARU_PASS --out build/check.apk "$tmp/aligned.apk"
"$tools/apksigner" verify build/check.apk
