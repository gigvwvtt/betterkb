# Snippets and pins prototype

Status: draft prototype on an unmerged branch. This document records the
bounded prototype, its concrete use cases, benefits, limits, and the design
questions that still need product feedback.

## What the prototype does

The prototype adds an opt-in `snippets` quick action that opens an in-place
panel over the keyboard with reusable pinned text. It reuses existing pinned
clipboard entries instead of adding a second store or touching the Blood
engine.

Flow:

1. Copy text into the clipboard and open **Clipboard**, then pin the entry with
   the pin control. Pinned entries already survive **Clear**, the 24-hour
   expiry, and eviction from the 10-entry history.
2. Hold the magic key, slide to **Snippets**, and release.
3. The **Snippets** panel opens above the keys and lists pinned entries only.
   Tap a card to insert the full text at the cursor and return to letters.
   Drag vertically to scroll overflow. Tap **Close** to return to letters
   without inserting.
4. The empty state explains how to pin a clipboard entry.

The quick action is hidden by default so the existing five-button quick row is
unchanged. Enable it from **Settings → Quick actions → Hidden → Restore** next
to Snippets. It is listed in the placement preview and action preview sheet
like the other actions.

Prototype files:

- `mobile/android/app/src/main/java/ru/betterkb/mobile/panels/SnippetsModel.java`
- `mobile/android/app/src/main/java/ru/betterkb/mobile/panels/SnippetsPanel.java`
- `mobile/android/app/src/main/java/ru/betterkb/mobile/panels/PanelMode.java`
- `mobile/android/app/src/main/java/ru/betterkb/mobile/settings/QuickActionsPrefs.java`
- `mobile/android/app/src/test/java/ru/betterkb/mobile/panels/SnippetsModelTest.java`

No new data, third-party assets, engine state fields, or network paths are
added. Text stays in the existing app-private engine state.

## Concrete use cases

| Example snippet | Why pin it | Benefit over retyping or history |
|---|---|---|
| `name@example.com` | Repeated email field across apps | Insert with hold-magic → Snippets → tap; no manual clipboard search |
| `Москва, ул. Пример, 1, кв. 2` | Delivery address with punctuation and digits | Exact text avoids retyping and autocorrect changes |
| `С уважением, Алексей` / `Best regards, Alex` | Email and chat signature | One tap inserts a multi-word phrase without typing |
| `Здравствуйте! Чем могу помочь?` | Canned greeting or support reply | Reusable phrase stays available after clipboard clear or 24 h |
| Phone number, promo code, IBAN, URL | Long exact strings | No manual transcription errors and no expiry while pinned |
| Multi-line template | Meeting notes header or code block | Newlines are preserved on insert; card title shows a flattened preview |

Benefits:

- Shortens repeated insertions from several gestures to one magic-hold slide
  and one tap.
- Keeps frequently used text out of the expiring clipboard history flow.
- Local only: text is inserted through the existing engine text path, with no
  suggestion learning, network, or external service.
- Reuses proven clipboard pin/expiry/clear rules (`ClipboardHistory`) so no
  duplicate retention policy exists in the prototype.

## Prototype limits and non-goals

- Snippets are pinned clipboard entries, not a separate entity. Deleting or
  unpinning the clipboard entry removes or demotes its snippet; the clipboard
  history still caps at 10 entries and 2000 characters per entry.
- There is no snippet title, editor, create-from-scratch flow, reordering,
  export, or import yet. Creation currently requires copying text and pinning
  it in the Clipboard panel.
- The panel title truncates cards visually at 80 characters; insertion uses the
  full stored text.
- While incognito is on, new clipboard history writes are still suppressed by
  existing engine behavior. Existing pinned entries remain visible and
  insertable unless product feedback asks to hide them in incognito.
- The quick action starts hidden by default. Default order stays
  `clipboard,editor,launcher,themes,settings`.

## Follow-up design if accepted

If product feedback accepts the flow, the next bounded step is a dedicated
local snippet store with explicit management:

1. Storage: either an app-private `betterkb_ui` preference list (simple, no JNI
   change) or a typed `Snippet` list in keyboard state (portable across engine
   state, requires Blood state/persist/JNI changes). Keep local-only storage,
   bounded count (for example 20), and 2000 characters per entry.
2. Model: `{id, label, text, pinned, order, updated_ms}` with add/edit/delete,
   reorder, and pin toggle; keep duplicate handling and unchanged-text rules
   pure and JUnit tested.
3. UI: manage snippets from Settings (Quick actions or its own section) with
   add/edit/delete and optional reorder; keep the keyboard panel in-place.
   Product question: should the quick action stay opt-in until users enable it?
4. Migration: optionally seed the new store from currently pinned clipboard
   entries once, without copying clipboard text into logs.
5. Observability: keep debug-only counters/events with bounded fields and no
   snippet text. Current prototype logs `ev=panel.change ... to=snippets`
   through existing panel telemetry and `ev=snippets.insert len=<n>` plus the
   `snippets.insert` counter. Future events should use
   `ev=snippets.add|edit|delete result=... count=... len=...`.

## Design questions for the owner

1. Should snippets stay opt-in hidden, or join the default quick row?
2. Should pinned clipboard entries stay the source of truth, or should snippets
   become a separate store that survives clipboard deletion and unpin?
3. Should snippets be hidden while incognito is on?
4. Is the keyboard panel the right management surface, or should creating and
   editing snippets live only in Settings?
5. What limits and ordering should apply (count, length, pinned-first)?

## Verification and manual QA

CI checks available without a device: Android JUnit (`SnippetsModelTest`,
`QuickActionsPrefsTest`, `QuickActionsModelTest`, `ThemePickerModelTest`,
`ThemeCycleTest`, `StringsParityTest`), APK debug/release build, public asset
checks, Blood tests untouched. Instrumentation tests compile in CI but need a
device or emulator to run.

Manual QA checklist after a debug install:

1. Cold install: quick actions row still shows Clipboard, Editor, Launcher,
   Themes, Settings; Snippets appears under Hidden in Quick actions settings.
2. Hold magic and slide to Themes: verify the in-place two-column picker opens
   with all themes plus System last, current theme checked, mini previews, and
   no Appearance screen. Drag vertically to scroll, tap Close to return to
   letters without changing the theme, then reopen and tap another theme
   (including System in day and night mode); verify it applies, closes to
   letters, keeps the keyboard visible, and shows theme-name feedback.
3. Restore Snippets; hold magic and slide to Snippets; verify the in-place
   panel opens with the empty-state line.
4. Open Clipboard, pin two entries with newlines/long text, then open Snippets;
   verify only pinned entries appear, cards show flattened bounded titles, and
   tap inserts the full text at the cursor and returns to letters.
5. Drag vertically on a long pinned list; verify scrolling does not insert.
6. Tap Close; verify letters mode returns. Verify Clear in Clipboard keeps
   pinned entries and Snippets still shows them.
7. Check EN and RU copy and the preview sheet for Snippets and Themes.

## Privacy and clean-room notes

- No third-party code, data, weights, or assets are copied in.
- Examples above are generic authored placeholders.
- Snippet text is never logged; only its length is recorded in debug builds.
- Release builds keep logging silent through the existing `DebugLog` gate.
