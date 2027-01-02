# Android public data, debug profiles and licenses

This page describes the Android data pack that ships in the APK, the debug-only
profile switch used for local comparison, and the in-app license screen.

## Bundled public data

Android builds stage only the committed public data pack plus the open theme,
font and morphology files:

| APK assets | Source | Purpose |
|---|---|---|
| `assets/data/ru_frequency.txt`, `en_frequency.txt` | `data/public/` | Tab-separated frequency dictionaries (AOSP LatinIME, Apache-2.0); authoring and fallback source |
| `assets/data/ru_frequency.bkdict`, `en_frequency.bkdict` | `data/public/` | Immutable BKD2 dictionary packs generated from the frequency text; BKD1 also readable; loaded read-only with text fallback |
| `assets/data/emojis.json`, `emoji_keywords.tsv`, `emoji_rules.tsv` | `data/public/` | Emoji catalog, keywords and authored Russian rules |
| `assets/data/accents.tsv`, `extensions.tsv`, `languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt` | `data/public/` | Accent table, extension registry, language registry and junk tokens |
| `assets/data/q6_ru.bin`, `q6_en.bin` | `data/public/q6/` | Q6 context models (Tatoeba CC BY 2.0 FR) |
| `assets/data/themes.tsv`, `chameleon.tsv`, `fonts/*` | `data/` open assets | Open themes and fonts |
| `assets/data/open_morphology/*` | `data/open_morphology/` | Public morphology lexicon and rules |
| `assets/data/engine_manifest.tsv` | generated from staged files | Groups, byte sizes and SHA-256 for lazy staging |
| `assets/licenses/**` | `data/licenses/`, manifests, notices | Full license and attribution texts |

The Gradle tasks `syncEngineAssets` and `syncLicenseAssets` stage these files
into `mobile/android/app/src/main/assets/`, and `generateEngineDataManifest`
writes the generated manifest into the APK asset merge directory. They do not
copy non-public assets.

### Lazy staging groups and incremental updates

`EngineData` extracts only the groups needed for the current operation into
`filesDir/engine-data/`:

| Group | Files | When staged |
|---|---|---|
| `core` | `emoji_rules.tsv`, `themes.tsv`, `chameleon.tsv`, `extensions.tsv`, `ru_engine_junk.txt`, `languages.tsv`, `lang_packs.txt` | Startup |
| `morphology` | `open_morphology/*` | Startup |
| `dict_ru` / `dict_en` | `ru_frequency.txt`, `ru_frequency.bkdict` / `en_frequency.txt`, `en_frequency.bkdict` | Startup for active language; before switching language |
| `q6_ru` / `q6_en` | `q6_ru.bin` / `q6_en.bin` | Background `startup_q6` warmup after open when `context_model` is enabled; before switching language; after enabling `context_model` |
| `emoji` | `emoji_keywords.tsv` | First emoji search |

`EngineHolder` reads the persisted language and `context_model` from the top
of `state.txt` before native open. `EngineData.ensureForStartup` stages only
`core`, `morphology` and the active dictionary (plus the persisted state
language dictionary when it differs). Q6 stays off the open critical path:
`bkb_open` uses `load_lazy_timed` without parsing Q6, and `Engine` queues a
background warmup after startup preferences that stages the active Q6 group
(`trigger=startup_q6`) and calls `bkb_ensure_q6`. Missing or malformed Q6 files
remain non-fatal and leave the non-Q6 prediction path active.
`Engine.setLanguage`/`toggleLanguage` still stage the target dictionary and
optional Q6 file before calling the native switch. Enabling `context_model`
stages Q6 and reopens the native handle with the exported state; the reopened
handle loads Q6 synchronously before activation so the toggle is applied
immediately. `Engine.emojiSearch` stages the emoji keyword index before
calling `bkb_emoji_search`. `EngineData.ensure(Context)` remains a full-pack
compatibility entry point used by instrumentation tests.

Each staged file is written to `<file>.tmp`, verified against the manifest
size and SHA-256, and atomically renamed. The installed `.staged` marker
records the package version and per-file size/hash, so an APK update copies
only missing or changed files, keeps unrelated staged groups and user files,
and removes stale non-public names. A missing or corrupt `.staged` marker is
recovered by hashing existing files against the manifest; a partial or
corrupted file is re-copied. Private debug profiles never invoke public
staging, and release builds always use the public profile.

The Blood engine resolves data files inside the active data directory in this
order:

1. Public frequency names (`ru_frequency.txt`, `en_frequency.txt`), falling
   back to compatible local frequency file names when the public files are
   absent.
2. Optional next-word models, emoji keyword index, emoji rules, themes,
   chameleon table, extension registry and junk list load only when present;
   a missing optional file becomes an empty table or a safe fallback.
3. Optional Q6 files (`q6_ru.bin`, `q6_en.bin`) load on demand. Missing,
   malformed or checksum-bad models are logged at debug level and leave the
   non-Q6 prediction path active.
4. Morphology tables under `open_morphology/` load when present and become a
   no-op guard pack when absent.

