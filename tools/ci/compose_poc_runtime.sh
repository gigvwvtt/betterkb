#!/usr/bin/env bash
# Emulator-only runtime measurements for baseline SettingsActivity vs Compose PoC.
# Runs inside reactivecircus/android-emulator-runner after both debug APKs exist.
set -euo pipefail

PKG="ru.betterkb.mobile"
BASE_APK="${BASE_APK:-runtime-apks/baseline.apk}"
CURR_APK="${CURR_APK:-runtime-apks/current.apk}"
OUT_DIR="${OUT_DIR:-runtime-out}"
PRIOR_ROOT="${PRIOR_ROOT:-$(pwd)}"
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

refresh_dump() {
    adb shell uiautomator dump /sdcard/window_dump.xml >/dev/null 2>&1 || return 1
    adb shell cat /sdcard/window_dump.xml > "$OUT_DIR/window-dump.xml" 2>/dev/null || return 1
}

check_dump() {
    local needle="$1"
    python3 - "$OUT_DIR/window-dump.xml" "$needle" <<'PY'
import sys, xml.etree.ElementTree as ET
path, needle = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(1)
for node in root.iter("node"):
    for key in ("text", "content-desc"):
        if needle.casefold() in node.attrib.get(key, "").casefold():
            sys.exit(0)
sys.exit(1)
PY
}

tap_text() {
    local coords
    coords="$(find_text_center "$1" || true)"
    if [ -z "$coords" ]; then
        return 1
    fi
    adb shell input tap $coords
}

