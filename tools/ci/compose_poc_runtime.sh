#!/usr/bin/env bash
# Emulator-only runtime measurements for baseline SettingsActivity vs Compose PoC.
# Runs inside reactivecircus/android-emulator-runner after both debug APKs exist.
set -euo pipefail

PKG="ru.betterkb.mobile"
BASE_APK="${BASE_APK:-runtime-apks/baseline.apk}"
CURR_APK="${CURR_APK:-runtime-apks/current.apk}"
OUT_DIR="${OUT_DIR:-runtime-out}"
TRIALS="${TRIALS:-3}"
BASE_ACTIVITY="$PKG/.SettingsActivity"
CURR_ACTIVITY="$PKG/.composepoc.ComposePocActivity"

mkdir -p "$OUT_DIR"
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do
    sleep 2
done
adb shell input keyevent 82 >/dev/null 2>&1 || true
sleep 2

size_line="$(adb shell wm size | tr -d '\r' | awk -F': ' '/Physical size/ {print $2}' | head -n 1)"
if [ -z "$size_line" ]; then
    size_line="1080x2400"
fi
screen_w="${size_line%x*}"
screen_h="${size_line#*x}"
swipe_x=$((screen_w / 2))
swipe_y1=$((screen_h * 62 / 100))
swipe_y2=$((screen_h * 28 / 100))
scroll_wait_y1=$((screen_h * 72 / 100))
scroll_wait_y2=$((screen_h * 42 / 100))
echo "[compose-poc] emulator screen=${screen_w}x${screen_h} swipe=(${swipe_x},${swipe_y1})->(${swipe_x},${swipe_y2})"

parse_total_time() {
    tr -d '\r' <"$1" | awk '
        $1 == "TotalTime:" { total = $2 }
        $1 == "WaitTime:" { wait = $2 }
        END {
            if (total != "") print total
            else if (wait != "") print wait
        }'
}

parse_displayed_ms() {
    local file="$1"
    local simple="$2"
    local raw
    raw="$(tr -d '\r' <"$file" | grep -F "Displayed " | grep -F "$simple" | tail -n 1 | grep -oE '\+[0-9]+(s[0-9]+)?ms' | tail -n 1 || true)"
    if [ -z "$raw" ]; then
        return 0
    fi
    raw="${raw#+}"
    if [[ "$raw" =~ ^([0-9]+)s([0-9]+)ms$ ]]; then
        echo $((BASH_REMATCH[1] * 1000 + BASH_REMATCH[2]))
    elif [[ "$raw" =~ ^([0-9]+)ms$ ]]; then
        echo "${BASH_REMATCH[1]}"
    fi
}

parse_gfx_value() {
    local file="$1" pattern="$2"
    tr -d '\r' <"$file" | grep -m1 -E "$pattern" | awk -F':' '{print $2}' | tr -dc '0-9.' || true
}

parse_mem_pss() {
    local file="$1"
    python3 - "$file" <<'PY'
import re, sys
text = open(sys.argv[1], errors="replace").read()
m = re.search(r"TOTAL PSS:\s+([0-9]+)", text)
if not m:
    m = re.search(r"^\s*TOTAL\s+([0-9]+)\s+[0-9]+", text, re.M)
print(m.group(1) if m else "")
PY
}

