#!/usr/bin/env bash
# Retry a command a few times for flaky network/build steps (e.g. Maven 429).
set -uo pipefail

attempts="${RETRY_ATTEMPTS:-3}"
delay="${RETRY_DELAY:-15}"
if [ "$#" -eq 0 ]; then
    echo "usage: retry.sh COMMAND [ARGS...]" >&2
    exit 2
fi

for i in $(seq 1 "$attempts"); do
    "$@"
    rc=$?
    if [ "$rc" -eq 0 ]; then
        exit 0
    fi
    if [ "$i" -eq "$attempts" ]; then
        exit "$rc"
    fi
    echo "retry.sh: attempt $i/$attempts failed (rc=$rc), retrying in ${delay}s" >&2
    sleep "$delay"
done
