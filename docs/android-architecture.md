# Android-слой: карта кода

## Поток данных

```text
data/ + assets/data
        │
        ▼
EngineData.ensure() ──► filesDir/engine-data   (фоновый поток betterkb-init)
        │
        ▼
EngineHolder (betterkb-init thread, prewarm/whenReady)
        │
        ▼
Engine (Java JSON-мост, fast-delta) ──► NativeEngine (JNI, synchronized) ──► libbetterkb_jni.so
                                                                              │
                                                                              ▼
                                                                        libbetterkb_core.so
                                                                        (app/betterkb-mobile/ffi/*.blood,
                                                                         mobile.blood, json/*.blood)
                                                                              │
                                                                              ▼
                                                                          pkg/kb (движок)
```

## Потоки и ответственность

- **main (UI)**: отрисовка `KeyboardView`, обработка касаний, разбор состояния
  в `Engine`, экран настроек `SettingsActivity`.
- **`betterkb-init`**: `EngineHolder.prewarm()` распаковывает данные
  (`EngineData.ensure()`), создаёт `Engine` и грузит движок через
  `bkb_open`/`load_lazy` (только словарь и модель активного языка);
  `SettingsActivity` и IME не ждут загрузку и не вызывают `EngineData.ensure`
  на main, а получают движок через `whenReady()` (на время загрузки
  показывается заглушка). Восстановленный fragment настроек не блокирует
  `EngineHolder.get`, а догружает экран после `bindEngine`. Метрики
  `engine.cold_data_ms`/`engine.cold_open_ms`, строка
  `EngineHolder open ..ms data=..ms`. Миграция авто-капса по умолчанию
  (`autoCapsBox=false`) сохраняется синхронно.
- **`betterkb-candidates`**: фоновый пересчёт кандидатов через
  `bkb_refresh_candidates`; `SuggestionRefreshGate` (`refreshSeq`) отбрасывает
  устаревшие результаты, `candidateDirty` не даёт пересчитывать дважды,
  задержка зависит от темпа набора (80 мс обычно, 160 мс при быстром вводе).
  Синхронные `Engine.blockWord`/`Engine.unblockWord` после нативного вызова
  инвалидируют очередь отложенного refresh и pending swipe (`inputGen`), затем
  делают полный `act()` и `notifyCandidatesRefreshed()`, поэтому задача,
  поставленная до блокировки, не может опубликовать заблокированное слово.
- **`betterkb-swipe`**: асинхронный разбор свайпа через `bkb_swipe`; результат
  применяется на main только если `inputGen` не изменился.
- **`betterkb-io`**: `saveStateNow()`: экспорт состояния и запись `state.txt`
  вне main-потока; `onTrimMemory(TRIM_MEMORY_COMPLETE)` вызывает
  `flushStateAsync()`, не блокируя main. `bkb_export_state` перед сериализацией применяет
  отложенную очередь `pending_ngram_writes` (`flush_ngram_history_writes`);
  до этого backspace/revert/incognito/смена поля могут отменить ожидающие
  наблюдения. Атомарная запись через `EngineStateFile` не меняется.
- **`betterkb-clip`**: чтение системного буфера обмена в `BetterKbService`,
  чтобы не блокировать main.
- **`NativeEngine`**: все JNI-вызовы `synchronized` на инстансе; Blood-движок
  создаётся через `std.hot.box_new_shared` и может вызываться с разных потоков.
- **Ленивые ресурсы и память**: `load_lazy` не парсит словарь/модель
  неактивного языка и emoji-индекс; `bkb_set_lang`/`bkb_toggle_lang` синхронно
  вызывают `switch_language` (при ошибке возвращают 0 и оставляют язык
  прежним), `bkb_emoji_search` догружает emoji-индекс. `bkb_trim_memory`
  выгружает неактивные словарь/модель, emoji-индекс и кэш тем Java;
  активный язык, user-слова, выученные пары и `state.txt` сохраняются.
  `BetterKbService.onTrimMemory` дергает trim даже без привязанного view через
  `EngineHolder.peek()`.