find_switch_right_of() {
    local label="$1"
    refresh_dump || return 1
    python3 - "$OUT_DIR/window-dump.xml" "$label" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, label = sys.argv[1], sys.argv[2]
root = ET.parse(path).getroot()
def box(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    return tuple(map(int, m.groups())) if m else None
label_box = None
for node in root.iter("node"):
    if label.casefold() in node.attrib.get("text", "").casefold():
        label_box = box(node)
        if label_box:
            break
if not label_box:
    sys.exit(1)
lx, ly, rx, ry = label_box
cy = (ly + ry) // 2
best = None
for node in root.iter("node"):
    if node.attrib.get("checkable") != "true":
        continue
    b = box(node)
    if not b:
        continue
    x1, y1, x2, y2 = b
    ny = (y1 + y2) // 2
    nx = (x1 + x2) // 2
    if nx > rx and abs(ny - cy) < 160:
        dist = abs(ny - cy) * 4 + abs(nx - rx)
        if best is None or dist < best[0]:
            best = (dist, (nx, ny))
if best:
    print(best[1][0], best[1][1])
    sys.exit(0)
sys.exit(1)
PY
}

find_slider_center() {
    local label="$1"
    refresh_dump || return 1
    python3 - "$OUT_DIR/window-dump.xml" "$label" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, label = sys.argv[1], sys.argv[2]
root = ET.parse(path).getroot()
def box(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    return tuple(map(int, m.groups())) if m else None
label_box = None
for node in root.iter("node"):
    if label.casefold() in node.attrib.get("text", "").casefold():
        label_box = box(node)
        if label_box:
            break
if not label_box:
    sys.exit(1)
lx, ly, rx, ry = label_box
candidates = []
for node in root.iter("node"):
    if "SeekBar" not in node.attrib.get("class", ""):
        continue
    b = box(node)
    if not b:
        continue
    x1, y1, x2, y2 = b
    if y1 >= ly - 40:
        candidates.append(((y1 + y2) // 2, (x1 + x2) // 2))
if candidates:
    top, cx = min(candidates)
    print(cx, top)
    sys.exit(0)
# Fallback when the emulator reports the Compose slider as a generic View:
# the slider sits below the title and summary of the row.
print(max(lx, 0) + 400, min(ry + 130, 2350))
PY
}

hide_keyboard_if_shown() {
    if adb shell dumpsys input_method 2>/dev/null | tr -d '\r' | grep -q 'mInputShown=true'; then
        adb shell input keyevent 4 >/dev/null 2>&1 || true
        sleep 1
    fi
}

smoke_compose() {
    local scroll_y1=$((screen_h * 52 / 100))
    local scroll_y2=$((screen_h * 22 / 100))
    adb shell cmd locale set-app-locales "$PKG" --user 0 --locales ru-RU >/dev/null 2>&1 || true
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb logcat -c >/dev/null 2>&1 || true
    adb shell am start -W -n "$CURR_ACTIVITY" > "$OUT_DIR/smoke-start.txt" 2>&1
    sleep 5
    refresh_dump || { echo "[compose-poc] smoke fail=window_dump"; return 1; }
    check_dump "Поиск настроек" || { echo "[compose-poc] smoke fail=search_field"; return 1; }

    tap_text "Graphite" || { echo "[compose-poc] smoke fail=theme_tap"; return 1; }
    sleep 2
    refresh_dump || true
    check_dump "Graphite" || { echo "[compose-poc] smoke fail=theme_card_missing"; return 1; }
    if check_dump "Тема: Graphite"; then
        echo "[compose-poc] smoke snackbar=seen"
    else
        echo "[compose-poc] smoke snackbar=not_captured"
    fi
    adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -q 'ev=compose.poc.theme key=graphite' \
        || { echo "[compose-poc] smoke fail=theme_event"; return 1; }
    adb exec-out screencap -p > "$OUT_DIR/smoke-theme.png" 2>/dev/null || true
    echo "[compose-poc] smoke theme=ok"

    tap_text "Все темы" || { echo "[compose-poc] smoke fail=theme_sheet_open_tap"; return 1; }
    sleep 2
    refresh_dump || true
    check_dump "Выбор темы" || { echo "[compose-poc] smoke fail=theme_sheet_open"; return 1; }
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 1
    refresh_dump || true
    if check_dump "Выбор темы"; then
        echo "[compose-poc] smoke fail=theme_sheet_back"
        return 1
    fi
    adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -q 'ev=compose.poc.sheet open=false' \
        || { echo "[compose-poc] smoke fail=theme_sheet_event"; return 1; }
    echo "[compose-poc] smoke sheet=ok back=ok"

    local switch_coords=""
    for _ in 1 2 3 4 5 6; do
        switch_coords="$(find_switch_right_of "Свайп-набор слов" || true)"
        if [ -n "$switch_coords" ]; then
            break
        fi
        adb shell input swipe "$swipe_x" "$scroll_y1" "$swipe_x" "$scroll_y2" 240
        sleep 0.4
    done
    if [ -z "$switch_coords" ]; then
        echo "[compose-poc] smoke fail=switch_row"
        return 1
    fi
    adb shell input tap $switch_coords
    sleep 1
    adb shell input tap $switch_coords
    sleep 1
    local switch_events
    switch_events="$(adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -c 'ev=compose.poc.setting key=swipe_typing' || true)"
    if [ "$switch_events" -lt 2 ]; then
        echo "[compose-poc] smoke fail=switch_events count=$switch_events"
        return 1
    fi
    echo "[compose-poc] smoke switch=ok events=$switch_events"

    # Return to the top before opening the search field.
    adb shell am force-stop "$PKG" || true
    sleep 1
    adb shell am start -W -n "$CURR_ACTIVITY" > "$OUT_DIR/smoke-restart.txt" 2>&1
    sleep 5
    refresh_dump || true
    tap_text "Поиск настроек" || { echo "[compose-poc] smoke fail=search_tap"; return 1; }
    sleep 1
    adb shell input text swipe
    sleep 3
    refresh_dump || true
    check_dump "Свайп-набор" || { echo "[compose-poc] smoke fail=search_results"; return 1; }
    if check_dump "Профиль тюнинга"; then
        echo "[compose-poc] smoke fail=search_filter"
        return 1
    fi
    tap_text "Очистить поиск" || { echo "[compose-poc] smoke fail=search_clear_button"; return 1; }
    sleep 2
    refresh_dump || true
    check_dump "Поиск настроек" || { echo "[compose-poc] smoke fail=search_clear_placeholder"; return 1; }
    if check_dump "swipe"; then
        echo "[compose-poc] smoke fail=search_clear_text"
        return 1
    fi
    adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -q 'ev=compose.poc.search len=5' \
        || { echo "[compose-poc] smoke fail=search_event"; return 1; }
    adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -q 'ev=compose.poc.search len=0 matches=27' \
        || { echo "[compose-poc] smoke fail=search_clear_event"; return 1; }
    hide_keyboard_if_shown
    echo "[compose-poc] smoke search=ok clear=ok"

    local slider_found=0
    for _ in 1 2 3 4 5 6 7 8 9 10 11 12; do
        refresh_dump || true
        if check_dump "Размер клавиатуры"; then
            slider_found=1
            break
        fi
        adb shell input swipe "$swipe_x" "$scroll_y1" "$swipe_x" "$scroll_y2" 220
        sleep 0.4
    done
    if [ "$slider_found" -ne 1 ]; then
        echo "[compose-poc] smoke fail=slider_row"
        return 1
    fi
    local slider_coords slider_x slider_y
    slider_coords="$(find_slider_center "Размер клавиатуры" || true)"
    if [ -z "$slider_coords" ]; then
        echo "[compose-poc] smoke fail=slider_control"
        return 1
    fi
    slider_x="$(echo "$slider_coords" | awk '{print $1}')"
    slider_y="$(echo "$slider_coords" | awk '{print $2}')"
    adb shell input swipe $((slider_x - 180)) "$slider_y" $((slider_x + 180)) "$slider_y" 300
    sleep 1
    adb logcat -d -s betterkb.compose:I 2>/dev/null | tr -d '\r' | grep -q 'ev=compose.poc.slider key=keyboard_size' \
        || { echo "[compose-poc] smoke fail=slider_event"; return 1; }
    echo "[compose-poc] smoke slider=ok coords=($slider_x,$slider_y)"

    local reset_found=0
    for _ in 1 2 3 4 5 6 7 8 9 10; do
        refresh_dump || true
        if check_dump "Сбросить настройки тюнинга"; then
            reset_found=1
            break
        fi
        adb shell input swipe "$swipe_x" "$scroll_y1" "$swipe_x" "$scroll_y2" 220
        sleep 0.4
    done
    if [ "$reset_found" -ne 1 ]; then
        echo "[compose-poc] smoke fail=reset_row"
        return 1
    fi
    tap_text "Сбросить настройки тюнинга" || { echo "[compose-poc] smoke fail=reset_tap"; return 1; }
    sleep 1
    refresh_dump || true
    check_dump "Сбросить настройки тюнинга?" || { echo "[compose-poc] smoke fail=reset_dialog"; return 1; }
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 1
    refresh_dump || true
    if check_dump "Сбросить настройки тюнинга?"; then
        echo "[compose-poc] smoke fail=reset_dialog_back"
        return 1
    fi
    echo "[compose-poc] smoke dialog=ok back=ok"

    adb exec-out screencap -p > "$OUT_DIR/smoke-final.png" 2>/dev/null || true
    echo "[compose-poc] smoke status=ok theme=ok sheet=ok switch=ok search=ok clear=ok slider=ok dialog=ok"
    return 0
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

    # Original five-swipe scroll pass kept identical to earlier runs for before/after comparison.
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

    # Longer repeated fling pass: six reverse + six forward flings for a larger frame sample.
    adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
    for _ in 1 2 3 4 5 6; do
        adb shell input swipe "$swipe_x" "$swipe_y2" "$swipe_x" "$swipe_y1" 180
        sleep 0.2
        adb shell input swipe "$swipe_x" "$swipe_y1" "$swipe_x" "$swipe_y2" 180
        sleep 0.2
    done
    sleep 1
    adb shell dumpsys gfxinfo "$PKG" > "$OUT_DIR/gfxinfo-fling-$label.txt" 2>&1
    local fling_total fling_janky fling_p50 fling_p90 fling_p99 fling_missed fling_slow_ui fling_slow_draw
    fling_total="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" 'Total frames rendered:')"
    fling_janky="$(tr -d '\r' <"$OUT_DIR/gfxinfo-fling-$label.txt" | grep -m1 'Janky frames:' | sed -E 's/.*Janky frames: ([0-9]+).*/\1/' || true)"
    fling_p50="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" '50th percentile:')"
    fling_p90="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" '90th percentile:')"
    fling_p99="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" '99th percentile:')"
    fling_missed="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" 'Number Missed Vsync:')"
    fling_slow_ui="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" 'Number Slow UI thread:')"
    fling_slow_draw="$(parse_gfx_value "$OUT_DIR/gfxinfo-fling-$label.txt" 'Number Slow issue draw commands:')"
    echo "[compose-poc] fling label=$label frames=${fling_total:-na} janky=${fling_janky:-na} p50=${fling_p50:-na} p90=${fling_p90:-na} p99=${fling_p99:-na} missed_vsync=${fling_missed:-na} slow_ui=${fling_slow_ui:-na} slow_draw=${fling_slow_draw:-na}"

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
        for _ in 1 2 3 4 5 6 7 8; do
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
smoke_compose

