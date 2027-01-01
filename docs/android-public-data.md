# Android public data, debug profiles and licenses

This page describes the Android data pack that ships in the APK, the debug-only
profile switch used for local comparison, and the in-app license screen.

## Bundled public data

Android builds stage only the committed public data pack plus the open theme,
font and morphology files:

| APK assets | Source | Purpose |
|---|---|---|
| `assets/data/ru_frequency.txt`, `en_frequency.txt` | `data/public/` | Tab-separated frequency dictionaries (AOSP LatinIME, Apache-2.0) |
| `assets/data/emojis.json`, `emoji_keywords.tsv`, `emoji_rules.tsv` | `data/public/` | Emoji catalog, keywords and authored Russian rules |
| `assets/data/accents.tsv`, `extensions.tsv`, `languages.tsv`, `lang_packs.txt`, `ru_engine_junk.txt` | `data/public/` | Accent table, extension registry, language registry and junk tokens |
| `assets/data/q6_ru.bin`, `q6_en.bin` | `data/public/q6/` | Q6 context models (Tatoeba CC BY 2.0 FR) |
| `assets/data/themes.tsv`, `chameleon.tsv`, `fonts/*` | `data/` open assets | Open themes and fonts |
| `assets/data/open_morphology/*` | `data/open_morphology/` | Public morphology lexicon and rules |
| `assets/licenses/**` | `data/licenses/`, manifests, notices | Full license and attribution texts |

The Gradle tasks `syncEngineAssets` and `syncLicenseAssets` stage these files
into `mobile/android/app/src/main/assets/`. They do not copy legacy/proprietary
assets. `EngineData` extracts the engine files into
`filesDir/engine-data/` on first use.

The Blood engine resolves data files inside the active data directory in this
order:

1. Public frequency names (`ru_frequency.txt`, `en_frequency.txt`), falling
   back to legacy/owner-supplied frequency names when the public files are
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
`word<TAB>weight` lines.

Public CI builds the debug and release APKs and checks the built APK asset list.
The check fails if a required public/license asset is missing or if a known
legacy data asset is present.

## Debug data profiles (public / private local data)

Debug builds can choose between two data profiles. Release builds always use
the public profile.

| Profile | Source | Use |
|---|---|---|
| `public` (default) | Bundled public assets extracted to app storage | Normal keyboard behavior, public CI, release |
| `private` | Owner-supplied local legacy data directory outside the app and git | Local comparison of legacy and public data in a debug build |

Requirements for the private profile directory:

- The directory must exist and contain at least one non-empty Russian
  frequency file and one non-empty English frequency file, using either the
  public or legacy file naming scheme.
- Copy the owner's existing local legacy data directory as-is. Optional files
  (legacy next-word models, emoji tables, themes, morphology, fonts) load when
  present. If the directory is missing or incomplete, the app shows the
  fallback status and reloads the public profile instead of crashing.
- Private data is never bundled in the APK and never required by public CI.

### Switching in the debug UI

The debug APK shows the active profile in a badge on `DebugActivity` and in
Settings under `Data profile (debug)` (debug builds only). `DebugActivity`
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
  file (`public` or `private`; `legacy` is accepted as an alias).

Default private directory:
`/sdcard/Android/data/ru.betterkb.mobile/files/private-data/`
(`context.getExternalFilesDir(null)/private-data/`).

### Owner instructions: push private data and compare on the Redmi

1. Install the debug APK from the CI artifact `betterkb-mobile-apk`
   (`build/betterkb-mobile-debug.apk`).
2. Push the owner's local legacy data directory (the folder itself, contents
   at its root) to the private profile directory:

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

### QA matrix for the Redmi

| Aspect | Public profile | Private local profile | Check |
|---|---|---|---|
| RU/EN next-word prediction | Public frequency dictionaries + bundled Q6 models | Owner-supplied legacy data; optional legacy next-word models, Q6 if present | Type a phrase and a space, compare suggestions; toggle `context_model` on/off |
| Autocorrect and swipe | Public frequency dictionaries + morphology pack | Owner-supplied frequency dictionaries + morphology pack if present | Type `веером` + space, swipe `работа`/`привет`, RU and EN |
| Morphology protection | Public `open_morphology` tables | Owner-supplied tables if present, no-op if absent | RU productive endings/ё/hyphen, EN possessives/contractions |
| Themes/fonts/icons | Open themes/fonts staged from repo | Owner-supplied `themes.tsv`/fonts if present, otherwise public assets | Switch themes in Customization, reload profile, check no crash |
| Emoji | Public catalog/keywords/rules | Owner-supplied tables if present, else empty safe fallback | Open emoji panel, search by English keyword and Russian rule |
| Profile badge/status | `public` badge | Active `private` or visible public fallback with reason/detail | Toggle both; remove/rename private folder and confirm fallback |
| Release guarantee | Always public | Ignored (no UI/override) | Install release APK, confirm no profile controls and normal public behavior |

### Debug logs and metrics

Debug builds log profile resolution and switches to logcat and
`filesDir/logs/betterkb-perf-*.log`. Release builds stay silent.

```bash
adb logcat -s betterkb.profile
# Or pull the rotating debug logs:
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
grep -E 'ev=profile\.(resolve|switch)|profile=' betterkb-logs/*
```

Stable keys:

- `ev=profile.resolve profile=<public|private> requested=<...> source=<release_forced|intent|env|pref|default> fallback=<true|false> reason=<ok|debug_only|private_dir_missing|private_incomplete|invalid_requested|engine_open_failed>`
- `ev=profile.switch requested=<...> profile=<...> source=... fallback=... reason=...`
- Debug metrics: `data.profile.public`, `data.profile.private`,
  `data.profile.fallback`, `data.profile.switch`.

### Release guarantee

`DataProfile.resolve` checks `BuildConfig.DEBUG`. When it is false, the
result is always `profile=public source=release_forced reason=debug_only`, and
persisted preferences, intent extras and environment overrides are ignored.
The release APK contains no private data, no private profile UI and no
`DebugActivity`. Unit tests cover release forcing, debug preference/intent/env
resolution, missing/incomplete private fallback and the absence of legacy
assets in the staged APK assets.

## License and About screen

Settings → About → Licenses and data opens a scrollable list of bundled
documents: public data pack notice/manifest, Apache-2.0 and AOSP LatinIME
NOTICE, Unicode-3.0, emojilib MIT, betterkb MIT, Tatoeba CC BY 2.0 FR with
Q6 manifest and RU/EN author attribution lists, morphology licenses (Apache-2.0,
AOSP NOTICE, Hunspell ru_RU README, SCOWL Copyright), theme licenses, font
licenses and Material Icons license. Tapping a document opens a full-text
selectable screen without a WebView. All texts are bundled under
`assets/licenses/`.
