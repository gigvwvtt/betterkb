# Settings frontend architecture

The Android settings screen is a Java/View Material3 frontend. It keeps the existing visual language, preference keys, intent extras, accessibility text and release gating. Compose remains deferred.

## Controller split

| Unit | Before | After |
|---|---|---|
| `SettingsActivity.java` | 7414 lines, 248 methods, 128 fields | 502 lines, host/lifecycle/engine wiring only |
| `VariantFinalUIKit.java` | 602 lines | split into `SettingsUiKit` facade and focused factories |
| `VariantFinalShareSheet.java` | 528 lines | split into `LogShareSheet` and `ShareWarningDialog` |
| `HomeController.java` | 1314 lines | 136 lines; `HomeChecklistSection` (565), `HomeSearchSection` (215), `HomeTilesSection` (335), `HomeMenuSection` (209), `HomeReadiness`/`HomeOnboardingPrefs`/`SearchMatcher`/`SettingsSearchIndex` |
| `TuningController.java` | 1091 lines | 63 lines; `TuningTextSection` (273), `TuningParamsSection` (525), `TuningParamEditor` (178), `TuningTunerSection` (157), `TuningMath`/`TuningToggleGroups` |
| `DictionaryController.java` | 851 lines | 91 lines; `DictionaryListSection` (285), `DictionaryTabsSection` (280), `DictionarySwipeSection` (137), `DictionaryWordsSection` (142), `DictionaryPrivatePackSection` (local frequency-list route), `DictionaryModel`/`DictionaryAdapter`/`DictSwipeLayout` |
| `AppearanceController.java` | 809 lines | 99 lines; `AppearancePreviewSection` (293), `AppearanceSettingsSection` (436), `PreviewController` (209) |
| `QuickActionsController.java` | 733 lines | 64 lines; `QuickListsSection` (398), `QuickDragSection` (236), `QuickActionsModel`/`QuickActionsPresentation`/`QuickPreviewSheet` |
| `DeveloperController.java` | 509 lines | 58 lines; `DeveloperProfileSection` (205), `DeveloperAutocorrectSection` (144), `DeveloperShareSection` (88), `LogShareSheet`/`ShareWarningDialog` |

`SettingsActivity` is now a thin `SettingsHost` adapter. Feature work lives in constructor-injected controllers and section presenters under `settings/*`; only the Activity owns Android lifecycle, engine bind/await/retry and the single settings shell. `mobile/android/app/src/main/java` has 188 Java files, 93 of them under `settings/`, with shared section support in `settings/ui/SettingsSection.java`.

## Module tree