python3 - "$OUT_DIR" "$PRIOR_ROOT" <<'PY'
import glob
import re
import sys
from pathlib import Path

out = Path(sys.argv[1])
prior_root = Path(sys.argv[2])
labels = [("baseline", "SettingsActivity (Java/XML)"), ("current", "ComposePocActivity (Compose/M3)")]


def launch_values(directory: Path, label: str):
    rows = []
    path = directory / f"launch-{label}.tsv"
    if not path.is_file():
        return rows
    for line in path.read_text().splitlines()[1:]:
        parts = line.split("\t")
        if len(parts) >= 5:
            rows.append(parts)
    return rows


def mean_launch(directory: Path, label: str) -> tuple:
    rows = launch_values(directory, label)
    cold = [float(r[1]) for r in rows]
    cold_ttff = [float(r[2]) for r in rows if float(r[2]) > 0]
    warm = [float(r[3]) for r in rows]
    warm_ttff = [float(r[4]) for r in rows if float(r[4]) > 0]
    avg = lambda values: sum(values) / len(values) if values else 0.0
    return avg(cold), avg(cold_ttff), avg(warm), avg(warm_ttff)


def gfx_stats(path: Path) -> dict | None:
    if not path.is_file():
        return None
    text = path.read_text(errors="replace")
    if "skipped:" in text:
        return None
    stats = {}

    def grab_int(prefix: str):
        for line in text.splitlines():
            if line.strip().startswith(prefix):
                digits = re.sub(r"[^0-9]", "", line.split(":", 1)[1].split("(")[0])
                return int(digits) if digits else None
        return None

    def grab_ms(prefix: str):
        for line in text.splitlines():
            if line.strip().startswith(prefix):
                match = re.search(r"([0-9]+(?:\.[0-9]+)?)ms", line)
                return float(match.group(1)) if match else None
        return None

    frames = grab_int("Total frames rendered:")
    janky = grab_int("Janky frames:")
    stats["frames"] = frames
    stats["janky"] = janky
    stats["janky_pct"] = (
        (janky * 100.0 / frames) if frames and janky is not None and frames > 0 else None
    )
    stats["p50"] = grab_ms("50th percentile:")
    stats["p90"] = grab_ms("90th percentile:")
    stats["p95"] = grab_ms("95th percentile:")
    stats["p99"] = grab_ms("99th percentile:")
    stats["missed_vsync"] = grab_int("Number Missed Vsync:")
    stats["slow_ui"] = grab_int("Number Slow UI thread:")
    stats["slow_bitmap"] = grab_int("Number Slow bitmap uploads:")
    stats["slow_draw"] = grab_int("Number Slow issue draw commands:")
    stats["deadline_missed"] = grab_int("Number Frame deadline missed:")
    stats["high_latency"] = grab_int("Number High input latency:")
    return stats


