# betterkb

betterkb is an open-source keyboard engine in Blood with a desktop CLI and
REPL, a C ABI for embedding, and an Android input method built on JNI. Public
builds use only source code and data under permissive or attribution licenses.
The engine, layouts, dictionaries, context models, morphology data, themes,
fonts and icons can be rebuilt and verified from pinned public sources.

## What is included

- Blood core in `pkg/kb`: layouts, typing, autocorrection, candidate ranking,
  next-word prediction, learned n-grams, swipe typing, morphology guards,
  dictionary and user words, editor, clipboard, emoji search, themes,
  extensions, launcher, logging and evaluation fixtures.
- BKLM v3 context language models for Russian and English in `data/public/q6/`
  (v1/v2 readers retained), built from pinned Tatoeba exports and scored by the
  runtime in `pkg/kb/context_lm/`.
- A strict-permissive public data pack in `data/public/` with frequency
  dictionaries, accent tables, emoji catalog and keywords, emoji rules,
  language registry, extension registry and junk tokens.
- An open morphology pack in `data/open_morphology/` for RU/EN autocorrect
  protection.
- Desktop CLI and REPL in `app/betterkb/`.
- Mobile engine C ABI in `app/betterkb-mobile/` and an Android IME app in
  `mobile/` with settings, customization, dictionary dialogs, export, import
  and an in-app license screen.

Current limitations:

- Public frequency lists and Q6 context models cover Russian and English. The
  other 47 language codes in `data/public/languages.tsv` have layouts and
  registry metadata but no bundled frequency list yet.
- Swipe typing and autocorrect run for RU and EN. Public emoji search uses
  keywords and authored Russian rules; ML emoji assets are not part of the
  public pack.
- Android builds target `arm64-v8a` because Blood currently provides the
  `android-arm64` target.
- The public repository contains only source code and data under permissive or
  attribution licenses. The optional debug private profile reads an external
  local data directory that is never committed, staged into the APK, or
  required by public CI. See [docs/clean-room.md](docs/clean-room.md).

## Documentation

- [docs/README.md](docs/README.md): index of all guides and reference pages.
- [docs/build.md](docs/build.md): desktop and Android build instructions,
  requirements, signing, verification and cleanup.
- [docs/development.md](docs/development.md): repository layout, tests, tools
  and CI workflow.
- [docs/backend-architecture.md](docs/backend-architecture.md): Blood package
  map, data flow, logging seam and extension rules.
- [docs/android-architecture.md](docs/android-architecture.md): Android layer,
  threads, JNI fast path, UI classes and CI.
- [docs/public-data-pack.md](docs/public-data-pack.md): public pack contents,
  sources, regeneration and verification.
- [docs/q6-public-data.md](docs/q6-public-data.md): committed Q6 models, sizes,
  hashes, source pin and attribution.
- [docs/context-lm-format.md](docs/context-lm-format.md): tokenization,
  held-out/validation splits, pruning, quantization, backoff, BKLM v1/v2/v3 binary layout and the
  `betterkb q6-experiments` Blood experiment runner/grid expander for deterministic matrix evaluation.
- [docs/context-lm-runtime.md](docs/context-lm-runtime.md): loading,
  scoring, ranking integration, `context_model` flag and diagnostics.
- [docs/context-lm-data.md](docs/context-lm-data.md): manual Tatoeba corpus
  pipeline and attribution obligations.
- [docs/clean-room.md](docs/clean-room.md): license allowlist, attribution,
  enforcement and data rules.
- [docs/eval.md](docs/eval.md): deterministic evaluation, benchmarks and
  GitHub Actions workflows.
- [docs/troubleshooting.md](docs/troubleshooting.md): common build, data and
  Android issues.
- [docs/usage.md](docs/usage.md): CLI and REPL commands.
- [docs/blood-update.md](docs/blood-update.md): Blood 0.0.30 pin and stdlib
  migration status.
- [mobile/README.md](mobile/README.md): Android app features, architecture and
  build summary.

## Quick start

Requirements: Blood 0.0.30 and Clang 16 or newer. Android builds also need JDK
17+, Android SDK 36, Android NDK 27.1.12297006 and, on Windows, PowerShell.
See [docs/build.md](docs/build.md) for the full matrix.