```text
ru/betterkb/mobile/
  SettingsActivity.java              lifecycle, engine await, SettingsHost impl, navigation facade

ru/betterkb/mobile/settings/
  core/
    Screen.java                      route enum
    SettingsNavigator.java           pure back stack, direction, anchor, per-screen scroll memory
    SettingsHost.java                Activity boundary contract
    SettingsDependencies.java        constructor-injected dependency bundle
    PrefsGateway.java / SharedPrefsGateway.java   preferences port and adapter
    EngineGateway.java / EngineGatewayAdapter.java engine port and null-safe adapter
    ImeGateway.java / AndroidImeGateway.java       IME enable/select/picker/observer port
    AudioGateway.java / AndroidAudioGateway.java   AudioTrack/ToneGenerator/Vibrator port
    LogShareGateway.java / AndroidLogShareGateway.java debug share port
    SettingsTelemetry.java           structured debug log/metrics facade over DebugLog/DebugMetrics
  theme/
    SettingsPalette.java             pure contrast-safe roles derived from keyboard theme
    ThemePaletteCache.java           memoized palette derivation keyed by theme fields
    ThemeState.java                  pure stored-theme selection rules
    ThemeController.java             theme reconciliation, palette cache, system bars, labels
  ui/
    SettingsFeature.java             base feature contract and host delegates
    SettingsSection.java             constructor-injected section base: host/gateways/UI wrappers, attach
    SettingsComponents.java          shared page scaffold, section/card/toggle builders
    SettingsUiKit.java               widget facade with palette and dp
    DrawableFactory.java             rounded/dashed/circle/ripple factory and cached ColorStateList
    CardFactory.java / ControlFactory.java / InputFactory.java / SegmentControl.java
    TypefaceCache.java               process-wide bundled font cache
    MiniKeyboardPreview.java         cached theme colors/shader keycap preview
    VisibilityAnimator.java          bounded expand/collapse expandable animator registry
    SettingsDialogs.java             styled confirm dialog
    SettingsOverlays.java            blocking profile-switch overlay
    SettingsRenderer.java            page chrome, palette cache application, render animation/scroll
  home/
    HomeController.java              thin home coordinator: scaffold, lifecycle, search/checklist/tiles/menu
    HomeChecklistSection.java        onboarding checklist, readiness warning, test input, collapse, failure card
    HomeSearchSection.java           search field wiring, cached index results, open result
    HomeTilesSection.java            three home tiles, card backgrounds and look/typing/sound summaries
    HomeMenuSection.java             secondary menu rows, footer links and summary text rules
    HomeReadiness.java               pure step/collapse/warning/reset rules
    HomeOnboardingPrefs.java         boolean-only persistence for home test completion
    SearchMatcher.java               pure search match/range
    SearchEntry.java / SettingsSearchIndex.java  cached localized search index
  tuning/
    TuningController.java            thin tuning coordinator for TEXT and PRECISION screens
    TuningTextSection.java           presets, reset entry, grouped behavior switches
    TuningParamsSection.java         primary calibration cards, grouped catalog, labels/formatters
    TuningParamEditor.java           bottom-sheet editor for one precision parameter
    TuningTunerSection.java          adaptive tuner card, apply/reset/incognito status
    TuningMath.java                  pure clamp/snap/diff rules
    TuningToggleGroups.java          UI key groups shared with tests
  appearance/
    AppearanceController.java        thin appearance coordinator: page skeleton and lifecycle
    AppearancePreviewSection.java    inline live keyboard preview, typing bubble, animated height
    AppearanceSettingsSection.java   theme cards/picker, size/text/fonts/key options,
                                     advanced strip motion sliders, scroll memory
    PreviewController.java           fullscreen preview screen and keyboard lifecycle
  sound/
    SoundController.java             sound/vibration settings and feedback test UI
  language/
    LanguageController.java          language, phonetic, one-handed, layout info
    LanguageAdapter.java / LanguageOption.java    language list adapter/model
  gestures/
    GesturesController.java          gesture diagram and engine toggle group
  dictionary/
    DictionaryController.java        thin dictionary coordinator wiring list/tabs/swipe/words
    DictionaryListSection.java       screen scaffold, search field, tabs/list widgets, empty state
    DictionaryTabsSection.java       tab model, query/cache state, debounced filter, focus refresh
    DictionarySwipeSection.java      horizontal tab swipe gesture and slide animation
    DictionaryWordsSection.java      add, block/unblock, forget and forget-all actions
    DictionaryModel.java             pure classify/filter/lower cache
    DictionaryAdapter.java / DictSwipeLayout.java  adapter and gesture layout
  quick/
    QuickActionsController.java      thin quick-action coordinator: build/reset/cleanup
    QuickListsSection.java           active/hidden lists, placement preview, persistence, preview sheet
    QuickDragSection.java            drag overlay, drop-zone hide target, reorder commit
    QuickActionsModel.java           pure active/hidden/move/destination rules
    QuickActionsPresentation.java    stable action resource mapping
    QuickPreviewSheet.java           quick action preview bottom sheet
  info/
    HelpController.java / AboutController.java / LicensesController.java
    LicensePresentation.java         localized license title/detail mapping
  developer/
    DeveloperController.java         thin debug-only coordinator for profile/autocorrect/share
    DeveloperProfileSection.java     data profile segment, status/result cards, switch orchestration
    DeveloperAutocorrectSection.java autocorrect profile and four feature switches
    DeveloperShareSection.java       diagnostics share card and log share sheet opener
    LogShareSheet.java / ShareWarningDialog.java
  QuickActionsPrefs.java, HapticSettings.java, StripMotionSettings.java,
  LicenseCatalog.java,
  TuningSettings.java, TuningCatalog.java, TuningParam.java, TunerStatus.java,
  AutocorrectFeatureSettings.java, FeaturePolicy.java
```

## Patterns and responsibilities