def fmt(value, suffix="") -> str:
    if value is None:
        return "na"
    if isinstance(value, float):
        return f"{value:.1f}{suffix}"
    return f"{value}{suffix}"


def pct(stats: dict | None) -> str:
    if not stats or stats.get("janky_pct") is None:
        return "na"
    return f"{stats['janky_pct']:.1f}%"


def mem_pss(directory: Path, label: str) -> str:
    path = directory / f"meminfo-{label}.txt"
    if not path.is_file():
        return "na"
    text = path.read_text(errors="replace")
    m = re.search(r"TOTAL PSS:\s+([0-9]+)", text)
    if not m:
        m = re.search(r"^\s*TOTAL\s+([0-9]+)\s+[0-9]+", text, re.M)
    return m.group(1) if m else "na"


def jank_table(stats_by_label: list[tuple[str, dict | None]]) -> list[str]:
    result = [
        "| Screen | Frames | Janky frames | Janky % | p50 ms | p90 ms | p95 ms | p99 ms | Missed Vsync | Slow UI thread | Slow draw |",
        "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|",
    ]
    for name, stats in stats_by_label:
        s = stats or {}
        result.append(
            f"| {name} | {fmt(s.get('frames'))} | {fmt(s.get('janky'))} | {pct(stats) if stats else 'na'} | "
            f"{fmt(s.get('p50'))} | {fmt(s.get('p90'))} | {fmt(s.get('p95'))} | {fmt(s.get('p99'))} | "
            f"{fmt(s.get('missed_vsync'))} | {fmt(s.get('slow_ui'))} | {fmt(s.get('slow_draw'))} |"
        )
    return result


