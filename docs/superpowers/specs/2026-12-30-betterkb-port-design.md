# betterkb design — Blood port of Fleksy 11.2.1-3672-RU (Wave RU)

> Historical design note (initial core port). The later asset/ML/language port
> supersedes the "Non-goals" below: fonts, 166 themes, FLsa `.jet` archives,
> English `nwpv3.idx` next-word model, emoji ML weights/inference and the
> 49-language registry/dictionaries are now ported — see `docs/feature-matrix.md`
> and `docs/reverse-engineering.md`.

## Intent

Build an open-source Blood implementation of the keyboard engine behind the
provided `Fleksy-11.2.1-3672-RU.apk`: all user-visible functions and algorithms
for Russian and English that are reachable from the APK's Java code and readable
data, with tests and git history. The APK is a Wave RU offline build that layers
Russian layout, swipe, next-word, clipboard/editor, theme and privacy logic over
Fleksy's native C++ engine (`libFleksy.so`) and encrypted `.jet` language packs.

## Goals

- Russian + English layouts, tap typing, auto-cap/shift/caps, punctuation.
- Russian swipe typing faithful to `RussianSwipeCompact`; generalized swipe for
  English; trace classification and side-flick/vertical gestures.
- Russian next-word model `ru_next_words.bin` (RNW2), learned pairs with decay,
  `ё` spelling, context rules; English next-word fallback.
- Autocorrect, word suggestions, emoji suggestions/search, blocking/junk words,
  user dictionary learning.
- Editor with undo/redo coalescing, clipboard history, revert, selection and
  clipboard suggestions.
- Themes/chameleon colors, extension registry/slots/migration, launcher model,
  offline privacy policy.
- CLI + interactive REPL simulator and a real built binary.

## Non-goals (explicit)

- Android IME service/activities, Compose/View rendering, Material You, billing,
  Firebase/analytics/ads, cloud store, fonts and proprietary theme/emoji assets.
- Instruction-level port of closed native `libFleksy.so` and decryption of `.jet`.
- Other 46 Fleksy language packs (listed in `data/lang_packs.txt`).

## Approaches considered

1. **Android app wrapper in Java/Kotlin calling the APK** — rejected: not a
   rewrite in Blood and not open source.
2. **Transpiled native engine via FFI** — rejected: `libFleksy.so` is ARM64
   Android, closed, and would not satisfy "переписать на Blood".
3. **Blood workspace with faithful ports of the decompiled Java algorithms + data**
   (chosen) — portable, testable, open; missing native/ML behavior is replaced by
   documented Blood implementations and gaps are listed.

## Architecture

Workspace `workspace.blood`:
- `pkg/kb` — library modules (text, lang, layout, dictionary, swipe_geom, swipe,
  swipe_rank, nextword, blocked, emoji, themes, extensions, settings, editor,
  launcher, privacy, keyboard).
- `app/betterkb` — CLI/REPL (`main.blood`).
- `data/` — open-licensed/gazetteer data and extracted tables.

Data flow: layout + trace -> `swipe.candidates` (endpoint buckets + shape
distances) -> `swipe_rank.rank` -> `Keyboard.swipe_points` inserts word and keeps
a `SwipeSession` for cycling/revert. Tap letters -> `Editor.insert` ->
`refresh_candidates` (prefix/fuzzy/emoji) or `predict_next_word` (RNW2/learned).
Space/enter/punctuation -> `commit_current_word` autocorrect -> learning ->
next-word predictions.

## Decisions taken

- Frequency dictionaries keep 1-letter words for typing/autocorrect although the
  Java swipe loader requires >= 2 UTF-16 units; swipe shape rejects 1-point words.
- Swipe matcher generalized from fixed 33 Cyrillic letters to arbitrary layout
  alphabet (used for EN 26).
- `withRareWords` semantics recovered from `dexdump -d` bytecode, with duplicate
  guard in the rare loop.
- Shifted/aligned recovery is a careful reconstruction (JADX folded branches in
  `findAlignedShiftedWord`); main matching path is tested on real gestures.
- Own themes file (12 open themes) replaces proprietary theme assets.

## Verification

`blood test` (54 tests), `blood check`, `blood lint` (no warnings), and
`blood build` producing `build/betterkb.exe`; CLI smoke checks for `swipe`, `next`,
`autocorrect`, `emoji`, `theme`, `layout`, `dict`, `repl`.