## Быстрый путь и телеметрия

- Быстрый путь тапа: `Engine.tap` вызывает `NativeEngine.tapDeferred` →
  `bkb_tap_deferred` (`defer_candidates=true` атомарно внутри движка).
  Кандидаты пересчитываются в фоне через 80/160 мс после последнего нажатия
  (`Engine.scheduleCandidateRefresh`) и ограничены быстрым списком (до 6).
  Полные 20 досчитываются по требованию через `Engine.expandCandidates` →
  `bkb_expand_candidates` на флик/попап; `expandCandidates` сначала
  сбрасывает отложенный refresh через `flushCandidateRefresh`, поэтому
  генерационные токены `SuggestionRefreshGate` не публикуют устаревший список.
- `bkb_fast_delta` возвращает динамические поля (`text` как префиксная дельта
  `p/old_len/s`, `lang`, `mode`, `shift`, `candidates`,
  `candidates_expanded`, `sel_start/sel_end`, `allow_swipe`, `phonetic`,
  `context_fix`, `perf`). `Engine.applyTextDelta`
  склеивает дельту с прошлым текстом и при несовпадении базы падает обратно на
  полный `bkb_state`. Полный `bkb_state` читается на старте и после статических
  изменений (настройки, темы, словарь, буфер).
- `bkb_fast_state` остаётся для полного динамического снимка; `bkb_fast_delta`
  используется на каждом шаге набора.
- `BetterKbService` пропускает самовызванный `onUpdateSelection` по
  `expectedSelection`/`syncing` и сравнивает текст до курсора, чтобы не
  дёргать движок лишний раз; `syncText` отправляет в `InputConnection` только
  суффиксную правку.
- JNI `read_json` переиспользует thread-local буфер вместо `malloc(256 KiB)`
  на каждый вызов.
- `KeyboardCanvas` переиспользует пулы `RectF`, кисти, метрики темы и шрифты;
  `CandidateStrip` анимирует строку кандидатов 120 мс fade-in. Чистые
  классификаторы и геометрия вынесены в `input/`, `theme/`, `ui/` с JUnit-тестами.
- `pkg/kb/keyboard/candidates.blood` пишет в `perf`: `p=` prefix/fuzzy, `z=` fuzzy, `c=`
  corrections/emoji, `r=` rerank, `f=` filter (микросекунды). Лог:
  `betterkb.perf: candidates bg=..ms refresh=..ms p=.. z=.. c=.. r=.. f=..
  expanded=.. count=.. [...]`; структурированный лог ядра добавляет `limit=6/20`
  и `expanded=false/true`. On-demand expand логируется отдельной строкой
  `candidates expand ..ms count=..` и метриками `candidate.expand*`.
- `Engine.tap` логирует медленные нажатия (`native`/`act` >= 3 мс),
  `Engine.refresh`/`refreshFast` разбор >= 3 мс, `saveState` >= 4 мс.
  Те же строки и диагностика ядра через `bkb_set_log`/`bkb_log_drain`
  (`Engine.drainCoreLog`) идут в `DebugLog`; в debug-сборке `LogcatSink`
  сохраняет тег `betterkb.perf`, а `DebugLogFileSink` пишет в
  `filesDir/logs/betterkb-perf-YYYY-MM-DD.log` (ротация 2 МиБ × 5).
  `DebugMetrics` копит ограниченные счётчики/гистограммы, а debug-only
  `DebugLogExport`/`DebugLogExportReceiver` копирует логи и метрики в
  external files dir для `adb pull` без `run-as`.
  Release: `BuildConfig.DEBUG` == false, `DebugLog`/`DebugMetrics` — no-op,
  файлы не создаются, экспорт-приёмника нет. Подробности в
  [logging.md](logging.md).

## Где что менять