```bash
# Convert from the repository root
blood check
blood test
blood lint

cd app/betterkb
blood build -o ../../build/betterkb
cd ../..

./build/betterkb version
./build/betterkb check-public-assets --verify
./build/betterkb eval golden
./build/betterkb eval report
```

The CLI resolves its data directory from `BETTERKB_DATA`, then a prepared
`./data` directory with the public files at its root, then the repository
public-pack fallback `./data/public`, then `../../data` and `../../data/public`.
A prepared
data directory contains `ru_frequency.txt`, `en_frequency.txt`, `emojis.json`,
`emoji_keywords.tsv`, `emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`,
`languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt`, `themes.tsv`,
`chameleon.tsv`, `fonts/`, `open_morphology/`, `q6_ru.bin` and `q6_en.bin`.
CI stages that flat layout from `data/public/`, `data/public/q6/`,
`data/open_morphology/`, `data/themes.tsv`, `data/chameleon.tsv`,
`data/fonts/` and `data/licenses/`; the Android Gradle staging tasks assemble
the same layout for APK assets.

Useful CLI commands:

```bash
./build/betterkb features
./build/betterkb languages
./build/betterkb layout ru
./build/betterkb dict ru привет
./build/betterkb suggest ru прив
./build/betterkb autocorrect ru превет
./build/betterkb swipe ru привет
./build/betterkb next ru "я "
./build/betterkb next en "hello "
./build/betterkb emoji heart
./build/betterkb themes
./build/betterkb eval report --json
./build/betterkb repl
```

Android builds produce `build/betterkb-mobile-release.apk` and
`build/betterkb-mobile-debug.apk`:

```bash
pwsh -File mobile/build.ps1 -Release
bash mobile/build.sh --release
adb install -r build/betterkb-mobile-release.apk
```

The release APK contains the system IME service
`ru.betterkb.mobile/.BetterKbService` and the main `SettingsActivity` with the
three-card Final settings UI (theme, typing, sound, dictionary, quick actions
and localized licenses). It is the only launcher entry, labelled `betterkb`.
Debug builds add `DebugActivity` for device scenarios plus the debug-only
Developer section with the data profile switch and log sharing. See
[docs/android.md](docs/android.md) and [mobile/README.md](mobile/README.md).

## Package map

| Path | Purpose |
|---|---|
| `pkg/kb/text/` | UTF-8 helpers, case mapping, `ё`, word boundaries, language codes and alphabets. |
| `pkg/kb/layout/` | Key geometry, layout types, EN/RU layouts, symbols, numbers and phonetic layout; `row_logic/` holds text, filter and ranking rules. |
| `pkg/kb/dictionary/` | Dictionary types, open-addressed word index, frequency file loader, prefix and fuzzy suggestions, blocked and junk words, learn guard and JSON export/import. |
| `pkg/kb/nextword/` | Learned next-word pairs and per-locale user n-grams with decay, undo capture and pending writes. Optional model adapters attach when a profile supplies them. |
| `pkg/kb/context_lm/` | BKLM v1/v2/v3 tokenizer, generator, encoder/decoder and runtime scorer for RU/EN context models. |
| `pkg/kb/swipe/` | Swipe geometry, shape matching, smoothing, branch rescue and ranking. |
| `pkg/kb/morphology/` | RU/EN keep-only suffix, hyphen, `ё`, possessive and contraction guards; BKMS v1/v2 hash-filter parser and public lexicon loader (RU split whole-word/stem sections). |
| `pkg/kb/emoji/` | Public emoji catalog, keyword index and Russian word rules. |
| `pkg/kb/config/` | Settings, themes, extensions, persisted state, launcher and offline privacy policy. |
| `pkg/kb/assets/` | Open font registry and 49-language registry, alphabets and RTL metadata. |
| `pkg/kb/editor/` | Editor buffer, undo/redo operations, selection, cursor and clipboard history. |
| `pkg/kb/keyboard/` | Keyboard controller integration: state, input policy, loading, candidates, prediction, context fix, typing, autocorrect, gestures, history and diagnostics. |
| `pkg/kb/logging/` | Structured `key=value` log ring, bounded metrics, rotating file sink, observability config and `std.Log` adapter. |
| `pkg/kb/eval/` | Deterministic autocorrect, swipe, touch-noise, next-word and golden evaluation suites. |
| `pkg/kb/public_pack/` | Blood generator and verifier for `data/public/` and `data/licenses/public/`. |
| `pkg/kb/corpus_prep/` | Streaming Tatoeba TSV preparation, validation, attribution and metadata with a pinned lock file. |
| `app/betterkb/` | CLI entry point, commands, REPL, simulation, benchmark and public pack commands. |
| `app/betterkb-mobile/` | `Engine` wrapper, JSON serializers built with `std.json.Writer`, and `@export("bkb_*")` C ABI groups. |
| `mobile/` | Android Gradle app, Java IME and UI layer, JNI bridge `betterkb_jni.c`, build scripts and public asset staging. |
| `data/public/` | Strict-permissive public data pack and manifest. |
| `data/public/q6/` | Committed BKLM v3 RU/EN context models, manifest and attribution files. |
| `data/open_morphology/` | Open morphology runtime tables, provenance manifest and licenses. |
| `data/themes.tsv`, `data/chameleon.tsv`, `data/fonts/`, `data/licenses/` | Open themes, palettes, fonts, icons and full license texts. |
| `tools/` | Public data generators, e2e helpers, log analysis, benchmark and CI scripts. |
| `docs/` | Public documentation. |

