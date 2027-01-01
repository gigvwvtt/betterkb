#!/usr/bin/env bash
# CI-only measurement harness for the Compose PoC: builds baseline and current
# debug/release APKs, times builds, and writes a concise report to OUT_DIR.
set -euo pipefail

BASELINE_DIR="${1:?usage: compose_poc_metrics.sh BASELINE_DIR CURRENT_DIR OUT_DIR}"
CURRENT_DIR="${2:?usage: compose_poc_metrics.sh BASELINE_DIR CURRENT_DIR OUT_DIR}"
OUT_DIR="${3:-metrics-out}"
mkdir -p "$OUT_DIR"
export BASELINE_REF="${BASELINE_REF:-baseline}"

now_ms() {
    date +%s%3N
}

build_repo() {
    local label="$1"
    local dir="$2"
    echo "[compose-poc] build start label=$label dir=$dir"
    local t0 t1
    t0="$(now_ms)"
    (cd "$dir" && bash tools/ci/retry.sh bash mobile/build.sh --all) >"$OUT_DIR/build-$label.log" 2>&1
    t1="$(now_ms)"
    echo "$((t1 - t0))" >"$OUT_DIR/build-$label-ms.txt"
    cp "$dir/build/betterkb-mobile-debug.apk" "$OUT_DIR/$label-debug.apk"
    cp "$dir/build/betterkb-mobile-release.apk" "$OUT_DIR/$label-release.apk"
    echo "[compose-poc] build done label=$label ms=$((t1 - t0)) debug_bytes=$(stat -c%s "$OUT_DIR/$label-debug.apk") release_bytes=$(stat -c%s "$OUT_DIR/$label-release.apk")"

    echo "[compose-poc] gradle clean build start label=$label"
    t0="$(now_ms)"
    (cd "$dir/mobile/android" && ./gradlew --no-daemon clean assembleDebug assembleRelease) >"$OUT_DIR/gradle-$label.log" 2>&1
    t1="$(now_ms)"
    echo "$((t1 - t0))" >"$OUT_DIR/gradle-$label-ms.txt"
    echo "[compose-poc] gradle clean build done label=$label ms=$((t1 - t0))"
}

build_repo baseline "$BASELINE_DIR"
build_repo current "$CURRENT_DIR"

echo "[compose-poc] capture Compose compiler reports"
if [ -d "$CURRENT_DIR/mobile/android/app/build/compose_compiler" ]; then
    mkdir -p "$OUT_DIR/compose-compiler"
    cp -R "$CURRENT_DIR/mobile/android/app/build/compose_compiler/." "$OUT_DIR/compose-compiler/"
    echo "[compose-poc] compose compiler files=$(find "$OUT_DIR/compose-compiler" -type f | wc -l)"
else
    echo "[compose-poc] compose compiler reports not found"
fi

echo "[compose-poc] capture release runtime dependency trees"
(cd "$BASELINE_DIR/mobile/android" && ./gradlew --no-daemon -q :app:dependencies --configuration releaseRuntimeClasspath) >"$OUT_DIR/dependencies-baseline.txt" 2>&1 || true
(cd "$CURRENT_DIR/mobile/android" && ./gradlew --no-daemon -q :app:dependencies --configuration releaseRuntimeClasspath) >"$OUT_DIR/dependencies-current.txt" 2>&1 || true

python3 tools/ci/compose_poc_report.py "$BASELINE_DIR" "$CURRENT_DIR" "$OUT_DIR"