| Задача | Файлы |
|---|---|
| Новая логика ввода/предиктов | `pkg/kb/**/*.blood`, при необходимости `app/betterkb-mobile/ffi/*.blood` или `json/*.blood` |
| Новый JNI-метод | `app/betterkb-mobile/ffi/*.blood` → `betterkb_jni.c` (префикс `Java_ru_betterkb_mobile_engine_NativeEngine_*`) → `engine/NativeEngine.java` → `engine/Engine.java` |
| Внешний вид клавиш/подсказок | `ui/KeyboardView.java`, `ui/KeyPainter.java`, `ui/KeyboardCanvas.java`, `theme/ThemeRoles.java` |
| Размеры и геометрия клавиатуры | `ui/KeyboardSize.java`, `ui/KeyboardGeometry.java`, `ui/KeyboardView.java`; ширины раскладок нормализованы в `pkg/kb/layout/layout_builders.blood` |
| Жесты, флики, свайпы | `ui/KeyboardTouchRouter.java`, `input/FlickGesture.java`, `input/TwoFingerGesture.java`, `input/TwoFingerTracker.java`, `pkg/kb/keyboard/gestures.blood` (`swipe_points`, `side_flick`) |
| Панели эмодзи и буфера | `panels/EmojiPanel.java`, `panels/ClipboardPanel.java`, `panels/ClipboardPanelState.java`, `panels/QuickActionsPanel.java` |
| Настройки | `SettingsActivity.java`, `settings/SettingsScreenBuilder.java`, `settings/SettingsFilter.java`, `pkg/kb/config/settings.blood` |
| Словарь и экспорт/импорт | `ui/DictionaryDialogs.java`, `ui/UiDialogs.java`, `engine/Engine.java`, `pkg/kb/dictionary/transfer.blood` |
| IME-окно и системные бары | `BetterKbService.java`, `input/ImeTextMirror.java`, `input/ClipboardWatcher.java`, `ui/ImeWindowChrome.java`, `ui/EdgeToEdge.java` |
| Упаковка и сборка | `mobile/build.sh`, `mobile/build.ps1`, `mobile/android/app/build.gradle` |
| Тесты и CI | `pkg/kb/**/*_tests.blood`, `app/betterkb-mobile/tests/`, `mobile/android/app/src/test/`, `tools/android_e2e.py`, `tools/smoke_cli.py`, `tools/bench_engine.py`, `tools/ci/`, `.github/workflows/` |

## Ключевые классы Java

Корневые Android-компоненты остаются в `ru.betterkb.mobile`, остальной слой
разбит по назначению:

- **`BetterKbService.java`** — `InputMethodService`; связывает `KeyboardView`,
  `ImeTextMirror` (суффиксная синхронизация `InputConnection` и выборки),
  `ClipboardWatcher` (фоновое чтение буфера) и `ImeWindowChrome` (системные
  бары, inset навигации, прозрачный фон one-handed).
- **`SettingsActivity.java`** — Material3-экран с поиском и асинхронной
  загрузкой движка (без блокирующего `EngineHolder.get` даже для
  восстановленного fragment: экран собирается в `bindEngine` после
  готовности движка); дерево настроек собирает `SettingsScreenBuilder`,
  фильтрует `SettingsFilter`, диалог быстрых действий — `QuickActionsDialog`.
- **`DebugActivity.java`** (`src/debug`) — отладочная площадка с inline
  `KeyboardView` для `tools/android_e2e.py`; в release APK не входит.
- **`engine/`** — `Engine` (команды и фоновые воркеры), `EngineState`
  (разбор JSON состояния и раскладки), `EngineStateFile` (чтение и атомарная
  запись `state.txt`), `EngineDelta` (чистая текстовая дельта), `NativeEngine`
  (JNI, `synchronized`), `EngineData` (распаковка данных), `EngineHolder`
  (процессный singleton, `prewarm`/`whenReady`).
