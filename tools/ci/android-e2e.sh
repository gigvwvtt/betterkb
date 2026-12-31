#!/usr/bin/env bash
set -euo pipefail

export PATH="$HOME/.maestro/bin:$PATH"

flow="${E2E_FLOW:-all}"
tag="${E2E_TAG:-}"
args=(--apk build/betterkb-mobile-debug.apk --backup-dir e2e-artifacts/backups --timeout 900)
if [[ "$flow" != "all" ]]; then
  args+=(--flow "$flow")
fi
if [[ -n "$tag" ]]; then
  args+=(--tag "$tag")
fi

python3 tools/maestro_e2e.py --self-test

rc=0
python3 tools/maestro_e2e.py "${args[@]}" > e2e.log 2>&1 || rc=$?
cat e2e.log

if [[ "$rc" -eq 0 ]]; then
  (
    cd mobile/android
    bash ../../tools/ci/retry.sh ./gradlew --no-daemon connectedDebugAndroidTest
  ) || rc=$?
fi

exit "$rc"