find_text_center() {
    local label="$1"
    local dump_local="$OUT_DIR/window-dump.xml"
    adb shell uiautomator dump /sdcard/window_dump.xml >/dev/null 2>&1 || return 1
    adb shell cat /sdcard/window_dump.xml > "$dump_local" 2>/dev/null || return 1
    python3 - "$dump_local" "$label" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, needle = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(1)
for node in root.iter("node"):
    values = [node.attrib.get("text", ""), node.attrib.get("content-desc", "")]
    if any(needle.casefold() in value.casefold() for value in values if value):
        bounds = node.attrib.get("bounds", "")
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            if x2 > x1 and y2 > y1:
                print((x1 + x2) // 2, (y1 + y2) // 2)
                sys.exit(0)
sys.exit(1)
PY
}

measure_branch() {
    local label="$1"
    local apk="$2"
    local activity="$3"
    local simple="${activity##*\.}"
    local launch_file="$OUT_DIR/launch-$label.tsv"

    adb uninstall "$PKG" >/dev/null 2>&1 || true
    adb install -r "$apk" > "$OUT_DIR/install-$label.txt" 2>&1
    adb shell pm clear "$PKG" >/dev/null 2>&1 || true

    # One warmup cold launch extracts engine data so measured cold starts compare UI, not first unpack.
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb shell am start -W -n "$activity" > "$OUT_DIR/warmup-$label.txt" 2>&1 || true
    sleep 5
    adb shell am force-stop "$PKG" || true
    sleep 1

    printf 'trial\tcold_ms\tcold_ttff_ms\twarm_ms\twarm_ttff_ms\n' > "$launch_file"
    for trial in $(seq 1 "$TRIALS"); do
        local cold_ms warm_ms cold_ttff warm_ttff
        adb shell am force-stop "$PKG" || true
        sleep 1
        adb logcat -c >/dev/null 2>&1 || true
        adb shell am start -W -n "$activity" > "$OUT_DIR/cold-start-$label-$trial.txt" 2>&1
        cold_ms="$(parse_total_time "$OUT_DIR/cold-start-$label-$trial.txt")"
        sleep 0.5
        adb logcat -d > "$OUT_DIR/cold-logcat-$label-$trial.txt" 2>/dev/null || true
        cold_ttff="$(parse_displayed_ms "$OUT_DIR/cold-logcat-$label-$trial.txt" "$simple")"
        if [ -z "$cold_ms" ]; then
            echo "ERROR: cold start failed for $label trial $trial" >&2
            cat "$OUT_DIR/cold-start-$label-$trial.txt" >&2
            return 1
        fi
        if [ "$trial" -eq 1 ]; then
            cp "$OUT_DIR/cold-logcat-$label-$trial.txt" "$OUT_DIR/logcat-$label.txt"
        fi
        # Warm launch: BACK finishes the Activity while the app process stays warm.
        adb shell input keyevent 4 >/dev/null 2>&1 || true
        sleep 1
        adb logcat -c >/dev/null 2>&1 || true
        adb shell am start -W -n "$activity" > "$OUT_DIR/warm-start-$label-$trial.txt" 2>&1
        warm_ms="$(parse_total_time "$OUT_DIR/warm-start-$label-$trial.txt")"
        sleep 0.5
        adb logcat -d > "$OUT_DIR/warm-logcat-$label-$trial.txt" 2>/dev/null || true
        warm_ttff="$(parse_displayed_ms "$OUT_DIR/warm-logcat-$label-$trial.txt" "$simple")"
        if [ -z "$warm_ms" ]; then
            echo "ERROR: warm start failed for $label trial $trial" >&2
            cat "$OUT_DIR/warm-start-$label-$trial.txt" >&2
            return 1
        fi
        printf '%s\t%s\t%s\t%s\t%s\n' "$trial" "$cold_ms" "${cold_ttff:-0}" "$warm_ms" "${warm_ttff:-0}" >> "$launch_file"
    done

    # Scroll jank: launch, let engine/content settle, reset gfxinfo, swipe the list five times.
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb shell am start -W -n "$activity" > "$OUT_DIR/scroll-start-$label.txt" 2>&1
    sleep 6
    adb logcat -d > "$OUT_DIR/logcat-settled-$label.txt" 2>/dev/null || true
    adb exec-out screencap -p > "$OUT_DIR/screenshot-$label.png" 2>/dev/null || true
    adb shell dumpsys meminfo "$PKG" > "$OUT_DIR/meminfo-$label.txt" 2>&1 || true
    adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
    for _ in 1 2 3 4 5; do
        adb shell input swipe "$swipe_x" "$swipe_y1" "$swipe_x" "$swipe_y2" 260
        sleep 0.3
    done
    sleep 1
    adb shell dumpsys gfxinfo "$PKG" > "$OUT_DIR/gfxinfo-$label.txt" 2>&1
    adb exec-out screencap -p > "$OUT_DIR/screenshot-$label-scrolled.png" 2>/dev/null || true
    local total janky p50 p90 p95 p99 pss
    total="$(parse_gfx_value "$OUT_DIR/gfxinfo-$label.txt" 'Total frames rendered:')"
    janky="$(tr -d '\r' <"$OUT_DIR/gfxinfo-$label.txt" | grep -m1 'Janky frames:' | sed -E 's/.*Janky frames: ([0-9]+).*/\1/' || true)"
    p50="$(parse_gfx_value "$OUT_DIR/gfxinfo-$label.txt" '50th percentile:')"
    p90="$(parse_gfx_value "$OUT_DIR/gfxinfo-$label.txt" '90th percentile:')"
    p95="$(parse_gfx_value "$OUT_DIR/gfxinfo-$label.txt" '95th percentile:')"
    p99="$(parse_gfx_value "$OUT_DIR/gfxinfo-$label.txt" '99th percentile:')"
    pss="$(parse_mem_pss "$OUT_DIR/meminfo-$label.txt")"
    echo "[compose-poc] scroll label=$label frames=${total:-na} janky=${janky:-na} p50=${p50:-na} p90=${p90:-na} p95=${p95:-na} p99=${p99:-na} pss_kb=${pss:-na}"

    # Toggle interaction frame stats: locate the localized "Swipe typing" row and tap it repeatedly.
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb shell am start -W -n "$activity" > "$OUT_DIR/toggle-start-$label.txt" 2>&1
    sleep 6
    local coords=""
    for _ in 1 2 3 4 5 6 7 8; do
        coords="$(find_text_center "Swipe typing" || true)"
        if [ -n "$coords" ]; then
            break
        fi
        adb shell input swipe "$swipe_x" "$scroll_wait_y1" "$swipe_x" "$scroll_wait_y2" 220
        sleep 0.4
    done
    if [ -n "$coords" ]; then
        local tap_x tap_y
        tap_x="$(echo "$coords" | awk '{print $1}')"
        tap_y="$(echo "$coords" | awk '{print $2}')"
        echo "[compose-poc] toggle label=$label coords=($tap_x,$tap_y)"
        adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
        for _ in 1 2 3 4 5 6; do
            adb shell input tap "$tap_x" "$tap_y"
            sleep 0.35
        done
        sleep 1
        adb shell dumpsys gfxinfo "$PKG" > "$OUT_DIR/gfxinfo-toggle-$label.txt" 2>&1
    else
        echo "[compose-poc] toggle label=$label skipped reason=row_not_found"
        echo "skipped: row_not_found" > "$OUT_DIR/gfxinfo-toggle-$label.txt"
    fi

    # Russian-locale screenshots for readability review on the owner device language.
    adb shell cmd locale set-app-locales "$PKG" --user 0 --locales ru-RU >/dev/null 2>&1 || true
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb shell am start -W -n "$activity" > "$OUT_DIR/ru-start-$label.txt" 2>&1 || true
    sleep 5
    adb exec-out screencap -p > "$OUT_DIR/screenshot-$label-ru.png" 2>/dev/null || true
    adb shell input swipe "$swipe_x" "$scroll_wait_y1" "$swipe_x" "$scroll_wait_y2" 240
    sleep 0.5
    adb shell input swipe "$swipe_x" "$scroll_wait_y1" "$swipe_x" "$scroll_wait_y2" 240
    sleep 0.5
    adb exec-out screencap -p > "$OUT_DIR/screenshot-$label-ru-scrolled.png" 2>/dev/null || true
}

measure_branch baseline "$BASE_APK" "$BASE_ACTIVITY"
measure_branch current "$CURR_APK" "$CURR_ACTIVITY"

python3 - "$OUT_DIR" <<'PY'
import sys
from pathlib import Path

out = Path(sys.argv[1])
labels = [("baseline", "SettingsActivity (Java/XML)"), ("current", "ComposePocActivity (Compose/M3)")]

def launch_values(label: str):
    rows = []
    path = out / f"launch-{label}.tsv"
    if not path.is_file():
        return rows
    for line in path.read_text().splitlines()[1:]:
        parts = line.split("\t")
        if len(parts) >= 5:
            rows.append(parts)
    return rows

def mean_launch(label: str) -> tuple:
    rows = launch_values(label)
    cold = [float(r[1]) for r in rows]
    cold_ttff = [float(r[2]) for r in rows if float(r[2]) > 0]
    warm = [float(r[3]) for r in rows]
    warm_ttff = [float(r[4]) for r in rows if float(r[4]) > 0]
    avg = lambda values: sum(values) / len(values) if values else 0.0
    return avg(cold), avg(cold_ttff), avg(warm), avg(warm_ttff)

def gfx(label: str, key: str, prefix: str = "gfxinfo") -> str:
    path = out / f"{prefix}-{label}.txt"
    if not path.is_file():
        return "na"
    text = path.read_text(errors="replace")
    for line in text.splitlines():
        if key in line:
            if key == "Janky frames:":
                return line.split("Janky frames:", 1)[1].strip().split()[0]
            if key == "Total frames rendered:":
                return line.split(":", 1)[1].strip()
            return line.split(":", 1)[1].strip().replace("ms", "")
    return "na"

def mem_pss(label: str) -> str:
    import re
    path = out / f"meminfo-{label}.txt"
    if not path.is_file():
        return "na"
    text = path.read_text(errors="replace")
    m = re.search(r"TOTAL PSS:\s+([0-9]+)", text)
    if not m:
        m = re.search(r"^\s*TOTAL\s+([0-9]+)\s+[0-9]+", text, re.M)
    return m.group(1) if m else "na"

lines = [
    "# Compose PoC emulator runtime measurements",
    "",
    "| Screen | Cold launch ms | Cold TTFF ms | Warm launch ms | Warm TTFF ms | Total PSS kB |",
    "|---|---:|---:|---:|---:|---:|",
]
for label, name in labels:
    cold, cold_ttff, warm, warm_ttff = mean_launch(label)
    lines.append(
        f"| {name} | {cold:.1f} | {cold_ttff:.1f} | {warm:.1f} | {warm_ttff:.1f} | {mem_pss(label)} |"
    )
lines += [
    "",
    "## Scroll jank (`dumpsys gfxinfo`, five swipes)",
    "",
    "| Screen | Frames | Janky frames | p50 ms | p90 ms | p95 ms | p99 ms |",
    "|---|---:|---:|---:|---:|---:|---:|",
]
for label, name in labels:
    lines.append(
        f"| {name} | {gfx(label, 'Total frames rendered:')} | {gfx(label, 'Janky frames:')} | "
        f"{gfx(label, '50th percentile:')} | {gfx(label, '90th percentile:')} | "
        f"{gfx(label, '95th percentile:')} | {gfx(label, '99th percentile:')} |"
    )
lines += [
    "",
    "## Toggle interaction jank (six taps on the Swipe typing row)",
    "",
    "| Screen | Frames | Janky frames | p50 ms | p90 ms | p95 ms | p99 ms |",
    "|---|---:|---:|---:|---:|---:|---:|",
]
for label, name in labels:
    lines.append(
        f"| {name} | {gfx(label, 'Total frames rendered:', 'gfxinfo-toggle')} | "
        f"{gfx(label, 'Janky frames:', 'gfxinfo-toggle')} | "
        f"{gfx(label, '50th percentile:', 'gfxinfo-toggle')} | "
        f"{gfx(label, '90th percentile:', 'gfxinfo-toggle')} | "
        f"{gfx(label, '95th percentile:', 'gfxinfo-toggle')} | "
        f"{gfx(label, '99th percentile:', 'gfxinfo-toggle')} |"
    )
lines += [
    "",
    "## Compose structured debug timings (logcat `betterkb.compose`)",
    "",
    "```",
]
logcat = out / "logcat-settled-current.txt"
if not logcat.is_file():
    logcat = out / "logcat-current.txt"
if logcat.is_file():
    events = [line for line in logcat.read_text(errors="replace").splitlines() if "compose.poc" in line]
    lines.extend(events[-40:])
else:
    lines.append("logcat not available")
lines += [
    "```",
    "",
    "Notes:",
    "- Launch/TTFF uses `am start -W` TotalTime plus `ActivityTaskManager: Displayed` from logcat (`+Nms` after launch), averaged over measured trials after one warmup cold launch. Cold = `am force-stop` before start; warm = BACK finishes the Activity and `am start -W` recreates it with the process alive.",
    "- Scroll/toggle metrics come from `dumpsys gfxinfo`; the emulator uses SwiftShader software GPU, so compare baseline vs current deltas rather than absolute device numbers.",
    "- Toggle taps use `uiautomator dump` to locate the localized `Swipe typing` row on both screens; if the node is missing the script records `skipped: row_not_found`.",
    "- Theme-switch interaction frames are not automated in this hook; measure them on a device or extend the instrumentation benchmark.",
    "- Screenshots `screenshot-baseline.png` and `screenshot-current.png` are captured before scrolling; `*-ru.png` and `*-ru-scrolled.png` use the app locale `ru-RU` for readability review.",
]
summary = "\n".join(lines) + "\n"
(out / "runtime-summary.md").write_text(summary)
print(summary)
PY