- **Strategy/Adapter ports**: `EngineGateway`, `PrefsGateway`, `ImeGateway`, `AudioGateway`, and `LogShareGateway` isolate Android/engine APIs behind interfaces with platform adapters. Controllers depend on the interfaces, not `SharedPreferences`/`Engine`/`AudioTrack` directly.
- **Facade/Factory**: `SettingsUiKit` is the single widget facade; `DrawableFactory`, `CardFactory`, `ControlFactory`, `InputFactory`, and `SegmentControl` own focused construction logic. `SettingsComponents` owns shared page/card/toggle scaffold.
- **Template/Controller**: `SettingsFeature` defines the page contract (`screens`, `build`, lifecycle, cleanup); each feature controller implements one route family with constructor injection from `SettingsDependencies`.
- **Command/State**: `SettingsNavigator` owns route transitions, direction, pending anchors and saved scroll positions; `SettingsRenderer` applies render reasons and animations; pure `HomeReadiness`, `SearchMatcher`, `ThemeState`, `DictionaryModel`, `QuickActionsModel`, `TuningMath`, and `SettingsPalette` carry testable rules.
- **Observer**: `SettingsTelemetry` fans out to existing `DebugLog`/`DebugMetrics` through one sink; `SettingsNavigator`/`ThemeController` notify feature runtime through injected `SettingsHost`.
- **Controller composition**: each large page controller is now a thin coordinator (58-136 lines) for its screen contract/lifecycle, while constructor-injected `SettingsSection` presenters under the same feature package own cohesive UI/state groups. Presenters receive the controller/owner plus shared host/gateway/telemetry/theme/UI dependencies through `SettingsSection`; `attach(palette, ui)` propagates palette changes to every section. Cross-section wiring stays explicit (`DictionaryList`/`Tabs`/`Swipe`/`Words`, `QuickLists`/`QuickDrag`, `AppearancePreview`/`Settings`), and `PreviewController` still owns the fullscreen keyboard separately from the inline appearance preview.

## Behavior preservation and release gating

- Preference keys (`betterkb_ui`, `theme`, `keyboard_size`, `sound`, `vibrate`, `space_label`, `one_handed_side`, `quick_actions`, `language`, etc.), engine tuning keys, intent extras, anchors, content descriptions, RU/EN strings, and dirty-state gating are unchanged.
- Developer/profiling sections, autocorrect feature flags and log share are still only reachable under `BuildConfig.DEBUG`; `SettingsActivity.navigate`/render and `SettingsSearchIndex` filter `DEVELOPER` entries in release, and `SettingsTelemetry` is a no-op when `DebugLog.isEnabled()` is false. Release never creates log files, share sheets, or raw typed-text telemetry.
- The keyboard Themes quick action opens the in-place two-column theme picker
  over the keyboard (`PanelMode.THEMES`, `ThemePickerPanel` backed by pure
  `ThemePickerModel`): all engine themes plus localized System last, selection
  check, miniature palette swatches, vertical drag scroll, Close to letters,
  and tap applying the theme through the shared System/night resolution and
  persistent `theme` preference before returning to letters. Debug logs use
  `ev=theme.picker.open/apply/close` with bounded key/count fields only; the
  debug toolbar long-press still cycles via `ThemeCycle` and logs
  `source=cycle`/`result`/`themes`. `UiDialogs.showThemes` remains for direct
  entry points such as the debug toolbar tap: it opens Appearance by launching
  `SettingsActivity` with the appearance route extra; back returns to the
  keyboard instead of stacking a second screen. The classic `DebugActivity`,
  quick action intents, `AutocorrectFeatureSettings`, `FeaturePolicy`, and
  `UiDialogs` entry points remain.
- Quick action `snippets` is an opt-in draft prototype (restored from Hidden):
  it opens an in-place panel over existing pinned clipboard entries, inserts
  the selected text, and logs only bounded length/counter fields in debug. See
  [snippets-pins-prototype.md](snippets-pins-prototype.md).

## Performance and memory optimizations

- Palette derivation/contrast calculation is cached by all theme fields via `ThemePaletteCache`; `SettingsUiKit` is reused while the palette instance is unchanged. Palette cache hits/misses and UI rebuild/reuse counts are recorded.
- Bundled typefaces use `TypefaceCache`; checked `ColorStateList` values are cached per `SettingsUiKit`; `MiniKeyboardPreview` caches resolved colors and gradient shader, so `onDraw` does no repeated contrast/shader allocation.
- Search builds its localized index once per controller (`SettingsSearchIndex`) instead of rebuilding all entries and strings per keystroke; filtering reuses `SearchMatcher`.
- Dictionary filtering caches lowercase tab keys once per source and debounces by 120ms; adapters are reused; live swipe/layout state is isolated from page chrome.
- Quick drag target calculation reuses a scratch `int[2]` (no per-move array allocation); drop/reorder persists through `QuickActionsPrefs`.
- Test tones reuse a static 440/880 Hz PCM buffer; `AndroidAudioGateway` owns delayed cleanup runnables and releases `AudioTrack`/`ToneGenerator` on stop/destroy; view animators, home collapse callbacks, dictionary debounce callbacks and overlay animations are cancelled on render/destroy.
- Settings renders log a timed `render` event with screen/reason/engine state; targeted interactions (switches, font/theme, font size, sliders, dictionary filters, quick drag) use in-place updates instead of whole-screen rebuilds where behavior allows.