lines = [
    "# Compose PoC emulator runtime measurements",
    "",
    "## Launch and memory",
    "",
    "| Screen | Cold launch ms | Cold TTFF ms | Warm launch ms | Warm TTFF ms | Total PSS kB |",
    "|---|---:|---:|---:|---:|---:|",
]
for label, name in labels:
    cold, cold_ttff, warm, warm_ttff = mean_launch(out, label)
    lines.append(
        f"| {name} | {cold:.1f} | {cold_ttff:.1f} | {warm:.1f} | {warm_ttff:.1f} | {mem_pss(out, label)} |"
    )

lines += ["", "## Scroll jank (`dumpsys gfxinfo`, five swipes; same script as earlier runs)", ""]
lines += jank_table(
    [
        (name, gfx_stats(out / f"gfxinfo-{label}.txt"))
        for label, name in labels
    ]
)
lines += ["", "## Repeated fling pass (six reverse + six forward flings, 180 ms each)", ""]
lines += jank_table(
    [
        (name, gfx_stats(out / f"gfxinfo-fling-{label}.txt"))
        for label, name in labels
    ]
)
lines += ["", "## Toggle interaction jank (eight taps on the Swipe typing row)", ""]
lines += jank_table(
    [
        (name, gfx_stats(out / f"gfxinfo-toggle-{label}.txt"))
        for label, name in labels
    ]
)

