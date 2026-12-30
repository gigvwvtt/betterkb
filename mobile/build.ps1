# Builds the betterkb Android APK:
#   1. Blood engine cdylib for arm64 Android (app/betterkb-mobile)
#   2. JNI wrapper shared library (NDK clang)
#   3. Gradle APK (debug or release, signed with the debug key so it installs directly)
param(
    [switch]$Release,
    [string]$Blood = "blood"
)

$ErrorActionPreference = "Stop"
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$androidDir = Join-Path $PSScriptRoot "android"
$jniDir = Join-Path $androidDir "app\src\main\jniLibs\arm64-v8a"
$jniSource = Join-Path $androidDir "app\src\main\jni\betterkb_jni.c"

function Find-Sdk {
    foreach ($candidate in @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "D:\Programs\Android\Sdk", "$env:LOCALAPPDATA\Android\Sdk")) {
        if ($candidate -and (Test-Path (Join-Path $candidate "build-tools"))) { return $candidate }
    }
    throw "Android SDK not found. Set ANDROID_HOME."
}

$sdk = Find-Sdk
$ndk = $env:ANDROID_NDK_HOME
if (-not $ndk -or -not (Test-Path $ndk)) {
    $ndk = $env:ANDROID_NDK_ROOT
}
if (-not $ndk -or -not (Test-Path $ndk)) {
    $ndkCandidate = Get-ChildItem (Join-Path $sdk "ndk") -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    if ($ndkCandidate) { $ndk = $ndkCandidate.FullName }
}
if (-not $ndk -or -not (Test-Path $ndk)) {
    throw "Android NDK not found. Set ANDROID_NDK_HOME."
}

$env:ANDROID_HOME = $sdk
$env:ANDROID_NDK_HOME = $ndk
$env:ANDROID_NDK_ROOT = $ndk
$ndkBin = Join-Path $ndk "toolchains\llvm\prebuilt\windows-x86_64\bin"
$env:BLOOD_CC = Join-Path $ndkBin "clang.exe"

New-Item -ItemType Directory -Force $jniDir | Out-Null

Write-Host "[1/3] Blood engine cdylib (android-arm64)..."
Push-Location $repoRoot
try {
    & $Blood build --release app/betterkb-mobile --emit cdylib --target android-arm64 -o (Join-Path $jniDir "libbetterkb_core.so")
    if ($LASTEXITCODE -ne 0) { throw "blood build failed ($LASTEXITCODE)" }
} finally {
    Pop-Location
}

Write-Host "[2/3] JNI wrapper..."
$ndkClang = Join-Path $ndkBin "aarch64-linux-android28-clang.cmd"
if (-not (Test-Path $ndkClang)) { $ndkClang = Join-Path $ndkBin "aarch64-linux-android28-clang" }
& $ndkClang -shared -fPIC -O2 `
    $jniSource `
    "-L$jniDir" -lbetterkb_core -llog "-Wl,-rpath,`$ORIGIN" `
    -o (Join-Path $jniDir "libbetterkb_jni.so")
if ($LASTEXITCODE -ne 0) { throw "NDK clang failed ($LASTEXITCODE)" }

Write-Host "[3/3] Gradle APK..."
Set-Content -Path (Join-Path $androidDir "local.properties") -Value "sdk.dir=$($sdk -replace '\\', '\\')" -Encoding ascii
$task = if ($Release) { "assembleRelease" } else { "assembleDebug" }
Push-Location $androidDir
try {
    & (Join-Path $androidDir "gradlew.bat") --no-daemon $task
    if ($LASTEXITCODE -ne 0) { throw "gradle $task failed ($LASTEXITCODE)" }
} finally {
    Pop-Location
}

$apk = if ($Release) {
    Join-Path $androidDir "app\build\outputs\apk\release\app-release.apk"
} else {
    Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk"
}
if (-not (Test-Path $apk)) { throw "APK not found: $apk" }
$outDir = Join-Path $repoRoot "build"
New-Item -ItemType Directory -Force $outDir | Out-Null
$suffix = if ($Release) { "release" } else { "debug" }
$out = Join-Path $outDir "betterkb-mobile-$suffix.apk"
Copy-Item $apk $out -Force
Write-Host "APK: $out ($([math]::Round((Get-Item $out).Length / 1MB, 2)) MB)"
