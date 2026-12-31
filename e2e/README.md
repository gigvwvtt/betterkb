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

`DebugActivity` has a debug-only deep link, `betterkb-debug://open`, so flows
open it with `openLink`. Stable IDs added in the debug source set are
`debug_edit_text` (test field) and `debug_keyboard_view` (the keyboard `Canvas` view).
All existing debug controls keep their IDs and content descriptions; the state
summary is `debug_state_summary`.

## Run

```bash
# all pilot flows
maestro test --config e2e/maestro/config.yaml e2e/maestro

# one flow or one tag
maestro test --config e2e/maestro/config.yaml e2e/maestro/smoke.yaml
maestro test --config e2e/maestro/config.yaml --include-tags smoke e2e/maestro

# safe wrapper: backs up betterkb_ui.xml + engine state.txt, runs, restores
python3 tools/maestro_e2e.py --serial <id> --apk build/betterkb-mobile-debug.apk --all
python3 tools/maestro_e2e.py --serial <id> --flow clipboard
python3 tools/maestro_e2e.py --serial <id> --tag smoke,pilot
python3 tools/maestro_e2e.py --self-test   # offline fake adb, no device
```

`tools/maestro_e2e.py` accepts `--serial` / `ANDROID_SERIAL`, optional `--apk`,
repeatable `--flow`, `--tag`, `--all`, `--backup-dir`, `--timeout`, and
`--maestro`. It reuses the backup/restore helpers from `tools/phone_e2e.py`:
state files are captured through `run-as`, Maestro runs with `ANDROID_SERIAL`,
and the backup is restored in a `finally` path even on failure or timeout.
The wrapper's Maestro output, JUnit report, screenshots and manifest live
under `<backup-dir>/<timestamp>/maestro/`, next to the state backup.

CI: manual dispatch of `.github/workflows/android-e2e.yml` builds the debug
APK, installs Maestro CLI, and runs the flows on the API 35 emulator. Choose a
`flow` input or an optional comma-separated `tag` filter.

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
- Flows write through `betterkb_ui.xml` and `files/engine-data/state.txt`;
  prefer `tools/maestro_e2e.py` on a personal phone so those files are backed
  up and restored. A fresh install has no captured state, so restore is a
  no-op there.
