#!/usr/bin/env bash
# Builds betterkb Android APKs on Linux/macOS:
#   1. Blood engine cdylib for arm64 Android (app/betterkb-mobile)
#   2. JNI wrapper shared library (NDK clang)
#   3. Gradle APK (debug or release, signed with the debug key so it installs directly)
set -euo pipefail

mode="debug"
case "${1:-}" in
    --debug) mode="debug" ;;
    --release) mode="release" ;;
    --all) mode="all" ;;
    -h|--help)
        echo "usage: $0 [--debug|--release|--all]"
        exit 0
        ;;
    "")
        ;;
    *)
        echo "unknown option: $1" >&2
        echo "usage: $0 [--debug|--release|--all]" >&2
        exit 2
        ;;
esac

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "$script_dir/.." && pwd)"
android_dir="$script_dir/android"
jni_dir="$android_dir/app/src/main/jniLibs/arm64-v8a"
jni_source="$android_dir/app/src/main/jni/betterkb_jni.c"
blood_bin="${BLOOD:-blood}"

find_sdk() {
    local candidate
    for candidate in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk"; do
        if [ -n "$candidate" ] && [ -d "$candidate/build-tools" ]; then
            printf '%s\n' "$candidate"
            return 0
        fi
    done
    return 1
}

sdk="$(find_sdk || true)"
if [ -z "$sdk" ]; then
    echo "Android SDK not found. Set ANDROID_HOME." >&2
    exit 1
fi

ndk="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [ -z "$ndk" ] || [ ! -d "$ndk" ]; then
    ndk="$(ls -1d "$sdk"/ndk/* 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [ -z "$ndk" ] || [ ! -d "$ndk" ]; then
    echo "Android NDK not found. Set ANDROID_NDK_HOME." >&2
    exit 1
fi

case "$(uname -s)-$(uname -m)" in
    Linux-x86_64) ndk_host="linux-x86_64" ;;
    Linux-aarch64|Linux-arm64) ndk_host="linux-x86_64" ;;
    Darwin-arm64) ndk_host="darwin-x86_64" ;;
    Darwin-x86_64) ndk_host="darwin-x86_64" ;;
    *)
        echo "unsupported host: $(uname -s)-$(uname -m)" >&2
        exit 1
        ;;
esac

ndk_bin="$ndk/toolchains/llvm/prebuilt/$ndk_host/bin"
if [ ! -x "$ndk_bin/clang" ] || [ ! -x "$ndk_bin/aarch64-linux-android28-clang" ]; then
    echo "NDK clang not found in $ndk_bin" >&2
    exit 1
fi

export ANDROID_HOME="$sdk"
export ANDROID_SDK_ROOT="$sdk"
export ANDROID_NDK_HOME="$ndk"
export ANDROID_NDK_ROOT="$ndk"
export BLOOD_CC="$ndk_bin/clang"

mkdir -p "$jni_dir"

echo "[1/3] Blood engine cdylib (android-arm64)..."
(
    cd "$repo_root"
    "$blood_bin" build --release app/betterkb-mobile --emit cdylib --target android-arm64 \
        -o "$jni_dir/libbetterkb_core.so"
)

echo "[2/3] JNI wrapper..."
"$ndk_bin/aarch64-linux-android28-clang" -shared -fPIC -O2 \
    "$jni_source" \
    -L"$jni_dir" -lbetterkb_core -llog '-Wl,-rpath,$ORIGIN' \
    -o "$jni_dir/libbetterkb_jni.so"

echo "[3/3] Gradle APK..."
printf 'sdk.dir=%s\n' "$sdk" > "$android_dir/local.properties"
chmod +x "$android_dir/gradlew"

tasks=()
case "$mode" in
    debug) tasks=(assembleDebug) ;;
    release) tasks=(assembleRelease) ;;
    all) tasks=(assembleDebug assembleRelease) ;;
esac
(
    cd "$android_dir"
    ./gradlew --no-daemon "${tasks[@]}"
)

out_dir="$repo_root/build"
mkdir -p "$out_dir"

copy_apk() {
    local variant="$1"
    local apk="$android_dir/app/build/outputs/apk/$variant/app-$variant.apk"
    if [ ! -f "$apk" ]; then
        echo "APK not found: $apk" >&2
        exit 1
    fi
    local out="$out_dir/betterkb-mobile-$variant.apk"
    cp -f "$apk" "$out"
    echo "APK: $out ($(du -h "$out" | cut -f1))"
}

if [ "$mode" = "debug" ] || [ "$mode" = "all" ]; then
    copy_apk debug
fi
if [ "$mode" = "release" ] || [ "$mode" = "all" ]; then
    copy_apk release
fi
