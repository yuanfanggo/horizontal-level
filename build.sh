#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
: "${LEVEL_KEYSTORE:?Set LEVEL_KEYSTORE to a private signing keystore}"
: "${LEVEL_KEY_PASSWORD:?Export LEVEL_KEY_PASSWORD with the signing password}"

tools="$ANDROID_HOME/build-tools/35.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
jdk=""
if [[ -n "${JAVA_HOME:-}" ]]; then
    jdk="$JAVA_HOME/bin/"
fi

export JAVA_HOME
output="$PWD/build"
mkdir -p "$output"
work=$(mktemp -d "$output/work.XXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes" "$work/dex"

mapfile -d '' -t sources < <(find app/src/main/java -name '*.java' -print0)
"${jdk}javac" --release 8 -encoding UTF-8 -classpath "$platform" -d "$work/classes" "${sources[@]}"
"${jdk}jar" cf "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --min-api 23 --lib "$platform" --output "$work/dex" "$work/classes.jar"

"$tools/aapt2" compile --dir app/src/main/res -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest app/src/main/AndroidManifest.xml \
    -o "$work/unsigned.apk" "$work/resources.zip"
(
    cd "$work/dex"
    zip -q "$work/unsigned.apk" classes.dex
)

"$tools/zipalign" -f -p 4 "$work/unsigned.apk" "$work/aligned.apk"
"$tools/apksigner" sign --ks "$LEVEL_KEYSTORE" --ks-key-alias level \
    --ks-pass env:LEVEL_KEY_PASSWORD --out "$work/horizontal-level.apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose "$work/horizontal-level.apk"
mv "$work/horizontal-level.apk" "$output/horizontal-level.apk"
printf 'APK %s\n' "$output/horizontal-level.apk"