- **`ui/`** — `KeyboardView` (жизненный цикл view и делегирование),
  `KeyboardRenderer` (отрисовка сцены, фон, dock, trace, панель feedback),
  `KeyboardCanvas` (кисти, шрифты, кэш темы и градиента), `KeyPainter`
  (клавиши, превью, панель акцентов), `CandidateStrip` (3 слота, context-fix,
  анимация), `KeyboardTouchRouter` (тапы, свайпы, флики, two-finger,
  side-delete, hold-панель), `TapRules`, `KeyHit`, `KeyProximityGrid`
  (сетка 32×16, до 16 клавиш на ячейку), `KeyHitCache` (кэш по раскладке,
  размеру и режиму), `HoldPanelLayout`, `SlideModifier`,
  `SideDeleteGesture` (чистые правила жестов), `KeyFeedback` (чистая
  классификация звука по типу клавиши), `KeyboardFeedback`
  (звук/вибрация/тики), `KeyboardAccessibility` (сводка и объявления),
  `KeyboardGeometry` (включая чистые `contentWidth`/`contentLeft` для
  one-handed dock), `KeyboardSize`, `EdgeToEdge`, `ImeWindowChrome`. Диалоги
  разбиты на `UiDialogs` (фасад), `DialogChrome`, `ThemePickerDialog`,
  `EmojiDialog`, `ClipboardDialog`, `EditorDialog`, `LauncherDialog`,
  `CandidatePopoverDialog`, `DictionaryDialogs`, `SystemClipboard`.
- **`pkg/kb/keyboard/proximity_grid.blood`** — чистая сетка ближайших клавиш
  32×16 и кэш `proximity_cache` в `Keyboard`; инвалидация по языку, режиму,
  фонетике, варианту и размеру раскладки.
- **`pkg/kb/keyboard/spatial_gate.blood`** — пространственный гейт
  автокоррекции по реальным координатам тапов и геометрии клавиш.
- **`pkg/kb/eval/spatial_noise_eval.blood`** — детерминированные уровни
  шума касаний и метрики `accurate_rate`/`preserve_rate`/
  `false_correction_rate` для RU/EN sweep.
- **`panels/`** — `PanelHost` (интерфейс хоста), `PanelMode`, `PanelColors`,
  `PanelTouchState`, `EmojiPanel` (состояние, поиск, touch), `EmojiQuery`
  (чистое состояние строки поиска), `EmojiPanelRenderer` (сетка, поиск
  split/row, компактная клавиатура, пулы геометрии), `ClipboardPanel`
  (карточки, pin, свайп-удаление), `ClipboardPanelState` (чистое отображение
  заголовков карточек, hit-классификация и подсчёт закреплённых), `QuickActionsPanel`
  (hold-and-slide меню), `EmojiCatalog`.
- **`input/`** — `FlickGesture`, `TwoFingerGesture`, `TwoFingerTracker`,
  `PunctuationCycle`, `Accents`, `SwipeTrace`, `ImeTextMirror`,
  `ClipboardWatcher`.
- **`theme/`** — `ThemeRoles` (семейства стилей, метрики, цвета, контраст).
- **`settings/`** — `SettingsScreenBuilder`, `SettingsFilter`,
  `QuickActionsDialog`, `QuickActionsPrefs`, `HapticSettings`.
- **`logging/`** — `DebugLog` (debug-only facade, bounded queue, background
  `betterkb-log` thread), `DebugLogConfig`, `LogSink`, `LogcatSink`,
  `DebugLogFileSink` (`filesDir/logs/betterkb-perf-YYYY-MM-DD.log`, 2 MiB × 5
  rotation), `LogFormatter`, `LogEvent`, `LogLevel`, `DebugMetrics`
  (потокобезопасные ограниченные счётчики/гистограммы), `DebugLogExportCopier`
  (чистое Java-копирование экспорта) и `DebugLogExport` (debug-only экспорт в
  external files dir). В debug-манифесте также `DebugLogExportReceiver` для
  `am broadcast` без `run-as`. Полное описание и извлечение логов:
  [logging.md](logging.md).

## Структура пакетов

