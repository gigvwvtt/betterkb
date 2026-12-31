#!/usr/bin/env bash
# Builds betterkb Android APKs on Linux/macOS:
#   1. Blood engine cdylib for the selected ABI (app/betterkb-mobile)
#   2. JNI wrapper shared library (NDK clang)
#   3. Gradle APK (debug or release, signed with the debug key so it installs directly)
#
# Blood currently supports android-arm64 only, so arm64-v8a is the only ABI.
set -euo pipefail

usage() {
    cat <<'EOF'
usage: build.sh [--debug|--release|--all] [options]

options:
  --abi <abi>            target ABI (default: arm64-v8a; currently supported: arm64-v8a)
  --version-name <name>   override Android versionName (default from build.gradle)
  --version-code <n>      override Android versionCode (default from build.gradle)
  --list-abis             print supported ABIs
  -h, --help              show this help

Without --abi the legacy output names are used
(build/betterkb-mobile-{debug,release}.apk).
With --abi the output is build/betterkb-mobile-{debug,release}-<abi>.apk.
EOF
}

mode="debug"
abi="arm64-v8a"
abi_explicit=0
version_name=""
version_code=""

while [ "$#" -gt 0 ]; do
    case "$1" in
        --debug) mode="debug" ;;
        --release) mode="release" ;;
        --all) mode="all" ;;
        --abi)
            if [ "$#" -lt 2 ]; then
                echo "--abi requires a value" >&2
                exit 2
            fi
            abi="$2"
            abi_explicit=1
            shift
            ;;
        --abi=*)
            abi="${1#*=}"
            abi_explicit=1
            ;;
        --version-name)
            if [ "$#" -lt 2 ]; then
                echo "--version-name requires a value" >&2
                exit 2
            fi
            version_name="$2"
            shift
            ;;
        --version-name=*) version_name="${1#*=}" ;;
        --version-code)
            if [ "$#" -lt 2 ]; then
                echo "--version-code requires a value" >&2
                exit 2
            fi
            version_code="$2"
            shift
            ;;
        --version-code=*) version_code="${1#*=}" ;;
        --list-abis)
            echo "arm64-v8a"
            exit 0
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "unknown option: $1" >&2
            usage >&2
            exit 2
            ;;
    esac
    shift
done

if [ -n "$version_code" ] && ! printf '%s' "$version_code" | grep -Eq '^[0-9]+$'; then
    echo "version-code must be a non-negative integer: $version_code" >&2
    exit 2
fi

case "$abi" in
    arm64-v8a)
        blood_target="android-arm64"
        clang_prefix="aarch64-linux-android28"
        ;;
    # Add mappings here when the Blood toolchain gains more Android targets,
    # e.g. armeabi-v7a -> android-arm + armv7a-linux-androideabi28,
    # x86_64 -> android-x64 + x86_64-linux-android28.
    *)
        echo "unsupported ABI '$abi': Blood currently builds only android-arm64 (arm64-v8a)." >&2
        exit 2
        ;;
esac

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "$script_dir/.." && pwd)"
android_dir="$script_dir/android"
jni_dir="$android_dir/app/src/main/jniLibs/$abi"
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
if [ ! -x "$ndk_bin/clang" ] || [ ! -x "$ndk_bin/${clang_prefix}-clang" ]; then
    echo "NDK clang not found in $ndk_bin" >&2
    exit 1
fi

export ANDROID_HOME="$sdk"
export ANDROID_SDK_ROOT="$sdk"
export ANDROID_NDK_HOME="$ndk"
export ANDROID_NDK_ROOT="$ndk"
export BLOOD_CC="$ndk_bin/clang"

# Build only the requested ABI so the APK cannot pick up stale libraries from
# an earlier build of another architecture.
rm -rf "$android_dir/app/src/main/jniLibs"
mkdir -p "$jni_dir"

echo "[1/3] Blood engine cdylib ($blood_target for $abi)..."
(
    cd "$repo_root"
    "$blood_bin" build --release app/betterkb-mobile --emit cdylib --target "$blood_target" \
        -o "$jni_dir/libbetterkb_core.so"
)

echo "[2/3] JNI wrapper ($abi)..."
"$ndk_bin/${clang_prefix}-clang" -shared -fPIC -O2 \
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
gradle_args=(--no-daemon)
if [ -n "$version_name" ]; then
    gradle_args+=("-PbetterkbVersionName=$version_name")
fi
if [ -n "$version_code" ]; then
    gradle_args+=("-PbetterkbVersionCode=$version_code")
fi
(
    cd "$android_dir"
    ./gradlew "${gradle_args[@]}" "${tasks[@]}"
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
    local name="betterkb-mobile-$variant"
    if [ "$abi_explicit" -eq 1 ]; then
        name="$name-$abi"
    fi
    local out="$out_dir/$name.apk"
    cp -f "$apk" "$out"
    echo "APK: $out ($(du -h "$out" | cut -f1))"
}

if [ "$mode" = "debug" ] || [ "$mode" = "all" ]; then
    copy_apk debug
fi
if [ "$mode" = "release" ] || [ "$mode" = "all" ]; then
    copy_apk release
fi