Frequency files may use space-separated `word count` or tab-separated
`word<TAB>weight` lines. The loader requests the sibling `*.bkdict` pack for a
public frequency file first and accepts BKD2 or BKD1; a missing, corrupt,
truncated or incompatible pack falls back to the text file and logs
`ev=dict.pack.fallback` at debug level. The pack layout and loader contract are
in `docs/dictionary-pack-format.md`.

Public CI builds the debug and release APKs and checks the built APK asset list.
The check fails if a required public/license asset is missing or if a known
non-public data asset is present.

`androidResources.noCompress 'bkdict', 'txt', 'ttf'` in
`mobile/android/app/build.gradle` stores the staged public dictionaries,
frequency text fallbacks and keyboard fonts uncompressed in the APK; other
asset types remain compressed. Public CI also verifies that the required
`ru_frequency.bkdict`, `en_frequency.bkdict`, `ru_frequency.txt`,
`en_frequency.txt` and `Manrope-Medium.ttf` entries in both debug and release
APKs are `ZIP_STORED` and fails the asset check when any of them is compressed.

## Debug data profiles (public / private local data)

Debug builds can choose between two data profiles. Release builds always use
the public profile.

| Profile | Source | Use |
|---|---|---|
| `public` (default) | Bundled public assets extracted to app storage | Normal keyboard behavior, public CI, release |
| `private` | External local data directory outside the app and git | Local comparison of private and public data in a debug build |

Requirements for the private profile directory:

- The directory must exist and contain at least one non-empty Russian
  frequency file and one non-empty English frequency file, using either the
  public or compatible local naming scheme.
- Copy an existing local data directory as-is. Optional files (next-word
  models, emoji tables, themes, morphology, fonts) load when present. If the
  directory is missing or incomplete, the app shows the fallback status and
  reloads the public profile instead of crashing.
- Private data is never bundled in the APK and never required by public CI.

### Switching in the debug UI

The debug APK shows the active profile in a badge on `DebugActivity` and in
the debug-only Developer section of `SettingsActivity`. `DebugActivity`
has `Public` / `Private` buttons; changing the profile persists the choice in
`betterkb_ui` shared preferences, closes the old engine cleanly (flushing
state), starts a new engine and recreates the visible screen. A missing or
incomplete private directory falls back to public with a visible badge and
`reason=...` status.

Debug-only overrides for e2e/bench runs:

- Intent extra: `--es data_profile private` on `DebugActivity` or
  `SettingsActivity`; optional `--es private_data_dir <absolute path>`.
- URI query on the debug deep link: `profile=private&private_data_dir=<path>`.
- Environment variable `BETTERKB_DATA_PROFILE` (read when the process
  inherits it; useful for local benches).
- Persisted preference: `data_profile` in the `betterkb_ui` SharedPreferences
  file (`public` or `private`; older alias values are accepted).

Default private directory:
`/sdcard/Android/data/ru.betterkb.mobile/files/private-data/`
(`context.getExternalFilesDir(null)/private-data/`).

### Push a local data directory and compare on a device

1. Install the debug APK from the CI artifact `betterkb-mobile-apk`
   (`build/betterkb-mobile-debug.apk`).
2. Push the local data directory (the folder itself, contents at its root)
   to the private profile directory:

```bash
adb shell mkdir -p /sdcard/Android/data/ru.betterkb.mobile/files/private-data
adb push ./private-data/. /sdcard/Android/data/ru.betterkb.mobile/files/private-data/
adb shell ls /sdcard/Android/data/ru.betterkb.mobile/files/private-data
```

If `adb push` to `Android/data` is blocked on the device, copy through
`/data/local/tmp` with the debuggable app's `run-as`:

```bash
adb push ./private-data /data/local/tmp/betterkb-private-data
adb shell run-as ru.betterkb.mobile sh -c \
  'mkdir -p /sdcard/Android/data/ru.betterkb.mobile/files/private-data && \
   cp -r /data/local/tmp/betterkb-private-data/. \
         /sdcard/Android/data/ru.betterkb.mobile/files/private-data/'
```

3. Open the debug app (`DebugActivity`), check the profile badge, and tap
   `Public` or `Private`. Or launch directly with an intent override:

```bash
adb shell am start -n ru.betterkb.mobile/.DebugActivity --es data_profile private
adb shell am start -n ru.betterkb.mobile/.DebugActivity --es data_profile public
```

4. Test the same flows in both profiles and compare:
   - RU/EN prediction and next-word suggestions (Q6 models are present only in
     the public pack; the private profile uses its local data).
   - Autocorrect, typo guard and swipe typing.
   - Morphology protection for RU/EN forms.
   - Themes, fonts, icon style and keyboard size.
   - Emoji categories, Russian emoji rules and keyword search.
   - Q6 `context_model` on/off in Settings → Typing.
5. Return to `Public` before finishing, or reinstall/clear app data to reset
   the persisted preference.

### QA matrix for a debug device