```text
ru/betterkb/mobile/
  BetterKbService.java
  SettingsActivity.java
  engine/    Engine, EngineState, EngineStateFile, EngineDelta, NativeEngine,
             EngineData, EngineHolder
  input/     FlickGesture, TwoFingerGesture, TwoFingerTracker, PunctuationCycle,
             Accents, SwipeTrace, ImeTextMirror, ClipboardWatcher
  panels/    PanelHost, PanelMode, PanelColors, PanelTouchState,
             EmojiPanel, EmojiQuery, EmojiPanelRenderer, ClipboardPanel,
             ClipboardPanelState, QuickActionsPanel, EmojiCatalog
  logging/   DebugLog, DebugLogConfig, LogSink, LogcatSink,
             DebugLogFileSink, LogFormatter, LogEvent, LogLevel,
             DebugMetrics, DebugLogExportCopier, DebugLogExport
  settings/  SettingsScreenBuilder, SettingsFilter, QuickActionsDialog,
             QuickActionsPrefs, HapticSettings
  theme/     ThemeRoles
  ui/        KeyboardView, KeyboardRenderer, KeyboardTouchRouter,
             KeyboardCanvas, KeyPainter, CandidateStrip, KeyFeedback,
             KeyboardFeedback, KeyboardAccessibility, KeyboardGeometry, KeyboardSize,
             KeyHit, KeyProximityGrid, KeyHitCache,
             TapRules, HoldPanelLayout, SlideModifier, SideDeleteGesture,
             EdgeToEdge, ImeWindowChrome, UiDialogs, DialogChrome,
             ThemePickerDialog, EmojiDialog, ClipboardDialog, EditorDialog,
             LauncherDialog, CandidatePopoverDialog, DictionaryDialogs,
             SystemClipboard
  DebugActivity.java (src/debug)
```

## Тесты и проверка

- Blood: `blood check`, `blood test`, `blood lint`; 147 тестов в workspace.
  В CI `blood test` пишется в лог, `tools/ci/blood_report.py` строит summary и
  валит zero-test/failed.
- Host CLI: `tools/smoke_cli.py ./build/betterkb` проверяет словарь, предикты,
  автокоррекцию, свайпы, emoji, раскладки и ошибки.
- Android JUnit: `logging/LogFormatterTest`, `logging/DebugLogFileSinkTest`,
  `logging/DebugLogTest`, `logging/DebugMetricsTest`,
  `logging/DebugLogExportCopierTest`, `logging/DebugLogQueueTest`,
  `engine/EngineDeltaTest`, `engine/EngineDataTest`,
  `engine/EngineStateFileTest`, `engine/FastStateDeltaParserTest`,
  `engine/EngineLifecycleTest` (instrumentation),
  `input/FlickGestureTest`, `input/TwoFingerGestureTest`,
  `input/TwoFingerTrackerTest`, `input/PunctuationCycleTest`,
  `input/SwipeTraceTest`, `ui/KeyboardGeometryTest` (EN/RU/Symbols/Numbers/
  NumberPad widths, portrait/landscape, all size presets, one-handed dock),
  `ui/KeyboardSizeTest`, `ui/KeyFeedbackTest`, `panels/ClipboardPanelStateTest`,
  `theme/ThemeRolesTest`, `settings/HapticSettingsTest`,
  `settings/SettingsFilterTest`, `settings/QuickActionsPrefsTest`
  (`./gradlew --no-daemon testDebugUnitTest`).
- Устройство/эмулятор: `tools/android_e2e.py --serial <id> --scenario all --out
  artifacts`; `--self-test` проверяет парсинг без устройства. Для UI-сценариев
  нужен debug APK с `DebugActivity`.
- CI: `.github/workflows/ci.yml` (jobs `check`, `android`, `gate`; `android`
  собирает debug/release APK и гоняет JUnit). `.github/workflows/android-e2e.yml`
  запускает ручные e2e-сценарии на self-hosted arm64-раннере.
