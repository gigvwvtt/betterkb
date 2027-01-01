# betterkb design note

This note records the open architecture of betterkb: a Blood keyboard engine
with a desktop CLI/REPL, a C ABI for embedding and an Android IME front end.
All public code and data are developed in the open under the license policy in
`docs/clean-room.md`.

## Intent

Provide a keyboard engine whose layouts, dictionaries, context models,
morphology data, themes, fonts and icons can be built and verified from pinned
public sources under permissive or attribution licenses. The same Blood core
drives the CLI and the Android app through the C ABI.

## Scope

- RU and EN layouts, tap typing, auto-cap, punctuation and gestures.
- RU and EN autocorrect, current-word suggestions, swipe typing, next-word
  prediction and public Q6 context models.
- RU and EN morphology guards from the open morphology pack.
- Editor with undo/redo, clipboard history, revert, user dictionary, blocked
  and junk words.
- Public emoji catalog, keyword search and authored Russian emoji rules.
- Settings, open themes and chameleon colors, extensions, launcher, offline
  privacy policy and Android IME UI.
- CLI and REPL inspection commands, evaluation fixtures and benchmarks.

## Architecture

Workspace `workspace.blood` contains:

- `pkg/kb`: library modules for text, language data, layouts, dictionary,
  swipe geometry and ranking, next-word prediction, context LM, morphology,
  emoji, themes, extensions, settings, editor, launcher, privacy, logging,
  evaluation, public pack generation and corpus preparation.
- `app/betterkb`: CLI and REPL commands, simulation, evaluation and public
  pack verification.
- `app/betterkb-mobile`: engine wrapper and exported `bkb_*` C ABI functions.
- `mobile/`: Android Gradle app, Java IME and UI layer, JNI bridge and build
  scripts.
- `data/public/`, `data/public/q6/`, `data/open_morphology/`, open themes,
  fonts and licenses: strict-permissive public data and attribution.
- `docs/`, `tools/`, `e2e/`: documentation, public generators, checks and
  device harnesses.

Data flow: layout and trace feed `swipe.candidates` and `swipe_rank.rank`;
`Keyboard.swipe_points` inserts a word and keeps a session for cycling and
revert. Tap letters feed `Editor.insert`, then `refresh_candidates` and
`predict_next_word`. Space, enter and punctuation commit the word through
autocorrect, learning and next-word prediction. The Android layer calls the
same engine through JNI and receives JSON state and fast text deltas.

## Public data decisions

- Frequency lists are generated from pinned AOSP LatinIME RU/EN wordlists
  (Apache-2.0) with explicit filtering and weight rules in
  `data/public/manifest.json`.
- Q6 RU/EN context models are generated only from pinned Tatoeba exports
  under CC BY 2.0 FR and keep attribution and modification notes in
  `data/public/q6/`.
- Morphology data comes from pinned public sources (AOSP LatinIME, LibreOffice
  Hunspell `ru_RU`, SCOWL) plus authored rules, with hashes and license texts in
  `data/open_morphology/`.
- Themes, fonts and icons are open-licensed or authored for betterkb. Licenses
  and provenance live under `data/licenses/`, `data/fonts/NOTICE.md`,
  `data/themes.tsv` and `data/chameleon.tsv`.
- Android builds stage only public data and reject non-public assets. Debug
  builds can point to an external local data folder for comparison; release
  builds always use the public profile.

## Verification

Blood checks and tests cover engine behavior, public pack manifests and
licenses, context LM loading, morphology guards and the mobile C ABI. Android
JUnit covers UI helpers and data profile rules. CI runs `blood check`,
`blood test`, `blood lint`, tool self-tests, `gen_morphology_data.py --verify`,
`check-public-assets --verify`, CLI smoke and golden checks, Android builds,
APK asset checks, JUnit and instrumentation compilation. Device e2e and
benchmark workflows run manually or on emulators in GitHub Actions.
