# Enter key actions

The Android Enter key does not always insert `\n`. The IME mirrors the current
`EditorInfo` and chooses one of three paths per field:

| Path | Engine call | InputConnection work |
|---|---|---|
| `NEWLINE` | `bkb_enter_newline` (`Engine.enterNewline`) | sync text only; `\n` is part of the engine text |
| `EDITOR_ACTION` | `bkb_enter_action` (`Engine.enterAction`) | sync text, then `performEditorAction(actionId)` |
| `KEY_EVENT` | `bkb_enter_action` (`Engine.enterAction`) | sync text, then `sendKeyEvent(KEYCODE_ENTER down, up)` |

All three paths commit the current word through the existing autocorrect,
learning, candidate-clear and tracking-clear logic. `EDITOR_ACTION` and
`KEY_EVENT` never insert `\n`. The legacy `tap("⏎")` and `bkb_tap(h, "⏎")`
paths keep the newline behavior; `Engine.tap` tests and CLI simulation stay
compatible.

## Decision table

`EnterKeyAction.decide(inputType, imeOptions, actionId, hasActionLabel)` is
pure Java and checks rules in this order:

1. `imeOptions & IME_FLAG_NO_ENTER_ACTION != 0` -> `NEWLINE` (`no_enter_action`).
   This wins over any action, custom label or multiline flag.
2. `TYPE_CLASS_TEXT` with `TYPE_TEXT_FLAG_MULTI_LINE` -> `NEWLINE`
   (`multiline_text`).
3. `TYPE_CLASS_TEXT` with `TYPE_TEXT_FLAG_IME_MULTI_LINE` -> `NEWLINE`
   (`multiline_ime`).
4. `hasActionLabel && actionId != 0` -> `EDITOR_ACTION` with `actionId`
   (`custom_action`). The custom id wins over the low bits of `imeOptions`.
5. Low action bits `GO`, `SEARCH`, `SEND`, `NEXT`, `DONE`, `PREVIOUS`
   (`2..7`) -> `EDITOR_ACTION` with that action (`action_go`, `action_search`,
   `action_send`, `action_next`, `action_done`, `action_previous`).
6. Any other action bits above `NONE` (`8..255`) -> `EDITOR_ACTION` with those
   bits (`action_other`).
7. `TYPE_CLASS_TEXT` with `UNSPECIFIED` -> `KEY_EVENT`
   (`single_line_unspecified`); with `NONE` -> `KEY_EVENT`
   (`single_line_none`).
8. Non-text classes (`NUMBER`, `PHONE`, `DATETIME`) and `TYPE_NULL` with
   `UNSPECIFIED`/`NONE` -> `KEY_EVENT` (`non_text_no_action`,
   `type_null_no_action`). Multiline flags are ignored outside text fields.
9. No `EditorInfo` snapshot at all -> `NEWLINE` (`no_editor_info`).

The key event path is the fallback for single-line fields that expose no
editor action, such as WebView search boxes and launcher search fields.

## EditorInfo snapshot

`BetterKbService` stores an immutable `EditorInfoSnapshot` (inputType,
imeOptions, actionId, action label text/presence, package name) in
`onStartInput` and `onStartInputView`, replaces it on every field start
(including restarts), and clears it in `onFinishInput`. This prevents a
previous field's action from leaking into a new field. The snapshot is passed
to `KeyboardView`, which answers `KeyboardTouchRouter`'s enter decision and
forwards the action back to `BetterKbService`.

## InputConnection ordering and fallback

`KeyboardTouchRouter` handles the Enter key before generic tap dispatch:

1. Ask `host.enterDecision()` for the decision.
2. Call `Engine.enterNewline()` or `Engine.enterAction()`.
3. Call `host.afterChange()`, which pushes corrected text through
   `ImeTextMirror` (`commitText` or `beginBatchEdit` + `deleteSurroundingText`
   + `commitText`).
4. Call `host.dispatchEnter(decision)` -> `BetterKbService` -> `EnterKeyDispatcher`.

`EnterKeyDispatcher` calls `performEditorAction(actionId)` for editor actions.
If it returns `false` or throws, it falls back to `sendKeyEvent` with
`KEYCODE_ENTER` down then up. Key-event decisions send that same down/up
sequence directly. `newline` decisions do not touch the connection beyond the
text sync already performed in step 3.

## Diagnostics

Debug builds (`DebugLog.isEnabled()`) log:

- `ime.editor_info phase=... input_type=... ime_options=... action_id=... has_action_label=... multiline=... no_enter_action=... package=... restarting=...`
- `enter.action=newline|editor_action|key_event reason=... outcome=... input_type=... ime_options=... action_id=... field_action_id=... multiline=... no_enter_action=... has_action_label=... fallback=... key_down=... key_up=... package=...` (plus `exception=...` when a framework call threw).

Debug counters: `enter.action.<kind>`, `enter.fallback`, `enter.exception`,
`tap.enter.<kind>`, and histogram `tap.enter_ms`. Release builds stay silent.

## Tests and manual checks

- JVM matrix: `mobile/android/app/src/test/java/ru/betterkb/mobile/input/EnterKeyActionTest.java`
  covers every action/multiline/no-enter/custom/non-text/TYPE_NULL combination.
- JVM dispatcher and mirror: `EnterKeyDispatcherTest.java`,
  `ImeTextMirrorTest.java`.
- Instrumentation compilation: `EnterKeyDispatchTest.java` verifies real
  `KeyEvent` action/keycode order and custom action ids.
- Blood tests: `pkg/kb/keyboard/tests/editing_tests.blood` and
  `app/betterkb-mobile/tests/engine_tests.blood` cover newline vs action commit,
  learning, candidate clearing, caps reset and FFI/legacy tap parity.

Manual device checks (arm64 device):

1. Launcher search (no `imeOptions` action): Enter sends `KEYCODE_ENTER down/up`
   without inserting a newline; check `enter.action=key_event reason=single_line_unspecified`.
2. Browser URL bar (`actionGo`): Enter navigates and does not insert `\n`;
   check `enter.action=editor_action reason=action_go outcome=editor_action`.
3. Send field (`actionSend`): autocorrected word is committed, then message is
   sent; no trailing newline.
4. `actionSend | flagNoEnterAction`: Enter inserts newline only, no send;
   check `enter.action=newline reason=no_enter_action`.
5. Multiline chat/notes field: Enter inserts newline and commits autocorrect;
   check `enter.action=newline reason=multiline_text`.
6. Field with `actionLabel` custom id: `performEditorAction(actionId)` receives
   the custom id; if rejected, key event fallback is logged.