| Aspect | Public profile | Private local profile | Check |
|---|---|---|---|
| RU/EN next-word prediction | Public frequency dictionaries + bundled Q6 models | Local data; optional next-word models, Q6 if present | Type a phrase and a space, compare suggestions; toggle `context_model` on/off |
| Autocorrect and swipe | Public frequency dictionaries + morphology pack | Local frequency dictionaries + morphology pack if present | Type `веером` + space, swipe `работа`/`привет`, RU and EN |
| Morphology protection | Public `open_morphology` tables | Local tables if present, no-op if absent | RU productive endings/ё/hyphen, EN possessives/contractions |
| Themes/fonts/icons | Open themes/fonts staged from repo | Local `themes.tsv`/fonts if present, otherwise public assets | Switch themes in Settings → Appearance, reload profile, check no crash |
| Emoji | Public catalog/keywords/rules | Local tables if present, else empty safe fallback | Open emoji panel, search by English keyword and Russian rule |
| Profile badge/status | `public` badge | Active `private` or visible public fallback with reason/detail | Toggle both; remove/rename private folder and confirm fallback |
| Release guarantee | Always public | Ignored (no UI/override) | Install release APK, confirm no profile controls and normal public behavior |

### Debug logs and metrics

Debug builds log profile resolution and switches to logcat and
`filesDir/logs/betterkb-perf-*.log`. Release builds stay silent.

```bash
adb logcat -s betterkb.profile betterkb.data
# Or pull the rotating debug logs:
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
grep -E 'ev=profile\.(resolve|switch)|ev=data\.stage|profile=' betterkb-logs/*
```

Stable keys:

- `ev=profile.resolve profile=<public|private> requested=<...> source=<release_forced|intent|env|pref|default> fallback=<true|false> reason=<ok|debug_only|private_dir_missing|private_incomplete|invalid_requested|engine_open_failed>`
- `ev=profile.switch requested=<...> profile=<...> source=... fallback=... reason=...`
- `ev=data.stage trigger=<startup|startup_q6|language|context_model|emoji|full> profile=public groups=<comma-separated> requested=<n> copied=<n> skipped=<n> copied_bytes=<n> skipped_bytes=<n> stale_removed=<n> state=<ok|recovered> marker=<ok|write_failed> manifest_ms=<n> state_ms=<n> copy_ms=<n> marker_ms=<n> elapsed_ms=<n> result=<copied|up_to_date>`
- `ev=data.stage_failed trigger=<...> profile=<...> [file=<public asset path>] reason=<manifest_missing|manifest_invalid|group_missing|dir_create_failed|source_missing|copy_failed|size_mismatch|hash_mismatch|rename_failed> elapsed_ms=<n>`
- Debug metrics: `data.profile.public`, `data.profile.private`,
  `data.profile.fallback`, `data.profile.switch`, `data.stage_ms`,
  `data.stage.manifest_ms`, `data.stage.state_ms`, `data.stage.copy_ms`,
  `data.stage.marker_ms`, `data.stage.requested`, `data.stage.copied`,
  `data.stage.skipped`, `data.stage.bytes_copied`,
  `data.stage.bytes_skipped`, `data.stage.result.copied`,
  `data.stage.result.up_to_date`, `data.stage.state_recovered`,
  `data.stage.marker_write_failed`, `data.stage.failure`,
  `data.stage.fail.<reason>`, `data.stage.blocked`,
  `engine.reopen.context_model`, `engine.reopen.failed`,
  `engine.reopen_ms`.
- `betterkb.perf` logs `engine.reopen reason=context_model active=<ru|en>
  ms=<n>` when enabling `context_model` reloads the native handle,
  `engine init native=..ms state=..ms refresh=..ms lib=..ms lib_wait=..ms`,
  `engine q6 load active=<ru|en> ms=<n> result=<loaded|unavailable>`, and
  `engine trim active=<ru|en> ms=<n>`.
  Logs contain only public asset names, group names, counts, sizes and
  reasons; no raw user text or secrets.

### Release guarantee

`DataProfile.resolve` checks `BuildConfig.DEBUG`. When it is false, the
result is always `profile=public source=release_forced reason=debug_only`, and
persisted preferences, intent extras and environment overrides are ignored.
The release APK contains no private data, no private profile UI and no
`DebugActivity`. Unit tests cover release forcing, debug preference/intent/env
resolution, missing/incomplete private fallback and the absence of non-public
assets in the staged app assets.

## License and About screen

Settings → About → Licenses and data opens a scrollable list of bundled
documents: public data pack notice/manifest, Apache-2.0 and AOSP LatinIME
NOTICE, Unicode-3.0, emojilib MIT, betterkb MIT, Tatoeba CC BY 2.0 FR with
Q6 manifest and RU/EN author attribution lists, morphology licenses (Apache-2.0,
AOSP NOTICE, Hunspell ru_RU README, SCOWL Copyright), theme licenses, font
licenses and Material Icons license. Tapping a document opens a full-text
selectable screen without a WebView. All texts are bundled under
`assets/licenses/`.