## Data and licenses

The Blood source code is MIT. The public data pack contains only
strict-permissive sources:

- AOSP LatinIME RU/EN wordlists, Apache-2.0, with AOSP NOTICE.
- Unicode Character Database 18.0.0 and Emoji 18.0 test data, Unicode-3.0.
- muan/emojilib emoji keywords, MIT.
- betterkb authored tables, MIT.

The Q6 context models are derived from Tatoeba RU/EN exports under CC BY 2.0
FR. The committed files keep the Tatoeba credit, license link, modification
notes and sorted author lists in `data/public/q6/attribution-*.txt`. Tatoeba
was accessed at snapshot `2026-12-26`; the source lock and per-file hashes are
in `pkg/kb/corpus_prep/tatoeba.lock` and `data/public/q6/manifest.json`.

The open morphology pack derives from AOSP LatinIME (Apache-2.0), LibreOffice
Hunspell ru_RU (BSD-like README), SCOWL 2020.12.07 (MIT-like Copyright) and
MIT authored rules.

Evidence files:

- `data/public/manifest.json`, `data/public/NOTICE.txt`,
  `data/licenses/public/`
- `data/public/q6/manifest.json`, `data/public/q6/attribution-ru.txt`,
  `data/public/q6/attribution-en.txt`, `data/licenses/Tatoeba-CC-BY-2.0-FR.txt`
- `data/open_morphology/manifest.json`, `data/open_morphology/README.md`,
  `data/open_morphology/licenses/`
- `data/licenses/themes/`, `data/licenses/fonts/`,
  `data/licenses/icons/`
- [docs/public-data-pack.md](docs/public-data-pack.md),
  [docs/q6-public-data.md](docs/q6-public-data.md),
  [docs/clean-room.md](docs/clean-room.md)

Public builds and Android assets contain no material extracted from non-public
binaries. Public CI builds only the public data layout and rejects non-public
data assets in the APK. See [docs/clean-room.md](docs/clean-room.md) for the
allowlist, source rules and verification commands. Tests use the authored
synthetic corpus in `fixtures/mini/` and the committed public pack.

## Checks

CI in `.github/workflows/ci.yml` runs three jobs: `check`, `android` and
`gate`. The check job runs Blood check, tests and lint, tool self-tests,
morphology verification, the public asset verifier and CLI smoke tests. The
Android job builds debug and release APKs, verifies required public and license
assets, runs JUnit tests and compiles instrumentation tests. Manual workflows
cover benchmarks, report-only evaluations and latency probes, Android device
e2e runs, Android release builds, dictionary pack generation and Q6 model
regeneration. Details are in
[docs/development.md](docs/development.md) and [docs/eval.md](docs/eval.md).