prior_dirs = sorted(
    p for p in prior_root.glob("prior-runtime-*") if p.is_dir()
)
if prior_dirs:
    lines += [
        "",
        "## Before/after vs prior PoC runs (ComposePocActivity, identical five-swipe/toggle script)",
        "",
        "| Prior run | Metric | Before | After | Delta |",
        "|---|---|---:|---:|---:|",
    ]
    after_scroll = gfx_stats(out / "gfxinfo-current.txt") or {}
    after_fling = gfx_stats(out / "gfxinfo-fling-current.txt") or {}
    after_toggle = gfx_stats(out / "gfxinfo-toggle-current.txt") or {}
    after_cold, _, after_warm, _ = mean_launch(out, "current")
    skipped_priors = []
    for prior_dir in prior_dirs:
        run_id = prior_dir.name.removeprefix("prior-runtime-")
        before_scroll = gfx_stats(prior_dir / "gfxinfo-current.txt") or {}
        before_toggle = gfx_stats(prior_dir / "gfxinfo-toggle-current.txt") or {}
        if not before_scroll.get("frames"):
            skipped_priors.append(run_id)
            continue
        before_cold, _, before_warm, _ = mean_launch(prior_dir, "current")

        def delta(before, after, suffix=""):
            if before is None or after is None:
                return "na"
            d = after - before
            return f"{d:+.1f}{suffix}" if isinstance(before, float) or isinstance(after, float) else f"{d:+d}{suffix}"

        def pct_delta(before_stats, after_stats):
            b = before_stats.get("janky_pct")
            a = after_stats.get("janky_pct")
            if b is None or a is None:
                return "na"
            return f"{a - b:+.1f}pp"

        rows = [
            ("Cold launch ms", before_cold, after_cold, f"{after_cold - before_cold:+.1f}"),
            ("Warm launch ms", before_warm, after_warm, f"{after_warm - before_warm:+.1f}"),
        ]
        for metric in ("frames", "janky", "p50", "p90", "p95", "p99", "missed_vsync", "slow_ui", "slow_draw"):
            b = before_scroll.get(metric)
            a = after_scroll.get(metric)
            if metric == "janky":
                rows.append((
                    "Scroll janky %",
                    pct(before_scroll),
                    pct(after_scroll),
                    pct_delta(before_scroll, after_scroll),
                ))
            else:
                rows.append((f"Scroll {metric}", b, a, delta(b, a)))
        for metric in ("frames", "janky", "p50", "p90", "p99"):
            b = before_toggle.get(metric)
            a = after_toggle.get(metric)
            if metric == "janky":
                rows.append((
                    "Toggle janky %",
                    pct(before_toggle),
                    pct(after_toggle),
                    pct_delta(before_toggle, after_toggle),
                ))
            else:
                rows.append((f"Toggle {metric}", b, a, delta(b, a)))
        rows.append(("Fling frames (new pass)", None, after_fling.get("frames"), "n/a"))
        for metric, before, after, d in rows:
            lines.append(
                f"| {run_id} | {metric} | {fmt(before)} | {fmt(after)} | {d} |"
            )
    if skipped_priors:
        lines += [
            "",
            f"Skipped prior runs without valid frame samples: {', '.join(skipped_priors)} (artifact had 0 frames / zero warm samples).",
        ]
else:
    lines += ["", "No prior runtime artifacts were available for before/after comparison."]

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
    "- `dumpsys gfxinfo` runs on the emulator with SwiftShader software GPU; compare baseline vs current deltas and before/after deltas rather than absolute device FPS.",
    "- The five-swipe scroll and toggle file names match earlier runs so prior artifacts compare directly; the repeated fling pass lengthens the sample (12 flings) and adds missed-vsync/slow-UI/draw counters.",
    "- Toggle taps use `uiautomator dump` to locate the localized `Swipe typing` row on both screens; if the node is missing the script records `skipped: row_not_found`.",
    "- A Russian-locale smoke pass runs after measurements on the current APK: theme card + snackbar/event, All themes sheet + back, custom switch toggle, search filter + clear, keyboard-size slider drag, reset dialog + back. It logs `[compose-poc] smoke ...` and writes `smoke-theme.png`/`smoke-final.png`; failures abort the runtime job.",
    "- Theme-switch interaction frames are not automated in this hook; measure them on a device or extend the instrumentation benchmark.",
    "- Screenshots `screenshot-baseline*.png` and `screenshot-current*.png` are captured before/after scrolling; `*-ru*.png` use the app locale `ru-RU` for readability review.",
]
summary = "\n".join(lines) + "\n"
(out / "runtime-summary.md").write_text(summary)
print(summary)
PY