## Observability

Home onboarding completion persists only the boolean `home_test_typed` flag in `betterkb_ui` through `PrefsGateway`; the typed text stays in instance state for rotation and is never written to preferences or logs. Effective completion is current non-empty text OR the persisted flag. Normal reopen, navigation back to Home and rotation keep the flag; step 3 stays done and the checklist collapses after 1300 ms when enable and select are healthy and the engine is open. HomeReadiness clears the flag on any real readiness warning (keyboard disabled, keyboard not selected, engine failure or failure page). The debug profile switch clears it before the overlay as an explicit reset. Clearing app data deletes the `betterkb_ui` SharedPreferences file and therefore clears it; no other action resets completion.

All settings frontend events use the existing debug-only facade: tag `betterkb.final`, line prefix `ev=variant.final.<event>`, and matching counter metric `variant.final.<event>` (`<event>.ms` for timed operations). No parallel logger exists. Fields are key=value, bounded to 280 characters, newline-sanitized, and never include typed text, dictionary words, clipboard contents, or passwords. Release builds have `DebugLog.isEnabled() == false`, so events and metrics are no-ops and no files are written.

Key greps:

```text
adb logcat -s betterkb.final        # debug build; DebugLog file sink also writes betterkb-perf-*.log
ev=variant.final.lifecycle.create
ev=variant.final.render screen=... reason=... duration_ms=...
ev=variant.final.nav.push screen=... depth=...
ev=variant.final.home.search query_len=... results=...
ev=variant.final.home.test_input chars=... has_text=...
ev=variant.final.home.readiness enabled=... selected=... typed=... persisted=... warning=...
ev=variant.final.home.test_persist action=save|clear source=... reason=... persisted=...
ev=variant.final.palette.refresh cached=... dark=...
ev=variant.final.appearance.strip_motion gate=live|reset duration_ms=... slide_dp=... ease_pct=...
ev=variant.final.theme.change stored=... resolved=...
ev=variant.final.tuning.preset id=... ok=... duration_ms=...
ev=variant.final.dictionary.filter tab=... shown=... total=... duration_ms=...
ev=variant.final.private_pack.pick gate=picker lang=... result=opened|selected|cancelled|rejected|failed reason=...
ev=variant.final.private_pack.import gate=validate|store lang=... result=ok|rejected|failed reason=... bytes=... words=... line=... sha256=... duration_ms=...
ev=variant.final.private_pack.apply gate=reload|rollback lang=... result=ok|failed reason=... duration_ms=...
ev=variant.final.private_pack.remove gate=remove lang=... result=ok|failed reason=... duration_ms=...
ev=variant.final.quick.drag.end action=... commit=... over_drop=...
ev=variant.final.sound.test sound_started=... vibrated=...
ev=variant.final.profile.switch requested=... active=... fallback=...
ev=variant.final.share.send redact=... encrypt=...
```

Feature coverage: navigation/render, engine ready/failed/retry, theme/palette/cache, home search/onboarding/readiness/collapse, tuning presets/reset/parameter editor/tuner, appearance theme/font/size/keys/preview, sound/vibration test lifecycle, language/phonetic/one-handed, dictionary tab/filter/add/block/unblock/forget/swipe/focus refresh, local frequency-list picker/validation/storage/engine reload/rollback (`PRIVATE_PACK`, self-provided file stored only in app-private storage, outside support), quick drag/reorder/hide/restore/preview, help/license open/read/failure, developer profile/autocorrect/share. Existing `ev=variant.final.*` names from the previous frontend are preserved; `betterkb analyze-logs` classifies them as settings UI events (section `settings`), and release gating is covered by `SettingsTelemetryTest` plus `FeaturePolicyTest`.

## Tests and manual QA points

