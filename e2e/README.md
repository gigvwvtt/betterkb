# Maestro e2e pilot

Maestro flows exercise the debug-only `DebugActivity` through Android
accessibility and debug-screen controls. The pilot replaces the growing
`tools/android_e2e.py` direction for UI scenarios; the old harness and
`tools/phone_e2e.py` stay as fallback until the pilot is proven on a device.

## Setup

1. Build and install the **debug** APK (`DebugActivity` is debug-only):
   `bash mobile/build.sh --debug` or install the CI artifact
   `build/betterkb-mobile-debug.apk`.
2. Install Java 17 and the Maestro CLI:
   `curl -fsSL https://get.maestro.mobile.dev | bash` (adds
   `~/.maestro/bin` to `PATH`).
3. Connect a device/emulator or set `ANDROID_SERIAL`.

`tools/maestro_e2e.py` starts `DebugActivity` with
`adb shell am start -n ru.betterkb.mobile/.DebugActivity` before launching
Maestro; the flows do not rely on the debug-only `betterkb-debug://open` deep
link. Direct `maestro test` runs need the same `am start` first. The flows use
the debug IDs `debug_edit_text` (test field), `debug_keyboard_view` (the
keyboard `Canvas` view), `debug_controls_scroll` (the scrollable debug panel)
and `debug_state_summary`, plus the control IDs and content descriptions from
the debug control panel.

## Run

```bash
# safe wrapper: starts DebugActivity, backs up state, runs, restores
python3 tools/maestro_e2e.py --serial <id> --apk build/betterkb-mobile-debug.apk --all
python3 tools/maestro_e2e.py --serial <id> --flow clipboard
python3 tools/maestro_e2e.py --serial <id> --tag smoke,pilot
python3 tools/maestro_e2e.py --self-test   # offline fake adb, no device

# direct Maestro (open DebugActivity first, then run flows)
adb -s <id> shell am start -n ru.betterkb.mobile/.DebugActivity
maestro test --config e2e/maestro/config.yaml --udid <id> e2e/maestro
maestro test --config e2e/maestro/config.yaml --udid <id> --include-tags smoke e2e/maestro
```

`tools/maestro_e2e.py` accepts `--serial` / `ANDROID_SERIAL`, optional `--apk`,
repeatable `--flow`, `--tag`, `--all`, `--backup-dir`, `--timeout`, and
`--maestro`. It reuses the backup/restore helpers from `tools/phone_e2e.py`:
state files are captured through `run-as`, Maestro runs with `ANDROID_SERIAL`,
and the backup is restored in a `finally` path even on failure or timeout.
The wrapper's Maestro output, JUnit report, screenshots and manifest live
under `<backup-dir>/<timestamp>/maestro/`, next to the state backup.

CI: `.github/workflows/android-e2e.yml` runs automatically on pushes and pull
requests to `dev` (path-filtered to e2e, tools, Android and Engine changes) and
on manual dispatch. It uses the free GitHub-hosted `ubuntu-24.04` runner,
builds the debug APK, installs Maestro CLI, and runs the flows on the API 35
`google_apis` x86_64 emulator, whose `libndk_translation` runs the arm64-v8a
Blood library. After Maestro passes, the same emulator job runs
`connectedDebugAndroidTest` for the Kotlin instrumentation suite (two-finger,
magic hold-slide, dead-zone and side-swipe tests). Manual dispatch accepts a
`flow` input and an optional comma-separated `tag` filter. The wrapper streams Maestro output and starts the
debug panel itself, so `openLink` support is not required.

## Pilot flows

| Flow | Tags | Covers |
|---|---|---|
| `smoke.yaml` | `smoke`, `pilot` | Open debug screen, wait for engine summary, assert debug field/keyboard/controls. |
| `typing_candidates.yaml` | `typing`, `candidates`, `pilot` | Tap `прив` on the RU canvas keyboard, tap the center candidate, flick the candidate strip, verify `debug_edit_text`, clear and reset defaults. |
| `emoji_panels.yaml` | `emoji`, `panels`, `pilot` | Insert from category grid, split search and row search under `flag_emoji_search_split` / `flag_emoji_search_row`, verify panel state, screenshots, restore flags. |
| `clipboard.yaml` | `clipboard`, `panels`, `pilot` | Seed clips, pin and insert a clip with `flag_clipboard_pro`, swipe-delete a card, assert clip counts, clear clips and restore. |
| `quick_actions_settings.yaml` | `quick-actions`, `settings`, `pilot` | Toggle one-handed and incognito flags, language, size, side, slide modifiers and incognito setting; assert summary changes; open/close quick actions overlay; reset defaults. |
| `candidates_popover.yaml` | `candidates`, `popover`, `pilot` | Type via `inputText`, enable `flag_candidate_popover`, open the debug popover control, choose a candidate, assert field text, restore. |

Each flow starts from `Reset defaults` and ends with a reset (plus field/clip
cleanup) so the flows do not depend on each other. The wrapper additionally
restores the pre-run state files on a real device.

## Maestro limitations

- Maestro is black-box accessibility: `KeyboardView` is a single `Canvas` view
  (`contentDescription: "betterkb keyboard"`, debug id `debug_keyboard_view`). Keys,
  candidates, emoji grid cells, clipboard cards and quick action items have no
  individual accessibility nodes. Flow coordinates are percentages relative to
  `debug_keyboard_view` and are tuned for the Pixel 6 profile (~411dp width, 1080 x
  2400). Dynamic elements and settings use debug-screen IDs/text first.
- No multi-touch injection: two-finger tap/flick, two-finger dock and Caps
  hold are JUnit/instrumentation territory. Do not fake them in Maestro.
- There is no built-in hold-before-drag command. `longPressOn` is a fixed 3s
  press; a slow `swipe` (`duration`) is a flick/drag, not hold-then-slide.
  Magic hold-slide is therefore not automated: `quick_actions_settings.yaml`
  opens the overlay with the debug `Quick actions` action (and closes it with
  the same action). Candidate long-press uses the debug `Popover` control; a
  canvas long-press of the candidate strip is left for manual/device checks.
- Android `InputText` bypasses the custom keyboard; flows that test the canvas
  use relative taps or swipes, while `candidates_popover.yaml` uses `inputText`
  to test the EditText-to-engine `TextWatcher` path.
- Known Redmi/ADB issue: `Failed to activate device` can prevent Maestro from
  starting; use a stable USB/Wi-Fi ADB connection or an emulator and check
  `adb devices` first. Maestro's device setup also installs its UiAutomator
  driver APKs on the target.
- Tinydroid (Android compatibility layer) cannot run these flows: its
  accessibility tree returns an empty window root once Maestro's driver
  starts. Use an Android emulator, Waydroid with ARM translation, or a real
  device.
- Waydroid can fail Maestro's `run-as` state backup with `setegid` denied;
  the wrapper reports the warning and continues without a state backup.
- Flows write through `betterkb_ui.xml` and `files/engine-data/state.txt`;
  prefer `tools/maestro_e2e.py` on a personal phone so those files are backed
  up and restored. A fresh install has no captured state, so restore is a
  no-op there.
