# Android-слой: карта кода

## Поток данных

```text
data/public + data/public/q6 + data/open_morphology + open themes/fonts
        │  Gradle syncEngineAssets / syncLicenseAssets / generateEngineDataManifest
        ▼
assets/data + assets/data/engine_manifest.tsv + assets/licenses
        │
        ▼
EngineData.ensureForStartup/ensureForStartupQ6/ensureForLanguage/ensureForEmoji ──► filesDir/engine-data
        │                                                   (фоновый поток betterkb-init)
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
- **`betterkb-init`**: `EngineHolder.prewarm()` запускает предзагрузку
  native-библиотеки (`NativeEngine.prepare()`), читает подсказки из
  `state.txt` (`language`, `context_model`), затем
  `EngineData.ensureForStartup()` распаковывает только базовые группы
  публичных данных (core, morphology, словарь активного языка и сохранённого
  языка состояния), создаёт `Engine` и грузит движок через
  `bkb_open`/`load_lazy_timed` без Q6. После стартовых настроек `Engine`
  ставит фоновую задачу `startup_q6`: она копирует Q6 активного языка
  (`EngineData.ensureForStartupQ6`) и вызывает `bkb_ensure_q6`; генерация
  сбрасывает устаревшую задачу при смене языка. Приватный debug-профиль не
  распаковывает публичные данные. `SettingsActivity` и IME не ждут загрузку и
  не вызывают `EngineData` на main, а получают движок через `whenReady()` (на
  время загрузки показывается заглушка). Восстановленный fragment настроек не
  блокирует `EngineHolder.get`, а догружает экран после `bindEngine`. Метрики
  `engine.cold_data_ms`/`engine.cold_open_ms`/`engine.cold_profile_ms`/
  `engine.cold_hints_ms`/`engine.cold_stage_ms`/`engine.cold_engine_ms`,
  строка `EngineHolder open ..ms data=..ms profile=.. profile_ms=.. hints_ms=..
  stage_ms=.. engine_ms=..`. Миграция авто-капса по умолчанию
  (`autoCapsBox=false`) сохраняется синхронно.
- **Ленивая распаковка данных**: `generateEngineDataManifest` пишет
  `assets/data/engine_manifest.tsv` с группами `core`, `morphology`,
  `dict_ru`, `dict_en`, `q6_ru`, `q6_en`, `emoji`, размерами и SHA-256.
  Установленный `filesDir/engine-data/.staged` хранит версию и маркеры
  файлов; при обновлении совпадающие файлы не перезаписываются, отсутствующие
  или изменённые копируются через временный файл и атомарный rename с
  проверкой размера и SHA-256, устаревшие имена удаляются, повреждённый маркер
  восстанавливается сверкой хешей. При старте Q6 не входит в базовую
  распаковку: фоновая задача `startup_q6` копирует и загружает модель
  активного языка после открытия handle. `Engine.setLanguage`/`toggleLanguage`
  заранее догружают словарь целевого языка и Q6 при включённой
  `context_model`; включение `context_model` догружает Q6 и пересоздаёт
  нативный handle с переносом состояния и синхронной загрузкой Q6, чтобы
  модель работала без перезапуска; `Engine.emojiSearch` догружает
  `emoji_keywords.tsv` при первом поиске. События
  `ev=data.stage`/`ev=data.stage_failed` (поля `manifest_ms`, `state_ms`,
  `copy_ms`, `marker_ms`) и метрики `data.stage.*` описаны в
  [android-public-data.md](android-public-data.md).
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
- **Ленивые ресурсы и память**: `load_lazy`/`load_lazy_timed` не парсит
  словарь/модель неактивного языка, Q6 и emoji-индекс; `bkb_ensure_q6`
  загружает Q6 активного языка по требованию, `bkb_set_lang`/`bkb_toggle_lang`
  синхронно вызывают `switch_language` (при ошибке возвращают 0 и оставляют
  язык прежним; после успешного переключения прежний словарь, next-word и Q6
  выгружаются сразу), `bkb_emoji_search` догружает emoji-индекс.
  `bkb_trim_memory` выгружает неактивные словарь/модель, emoji-индекс и кэш тем
  Java и возвращает освобождённые native-страницы ОС через
  `mallopt(M_PURGE, 0)`; то же делается при `bkb_close`. Активный язык,
  user-слова, выученные пары и `state.txt` сохраняются. Модель памяти и оценки:
  [memory-architecture.md](memory-architecture.md).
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
  `CandidateStrip` плавно кроссфейдит смену кандидатов/context-fix за 120 мс с
  ease-out. Пустая строка кандидатов сворачивается по
  `CandidateStripVisibility`/`StripTransition`: высота окна IME уменьшается на
  30 dp без изменения масштаба клавиш. Показ расширяет окно сразу, скрытие ждёт
  fade-out и затем схлопывает высоту; содержимое строки анимируется per-frame
  по ease-out кривой с настраиваемыми в «Продвинутых настройках вида»
  длительностью (60–400 мс, по умолчанию 200 мс), сдвигом (0–12 dp, по
  умолчанию 6 dp) и силой сглаживания (0–100%, по умолчанию 65%). Быстрая
  смена show→hide продолжает переход с текущей видимости без скачка, а смена
  настроек на лету перезапускает сегмент с того же значения. Покадровая
  анимация системного resize окна IME не используется: платформа меняет высоту
  окна мгновенно, а интерполируется только содержимое внутри полосы (с
  clipRect по высоте строки). `StripEasing`/`StripMotionSettings` и чистая
  геометрия вынесены в `input/`, `theme/`, `ui/`, `settings/` с JUnit-тестами.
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
  `DebugMetrics` копит ограниченные счётчики/гистограммы; стартовая
  телеметрия включает `engine init native=..ms state=..ms refresh=..ms
  lib=..ms lib_wait=..ms`, фоновый `engine q6 load active=.. ms=.. result=..`,
  `engine trim active=.. ms=..` и core-событие `src=engine ev=init.open` с
  фазами `load_lazy_timed` (`load_us`, `dict_us`, `next_us`, `config_us`,
  `layout_us`, `morph_us`, `q6_us`, `switch_us`, `dict_gate`, `pack_status`,
  `dict_pack_bytes`, `dict_words`, `q6_deferred=true`). debug-only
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
| Панели эмодзи, буфера, редактора, сниппетов и выбора темы | `panels/EmojiPanel.java`, `panels/ClipboardPanel.java`, `panels/ClipboardPanelState.java`, `panels/EditorPanel.java`, `panels/EditorPanelLayout.java`, `panels/QuickActionsPanel.java`, `panels/QuickActionsLayout.java`, `panels/SnippetsPanel.java`, `panels/SnippetsModel.java`, `panels/ThemePickerPanel.java`, `theme/ThemePickerModel.java` |
| Настройки | `SettingsActivity.java` (тонкий хост), `settings/core/*`, `settings/theme/*`, `settings/ui/*`, `settings/{home,tuning,appearance,sound,language,gestures,dictionary,quick,info,developer}/*`, `settings/TuningSettings.java`, `pkg/kb/config/settings.blood` |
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
  бары, inset навигации, прозрачный фон one-handed). `onCreateInputView()`
  переиспользует один `KeyboardView`, но перед возвратом снимает его со
  старого родителя через `ImeInputViewAttachment`; `setInputView()` повторяет
  detach перед `super`, а `onDestroy()` снимает view перед `release()`. Это
  закрывает `IllegalStateException: The specified child already has a parent`
  при повторном `setInputView` на MIUI/Android. `KeyboardView` хранит
  поколение привязки движка, поэтому поздний `EngineHolder.whenReady` после
  `release()` не привязывается к view; `notifyProfileChanged()` склеивает
  несколько main-thread release/start в один запуск. `InputFieldSession`
  отличает новое поле по `onStartInput(restarting=false)` от повторного
  показа и перезапуска того же поля; новое поле передаёт `new_field=true` в
  `KeyboardView.setInput`/`Engine.setInput`, и `kb.keyboard.set_input_for_field`
  сбрасывает временную раскладку символов/цифр на буквы (для числового класса
  оставляет number pad), тогда как текущее поле сохраняет выбранный режим.
  События: `betterkb.session: ime.input_view ...`, `ime.profile_reload ...`,
  `ime.start_input ... new_field=... mode_before=...`, метрики
  `ime.input_view.*`/`ime.profile_reload*`/`ime.start_input.*`, подробности в
  [logging.md](logging.md).
- **`SettingsActivity.java`** — тонкий хост-адаптер `SettingsHost`: жизненный
  цикл Activity, асинхронная загрузка/перепривязка движка, навигация и
  оркестрация `SettingsRenderer`. Экраны и поведение разбиты по feature-пакетам
  `settings/{core,theme,ui,home,tuning,appearance,sound,language,gestures,dictionary,quick,info,developer}`;
  порты `EngineGateway`/`PrefsGateway`/`ImeGateway`/`AudioGateway`/`LogShareGateway`
  изолируют платформу. Developer-раздел, профиль данных, feature flags и
  отправка логов включаются только при `BuildConfig.DEBUG`; release-код
  остаётся без логов и share. Подробная карта модулей, паттерны, метрики
  до/после и observability: [settings-frontend-architecture.md](settings-frontend-architecture.md).
- **`DebugActivity.java`** (`src/debug`) — отладочная площадка с inline
  `KeyboardView` для `tools/android_e2e.py`; в release APK не входит.
- **`engine/`** — `Engine` (команды и фоновые воркеры), `EngineState`
  (разбор JSON состояния и раскладки), `EngineStateFile` (чтение и атомарная
  запись `state.txt`), `EngineDelta` (чистая текстовая дельта), `NativeEngine`
  (JNI, `synchronized`), `EngineData`/`EngineDataManifest` (ленивая
  распаковка данных по группам манифеста), `EngineHolder`
  (процессный singleton, `prewarm`/`whenReady`).
- **`ui/`** — `KeyboardView` (жизненный цикл view и делегирование),
  `KeyboardRenderer` (отрисовка сцены, фон, dock, trace, панель feedback),
  `KeyboardCanvas` (кисти, шрифты, кэш темы и градиента), `KeyPainter`
  (клавиши, превью, панель акцентов), `KeySurfaceStyle` (стиль поверхности
  клавиши), `KeyLabelLayout` (оптическое центрирование подписей),
  `KeyHints` (подписи подсказок на клавишах), `CandidateStrip` (3 слота,
  context-fix, анимация), `CandidateStripVisibility`/`StripTransition`/
  `StripEasing` (чистое решение высоты, кривой и состояния fade/slide строки
  кандидатов), `KeyboardTouchRouter` (тапы, свайпы, флики,
  two-finger, side-delete, hold-панель), `TapRules`, `KeyHit`,
  `KeyProximityGrid` (сетка 32×16, до 16 клавиш на ячейку), `KeyHitCache`
  (кэш по раскладке, размеру и режиму), `HoldPanelLayout`, `SlideModifier`,
  `SideDeleteGesture` (чистые правила жестов), `KeyFeedback` (чистая
  классификация звука по типу клавиши), `KeyboardFeedback`
  (звук/вибрация/тики), `KeyboardAccessibility` (сводка и объявления),
  `KeyboardGeometry` (включая чистые `contentWidth`/`contentLeft` для
  one-handed dock), `KeyboardSize`, `EdgeToEdge`, `ImeWindowChrome`. Диалоги
  разбиты на `UiDialogs` (фасад), `DialogChrome`, `ThemePickerDialog`,
  `EmojiDialog`, `ClipboardDialog`, `LauncherDialog`,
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
  (карточки, pin, свайп-удаление, footer-подсказка и ellipsis текста),
  `ClipboardPanelState` (чистое отображение заголовков карточек, hit-классификация,
  footer/ellipsis-геометрия и подсчёт закреплённых), `EditorPanel` (встроенная
  панель редактора вместо диалога), `EditorPanelLayout` (чистые группы, геометрия
  и hit-тестинг действий), `SnippetsPanel` (черновая панель закреплённых
  сниппетов), `SnippetsModel` (чистый фильтр закреплённых записей и ограничение
  заголовка), `ThemePickerPanel` (панель выбора темы в две колонки),
  `ThemePickerModel` (чистый порядок тем, выбранная тема, разрешение System и
  превью), `QuickActionsPanel` (hold-and-slide меню), `QuickActionsLayout`
  (чистое вертикальное центрирование иконок и подписей), `EmojiCatalog`.
- **`input/`** — `FlickGesture`, `TwoFingerGesture`, `TwoFingerTracker`,
  `PunctuationCycle`, `Accents`, `HoldOptions`, `SwipeTrace`,
  `ImeTextMirror`, `InputFieldSession`, `ClipboardWatcher`.
- **`theme/`** — `ThemeRoles` (семейства стилей, метрики, цвета, контраст),
  `ThemeResolver` (разрешение системной темы/дня-ночи), `ThemePickerModel`
  (порядок тем, выбор, превью), `ThemeCycle` (чистый выбор следующей темы для
  long-press переключения в debug-панели).
- **`settings/`** — общие модели и настройки (`QuickActionsPrefs`,
  `HapticSettings`, `StripMotionSettings`, `LicenseCatalog`, `TuningSettings`, `TuningCatalog`,
  `AutocorrectFeatureSettings`, `FeaturePolicy`) и frontend-модули:
  `core/` (навигация, порты, telemetry), `theme/` (палитра, тема),
  `ui/` (фабрики виджетов, базовый `SettingsFeature`, рендерер),
  `home/`, `tuning/`, `appearance/`, `sound/`, `language/`, `gestures/`,
  `dictionary/`, `quick/`, `info/`, `developer/` с контроллерами, адаптерами и
  чистыми правилами.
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
  SettingsActivity.java (тонкий Activity-хост)
  engine/    Engine, EngineState, EngineStateFile, EngineDelta, NativeEngine,
             EngineData, EngineDataManifest, EngineHolder
  input/     FlickGesture, TwoFingerGesture, TwoFingerTracker, PunctuationCycle,
             Accents, HoldOptions, SwipeTrace, ImeTextMirror, ClipboardWatcher
  panels/    PanelHost, PanelMode, PanelColors, PanelTouchState,
             EmojiPanel, EmojiQuery, EmojiPanelRenderer, ClipboardPanel,
             ClipboardPanelState, EditorPanel, EditorPanelLayout,
             SnippetsPanel, SnippetsModel, ThemePickerPanel,
             QuickActionsPanel, QuickActionsLayout, EmojiCatalog
  logging/   DebugLog, DebugLogConfig, LogSink, LogcatSink,
             DebugLogFileSink, LogFormatter, LogEvent, LogLevel,
             DebugMetrics, DebugLogExportCopier, DebugLogExport
  settings/  core/ theme/ ui/ home/ tuning/ appearance/ sound/ language/
             gestures/ dictionary/ quick/ info/ developer/;
             QuickActionsPrefs, HapticSettings, StripMotionSettings, LicenseCatalog,
             TuningSettings, TuningCatalog, AutocorrectFeatureSettings,
             FeaturePolicy
  theme/     ThemeRoles, ThemeResolver, ThemePickerModel, ThemeCycle
  ui/        KeyboardView, KeyboardRenderer, KeyboardTouchRouter,
             KeyboardCanvas, KeyPainter, KeySurfaceStyle, KeyLabelLayout,
             KeyHints, CandidateStrip, CandidateStripVisibility,
             StripTransition, StripEasing, KeyFeedback, KeyboardFeedback,
             KeyboardAccessibility, KeyboardGeometry, KeyboardSize,
             KeyHit, KeyProximityGrid, KeyHitCache,
             TapRules, HoldPanelLayout, SlideModifier, SideDeleteGesture,
             EdgeToEdge, ImeWindowChrome, UiDialogs, DialogChrome,
             ThemePickerDialog, EmojiDialog, ClipboardDialog,
             LauncherDialog, CandidatePopoverDialog, DictionaryDialogs,
             SystemClipboard
  DebugActivity.java (src/debug)
```

## Тесты и проверка

- Blood: `blood check`, `blood test`, `blood lint`. В CI `blood test` пишется
  в лог, `tools/ci/blood_report.py` строит summary и падает на нуле тестов или
  ошибках. Тесты ядра и C ABI лежат в `*_tests.blood` и `tests/`.
- Host CLI: `tools/smoke_cli.py ./build/betterkb` проверяет словарь,
  предикты, автокоррекцию, свайпы, emoji, раскладки, eval golden/report и
  логирование.
- Android JUnit: `./gradlew --no-daemon testDebugUnitTest` покрывает
  `logging/`, `engine/` (`EngineDelta`, `EngineData`, `EngineDataStagingTest`,
  `DataProfile`, `EngineStateFile`, `FastStateDeltaParser`,
  `SuggestionRefreshGate`, `CandidateRefreshPolicy`), `assets/StagedAssetsTest`,
  `input/` (жесты, свайп, след,
  punctuation, `HoldOptionsTest`), `ui/` (геометрия, размеры, шрифты,
  text size, hit testing, proximity grid, feedback, side delete, slide
  modifiers, `KeyHintsTest`, `KeyLabelLayoutTest`, `KeySurfaceStyleTest`),
  `panels/`,
  `theme/`, `settings/` (включая `SettingsNavigatorTest`,
  `SettingsTelemetryTest`, `ThemePaletteCacheTest`, `SettingsSearchIndexTest`,
  `DictionaryModelTest`, `QuickActionsModelTest`, `HomeReadinessTest`,
  `SearchMatcherTest`, `StringsParityTest`) и `FeaturePolicyTest`.
- Инструментальные тесты: `mobile/android/app/src/androidTest/` содержит
  `EngineLifecycleTest`, жесты two-finger, side swipe/dead zone,
  `MagicQuickActionsTest` и benchmark-классы. CI компилирует их задачей
  `:app:assembleDebugAndroidTest`.
- Устройство/эмулятор: `tools/android_e2e.py --serial <id> --scenario all --out
  artifacts`; `--self-test` проверяет парсинг без устройства. Для UI-сценариев
  нужен debug APK с `DebugActivity`.
- CI: `.github/workflows/ci.yml` (jobs `check`, `android`, `gate`; `android`
  собирает debug и release APK, проверяет публичные и license assets и
  запускает JUnit). `.github/workflows/evals.yml` — ручной workflow для
  report-only эвалов, replay и latency probe по `suite`.
  `.github/workflows/android-e2e.yml` запускает ручные
  Maestro-сценарии на `ubuntu-24.04` с API 35 x86_64 эмулятором и
  ARM-трансляцией; `.github/workflows/android-bench.yml` запускает
  instrumentation-бенчмарки на таком же эмуляторе.
