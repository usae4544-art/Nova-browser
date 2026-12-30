#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
if [ -z "${ANDROID_NDK_HOME:-}" ]; then
    if [ -n "${ANDROID_NDK_ROOT:-}" ] && [ -d "$ANDROID_NDK_ROOT" ]; then
        export ANDROID_NDK_HOME="$ANDROID_NDK_ROOT"
    else
        export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
    fi
fi
if [ -z "${ANDROID_PLATFORM:-}" ]; then
    if [ -f "$ANDROID_HOME/platforms/android-35/android.jar" ]; then
        export ANDROID_PLATFORM="android-35"
    else
        DETECTED_PLATFORM="$(find "$ANDROID_HOME/platforms" -maxdepth 1 -type d -name 'android-*' | sort -V | tail -n 1 | xargs -r basename || true)"
        export ANDROID_PLATFORM="${DETECTED_PLATFORM:-android-35}"
    fi
fi
export ANDROID_JAR="${ANDROID_JAR:-$ANDROID_HOME/platforms/$ANDROID_PLATFORM/android.jar}"

echo "==> Using ANDROID_HOME=$ANDROID_HOME"
echo "==> Using ANDROID_NDK_HOME=$ANDROID_NDK_HOME"
echo "==> Using ANDROID_JAR=$ANDROID_JAR"

echo "==> 1/3 Building pure Rust libnova_app.so (arm64-v8a, release)..."
cargo ndk -t arm64-v8a --platform 24 -o "$ROOT_DIR/android-rust/app/src/main/jniLibs" \
    build --release -p nova-app --lib

echo "==> 2/3 Packaging Android APK via Gradle..."
echo "sdk.dir=$ANDROID_HOME" > "$ROOT_DIR/android-rust/local.properties"
"$ROOT_DIR/gradlew" -p "$ROOT_DIR/android-rust" assembleDebug --no-daemon

APK="$ROOT_DIR/android-rust/app/build/outputs/apk/debug/app-debug.apk"
echo "==> 3/3 Built Pure Rust Nova Browser APK:"
ls -lh "$APK"