Automated JUnit coverage lives under `mobile/android/app/src/test/java/ru/betterkb/mobile/` (settings packages plus `theme/`, `panels/` and `ui/`):
`SettingsNavigatorTest` (back stack/direction/anchor/scroll/release-gated restore), `SettingsTelemetryTest` (line format, timing metrics, bounded fields, silent disabled/release sink), `ThemePaletteCacheTest`, `ThemeStateTest`, `ThemeCycleTest`, `ThemePickerModelTest`, `SettingsPaletteTest`, `HomeReadinessTest` (effective completion and persistence reset rules), `HomeOnboardingPrefsTest` (boolean-only prefs wiring), `SearchMatcherTest`, `SettingsSearchIndexTest` (debug gating/cache/filter), `DictionaryModelTest`, `QuickActionsModelTest`, `SnippetsModelTest`, `TuningMathTest`, `TuningSettingsTest` (UI toggle group wiring; now checks `TuningTextSection`/`TuningParamsSection` own the toggle-group references), `HapticSettingsTest`, `StripMotionSettingsTest` (strip animation bounds/defaults and fake `PrefsGateway` persistence), `QuickActionsPrefsTest`, `AutocorrectFeatureSettingsTest`, `FeaturePolicyTest`, `StringsParityTest` (EN/RU parity and no Telegram wording); instrumentation `AppearanceStripMotionTest` (advanced appearance sliders present, live preview/persistence, reset) and `HomeOnboardingPrefsDeviceTest` (SharedPrefsGateway roundtrip).

Manual QA on a device after CI install:
1. Cold open: loading card, home three cards (`Theme/Typing/Sound`, RU `Как выглядит/Как печатает/Звук и вибрация`), onboarding checklist enable/select/test steps, test-input collapse after 1300ms and warning line. Type in Test typing: step 3 shows done, then close/reopen Settings and rotate; completion stays done and the checklist stays collapsed while enable/select are healthy and the engine opens. Disable or unselect the keyboard, trigger engine failure, switch the debug data profile, or clear app data: warning/failure UI appears, the checklist re-expands, and the persisted completion resets so a fresh open shows step 3 unchecked. Check logcat debug `ev=variant.final.home.test_persist` has only booleans/reasons, never the typed text.
2. Appearance: theme cards and horizontal scroll position, 16 open/original themes + System, font samples, size/text size/space label/icon style/transparent/boxed/hints, advanced appearance strip motion sliders (duration 60–400 ms default 200, slide 0–12 dp default 6, easing 0–100% default 65) showing current values, live preview typing update, persistence after reopening, reset to defaults, live typing bubble, fullscreen preview prev/next theme, system bars follow light/dark.
3. Tuning: Strict/Balanced/Relaxed preset selection highlight, reset confirmation, parameter groups/accordion, bottom-sheet editor reset/done, tuner switch/apply/reset and incognito caption.
4. Dictionary: three tabs, debounced search over cached lists, live horizontal swipe between tabs, add/exists/blocked/learned toasts, block/unblock/forget/forget-all, add/remove words reflected in tabs. Open «Локальный частотный список…»/«Local frequency list…»: verify the self-provided/outside-support copy, active language status, picker open/cancel, valid RU and EN lists, wrong-language/malformed/ZIP/BKD/too-large errors, replace, remove confirmation, built-in dictionary restored after removal, and that debug private profile disables the buttons.
5. Quick actions: header mini placement preview updates in place, drag reorder, drop-zone hide, restore from hidden (including opt-in Snippets), action preview bottom sheet close; Snippets panel shows only pinned clipboard entries, inserts on tap, closes to letters, and scrolls on drag.
6. Sound: toggles, volume/haptic sliders disabled/live states, AudioTrack/ToneGenerator/Vibrator test result and release on leaving screen.
7. Language/gestures: RU/EN selection, phonetic switch, layout info, one-handed segment; gesture switches.
8. Debug-only: Developer page appears only in debug APK; profile switch overlay/result/fallback; autocorrect profile/four switches; log share warning confirm/cancel, redaction/encryption toggles, password clear. Release build hides all of it and has no share sheet.
9. Themes quick action from the keyboard opens the in-place two-column picker over the keyboard (no Appearance screen is opened): all engine themes plus System last, current theme checked, vertical drag scroll, Close returns to letters without applying, tap applies the chosen theme (System resolves light/dark consistently) and closes back to letters while the keyboard stays visible. The debug toolbar tap still opens Appearance with back returning to the keyboard, its long-press still cycles via `ThemeCycle`, and quick action Settings still opens Home.

## Risks and follow-ups

- Visual regressions are guarded by keeping the same widget factory code, colors, strings, ids/anchors and layout params; final visual check still needs a manual device pass because CI only builds and runs JVM/unit/instrumentation compile checks.
- Feature controllers are thin coordinators, with behavior split into focused section presenters. The largest sections are `TuningParamsSection` (525 lines, parameter catalog/formatting/editor glue) and `HomeChecklistSection` (565 lines, onboarding/readiness/persistence/failure card); both stay focused on one cohesive screen part and can be split further only if they grow again.
- Profile switching still relies on `EngineHolder` process-global state; no engine/backend files were changed.
- Gradle and device verification runs through CI (`check`, `android`, `gate`) and the manual device QA above.
