#!/usr/bin/env bash
set -euo pipefail

mkdir -p bench-artifacts

RUNNER="$(adb shell pm list instrumentation | tr -d '\r' | sed -n 's/^instrumentation:\([^ ]*\).*/\1/p' | head -n 1)"
if [[ -z "$RUNNER" ]]; then
  RUNNER="ru.betterkb.mobile.test/androidx.test.runner.AndroidJUnitRunner"
fi

warm_bench() {
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am instrument -w -r -e class "$BENCH_CLASS" "$RUNNER" >/dev/null 2>&1 || true
}

run_bench() {
  local label="$1"
  local out="bench-artifacts/$label-bench.log"
  local inst="bench-artifacts/$label-instrument.txt"
  adb logcat -c >/dev/null 2>&1 || true
  set +e
  adb shell am instrument -w -r -e class "$BENCH_CLASS" "$RUNNER" >"$inst" 2>&1
  local rc=$?
  set -e
  adb logcat -d -s BKB_BENCH:I >"$out" 2>/dev/null || true
  echo "=== $label (rc=$rc) ==="
  cat "$out"
  grep -E 'INSTRUMENTATION_STATUS|FAILURES|Tests run|OK \(' "$inst" | tail -n 20 || true
  if [[ "$rc" -ne 0 ]]; then
    echo "--- instrumentation output (tail) ---"
    tail -n 80 "$inst" || true
    return "$rc"
  fi
}

adb install -r bench-apks/current-app.apk >/dev/null
adb install -r bench-apks/current-test.apk >/dev/null
adb shell pm clear ru.betterkb.mobile >/dev/null 2>&1 || true
warm_bench
run_bench current

if [[ "${HAS_BASELINE:-0}" == "1" ]]; then
  adb install -r bench-apks/baseline-app.apk >/dev/null
  adb shell pm clear ru.betterkb.mobile >/dev/null 2>&1 || true
  warm_bench
  run_bench baseline
fi
