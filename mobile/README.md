# betterkb для Android

Мобильное приложение (Android APK) с движком betterkb на Blood:

- **IME-клавиатура** `ru.betterkb.mobile/.BetterKbService` для любого поля
  ввода (RU/EN, раскладки, жесты, кандидаты, next-word, свайп-набор, темы).
- **Настройки** `SettingsActivity`: нативный Material3-экран Final с тремя
  карточками на главной («Как выглядит», «Как печатает», «Звук и вибрация»),
  поиском, живым превью, тюнингом, словарём, быстрыми действиями,
  локализованными лицензиями и переключением темы. Единственный экран release
  APK и точка входа лаунчера; движок грузится асинхронно.
- **Отладка** `DebugActivity`: debug-only экран с inline `KeyboardView` для
  `tools/android_e2e.py`. В release APK его нет.

Скриншоты: [клавиатура RU AMOLED и подсказки](../docs/screenshots/keyboard-ru-amoled.png),
[светлая тема](../docs/screenshots/keyboard-light.png),
[сетка тем](../docs/screenshots/themes-grid.png),
[обратная связь после свайпа вверх](../docs/screenshots/keyboard-reverted-feedback.png),
[настройки](../docs/screenshots/settings-top.png).

## Готовые APK

Собираются в `build/`:

| Файл | Назначение | Подпись |
|---|---|---|
| `build/betterkb-mobile-release.apk` | release-сборка, устанавливается напрямую | dev-ключ `betterkb-dev.keystore` |
| `build/betterkb-mobile-debug.apk` | debug-сборка, `android:debuggable`, содержит `DebugActivity` | dev-ключ |

APK содержит только `arm64-v8a`, потому что Blood собирает цель
`android-arm64`. Минимальная версия Android 9 (API 28).

```powershell
adb install -r build\betterkb-mobile-release.apk
```

1. Открыть **betterkb**. В категории «Клавиатура» нажать «Включить
   клавиатуру» и включить **betterkb (RU/EN)** в системных настройках.
2. Нажать «Выбрать клавиатуру» и выбрать **betterkb (RU/EN)**.
3. В любом приложении тапнуть в поле ввода: появится клавиатура betterkb.

То же через adb:

```powershell
adb shell ime enable ru.betterkb.mobile/.BetterKbService
adb shell ime set ru.betterkb.mobile/.BetterKbService
```

Пошаговая инструкция, отладка через adb и ограничения в
[docs/android.md](../docs/android.md), частые ошибки в
[docs/troubleshooting.md](../docs/troubleshooting.md).

## Что работает

- Раскладки RU (33 буквы, включая `ё`) и EN QWERTY; порядок RU-раскладки из
  `arrange_ru` в `pkg/kb/layout/layout.blood`; фонетическая русская раскладка.
- Набор, авто-заглавные в начале фразы, `⇧`/капс, автокоррекция при пробеле
  и знаке, подсказки текущего слова и эмодзи. Настройка `Свайп-набор слов`
  включает и выключает свайп-ввод.
- Строка кандидатов: тап заменяет слово, долгое нажатие забывает слово,
  кнопка `РУ`/`EN` слева переключает язык и раскладку. Появление кандидатов
  анимируется коротким fade-in.
- Следующее слово: публичные Q6-модели (`q6_ru.bin`, `q6_en.bin`) и
  частотные словари из публичного пака; опциональные файлы грузятся лениво, при
  отсутствии движок безопасно откатывается на изученные пары/n-граммы.
- Свайп-набор: провести пальцем по буквам слова; кандидаты ранжируются
  движком (`kb.swipe` / `swipe_rank`). Свайп по пробелу влево/вправо
  переключает язык; свайп по буквам влево удаляет слово, вправо ставит
  пробел/`. ` (обрабатывается `kb.keyboard.swipe_points`).
- Вертикальные флики:
  - быстрый флик по букве или строке кандидатов вверх/вниз листает кандидатов
    текущего слова;
  - флик по точке листает знак на клавише (`. , ? ! : ; - — … " ' ( )`) до
    тапа; после двойного пробела или smart-space флик по букве или строке
    кандидатов листает конечный знак препинания в тексте;
  - после пробела флик листает кандидатов предыдущего слова;
  - свайп вверх после автокоррекции сначала возвращает набранное слово
    («Отменено»), затем переключает словарную запись текущего или выбранного
    кандидата («Выучено», «Забыто», «Уже в словаре»); базовые слова вне цепочки
    отката не меняются.
- Двухпальцевые жесты: короткий тап переключает буквы/символы, флик вверх
  переключает Shift, удержанный вверх — Caps Lock, флик вниз скрывает
  клавиатуру.
- Настройка вида: маршрут `APPEARANCE` внутри `SettingsActivity` открывается из
  «Вид → Настройка вида»; быстрое действие «Темы» открывает встроенную панель
  выбора темы над клавиатурой (все темы движка и системная, превью, галочка
  текущей, прокрутка, Close и тап-применение без открытия настроек). Внутри
  «Настройки вида» живое интерактивное превью клавиатуры
  (можно печатать), полноэкранный предпросмотр, 16 открытых/оригинальных
  тем + системная, открытые шрифты Manrope/Roboto/Fira Sans/Montserrat/Oswald,
  стиль иконок «Контурные/Залитые», размер `XXS..XXL`, размер текста,
  подсказки/прозрачность/boxed-клавиши; изменения применяются и сохраняются
  сразу.
- Настройки `SettingsActivity` (тонкий хост + feature-модули `settings/{core,theme,ui,home,tuning,appearance,sound,language,gestures,dictionary,quick,info,developer}`, карта и паттерны в [docs/settings-frontend-architecture.md](../docs/settings-frontend-architecture.md)): главная с поиском и тремя карточками
  «Как выглядит», «Как печатает», «Звук и вибрация»; ниже — язык и раскладка,
  словарь, жесты, быстрые действия, справка и «О приложении». Внутри —
  «Настройка вида» с живым превью, пресеты «Строгий/Сбалансированный/Расслабленный»
  и сброс через `Engine.applyTuningPreset`/`Engine.resetTuning`
  ([docs/tuning.md](../docs/tuning.md)), тюнер, словарь, звук и тест
  AudioTrack/вибрации, а также «Лицензии и данные» с публичным паком,
  Q6/Tatoeba attribution, морфологией, темами, шрифтами, иконками и полными
  текстами лицензий. Ключ `clipboard_suggestions` оставлен для совместимости
  состояния, но переключателя в UI и потребителя в движке нет.
- Debug-функции настроек: профиль данных `public ↔ private` и отправка
  диагностических логов с редактированием текста и опциональным шифрованием
  паролем доступны только при `BuildConfig.DEBUG` (см.
  [docs/logging.md](../docs/logging.md) и
  [docs/android-public-data.md](../docs/android-public-data.md)); release
  всегда использует public и не показывает developer-раздел.
- Словарь: производительный список с поиском и вкладками «Мои / Блок / Выуч.»,
  добавление, удаление, блокировка и разблокировка, «Забыть всё» и
  экспорт/импорт JSON/TXT.
- Звук и тактильная отдача: включение звука и вибрации, громкость 0–100%,
  проверка через AudioTrack/ToneGenerator и VibratorManager.
- Доступность: `KeyboardView` публикует сводку клавиатуры и объявляет клавиши,
  кандидатов и предложение исправления при touch exploration.
- Движок и UI работают в одном APK: Java-слой рисует клавиатуру, настройки и
  диалоги, пересылает действия и текст; логика ввода в Blood.

## Архитектура

```text
app/betterkb-mobile/ffi/           C ABI движка (@export bkb_*), json/ и mobile.blood
        │  blood build --emit cdylib --target android-arm64
        ▼
libbetterkb_core.so                движок + kb.*, data читается из filesDir
        ▲
libbetterkb_jni.so                 JNI-мост (mobile/android/.../jni/betterkb_jni.c)
        ▲
Java-слой (mobile/android/app/src/main/java/ru/betterkb/mobile):
  BetterKbService  InputMethodService; делегирует ImeTextMirror, ClipboardWatcher, ImeWindowChrome
  SettingsActivity тонкий хост Material3-настроек Final; точка входа launcher и IME
  settings/        core/theme/ui/home/tuning/appearance/sound/language/gestures/
                   dictionary/quick/info/developer: контроллеры, порты, палитра,
                   UI-фабрики, чистые модели и тесты
  DebugActivity    debug-only экран для e2e (src/debug, в release отсутствует)
  engine/          Engine, EngineState, EngineStateFile, EngineDelta, NativeEngine,
                   EngineData, EngineHolder (ленивый старт и trim в фоне)
  input/           FlickGesture, TwoFingerGesture, TwoFingerTracker, PunctuationCycle,
                   Accents, SwipeTrace, ImeTextMirror, ClipboardWatcher
  panels/          EmojiPanel, EmojiQuery, EmojiPanelRenderer, ClipboardPanel,
                   ClipboardPanelState, EditorPanel, EditorPanelLayout,
                   SnippetsPanel, SnippetsModel, ThemePickerPanel,
                   QuickActionsPanel, QuickActionsLayout, EmojiCatalog,
                   PanelHost, PanelMode, PanelColors, PanelTouchState
  logging/         DebugLog, DebugLogConfig, LogSink, LogcatSink,
                   DebugLogFileSink, LogFormatter, LogEvent, LogLevel,
                   DebugMetrics, DebugLogExportCopier, DebugLogExport
  settings/        QuickActionsPrefs, HapticSettings, LicenseCatalog,
                   TuningSettings, TuningCatalog, AutocorrectFeatureSettings,
                   FeaturePolicy + feature-модули core/theme/ui/home/tuning/
                   appearance/sound/language/gestures/dictionary/quick/info/developer
  theme/           ThemeRoles, ThemeResolver, ThemePickerModel, ThemeCycle
  ui/              KeyboardView, KeyboardRenderer, KeyboardTouchRouter,
                   KeyboardCanvas, KeyPainter, CandidateStrip,
                   CandidateStripVisibility, StripTransition, KeyboardFeedback,
                   KeyboardAccessibility, KeyboardGeometry, KeyboardSize,
                   TapRules, HoldPanelLayout, SlideModifier, SideDeleteGesture,
                   EdgeToEdge, ImeWindowChrome, UiDialogs и диалоги (темы,
                   эмодзи, буфер, лаунчер, попап кандидатов, словарь)
```

ABI (`app/betterkb-mobile`) экспортирует `bkb_open`, `bkb_close`, `bkb_state`,
`bkb_fast_state`, `bkb_fast_delta`, `bkb_layout`, `bkb_tap`, `bkb_tap_at`,
`bkb_tap_deferred`, `bkb_swipe`, `bkb_choose`, `bkb_choose_text`, `bkb_cycle`,
`bkb_toggle_word`, `bkb_toggle_current_word`, `bkb_toggle_candidate_word`,
`bkb_revert`, `bkb_accept_context_fix`, `bkb_set_lang`, `bkb_toggle_lang`,
`bkb_set_text`, `bkb_set_text_deferred`, `bkb_set_shift`, `bkb_set_theme`,
`bkb_export_state`, `bkb_import_state`, `bkb_trim_memory`, `bkb_set_log`,
`bkb_log_pending`, `bkb_log_drain` и остальные
`bkb_*` для редактора, буфера, словаря, эмодзи, лаунчера и расширений.
Состояние и раскладка передаются как JSON в буфер; быстрый путь тапа получает
`bkb_fast_delta` с префиксной дельтой текста от прошлого снимка UI. Handle
движка живёт через `std.hot.box_*`, поток JNI регистрируется через
`blood_thread_enter()`.

Данные движка при сборке копируются Gradle-задачами `syncEngineAssets` и
`syncLicenseAssets`: только публичный пак `data/public/` и `data/public/q6/`
(`ru_frequency.txt`, `en_frequency.txt`, `emojis.json`, `emoji_keywords.tsv`,
`emoji_rules.tsv`, `accents.tsv`, `extensions.tsv`, `languages.tsv`,
`lang_packs.txt`, `ru_engine_junk.txt`, `q6_ru.bin`, `q6_en.bin`), открытая
морфология `data/open_morphology/`, открытые темы/шрифты (`themes.tsv`,
`chameleon.tsv`, `fonts/*`) и лицензии в `assets/licenses/`.
`generateEngineDataManifest` создаёт `assets/data/engine_manifest.tsv` с
группами, размерами и SHA-256. `EngineData` при старте распаковывает в
`filesDir/engine-data` только `core`, `morphology`, словарь активного языка и
Q6 при включённой `context_model`; `emoji_keywords.tsv` догружается при
первом поиске эмодзи, а недостающие словарь/Q6 копируются перед сменой языка
или включением `context_model`. Маркер `.staged` хранит per-file хеши, поэтому
обновление APK перезаписывает только изменённые файлы и не удаляет остальные;
запись атомарная через временный файл. `emojis.json`, `accents.tsv` и
`fonts/*` читаются Java-слоем из активного профиля. Внешний локальный каталог
данных debug-профиля `private` в APK не попадает и публичную распаковку не
вызывает.

## Сборка

Требования:

- Blood 0.0.30 (`blood` в PATH), закреплён в CI;
- Android SDK с `platforms/android-36` и `build-tools` (проверено на 36.0.0);
- Android NDK 27.1.12297006 (API 28+, Clang);
- JDK 17+ (`JAVA_HOME`, проверено на Temurin 21).

`ANDROID_HOME` / `ANDROID_NDK_HOME` можно не задавать: скрипт сам найдёт SDK
(`D:\Programs\Android\Sdk` или `%LOCALAPPDATA%\Android\Sdk`) и последний NDK.

```powershell
pwsh -File mobile\build.ps1            # debug APK  -> build/betterkb-mobile-debug.apk
pwsh -File mobile\build.ps1 -Release   # release APK -> build/betterkb-mobile-release.apk
```

На Linux/macOS то же самое делает `mobile/build.sh`:

```bash
bash mobile/build.sh --debug
bash mobile/build.sh --release
bash mobile/build.sh --all
```

Шаги скрипта: сборка `libbetterkb_core.so` (`blood build --emit cdylib
--target android-arm64` с `BLOOD_CC` = NDK clang), компиляция
`libbetterkb_jni.so` (`aarch64-linux-android28-clang`, линковка с
`libbetterkb_core` и `-llog`), затем `gradlew assembleDebug|assembleRelease`.
JNI-обёртка собирается с `jni.h` из sysroot NDK (не из JDK).

Подробное руководство по сборке (переменные окружения, ручная сборка,
подпись своим ключом, очистка) в [docs/build.md](../docs/build.md).

## Проверка

- `blood test`: тесты workspace, включая `betterkb_mobile` (handle движка,
  tap, `set_text`, смена языка и темы, ошибочный путь данных, `bkb_fast_delta`,
  `bkb_toggle_*`, ленивая загрузка словаря/next-word модели/emoji-индекса и
  перезагрузка после `bkb_trim_memory`). CI использует закреплённый Blood
  0.0.30.
- `blood check` и `blood lint`; `blood test` в CI разбирает
  `tools/ci/blood_report.py` и падает на нуле тестов или ошибках.
- Android JUnit (`./gradlew --no-daemon testDebugUnitTest`):
  `logging/LogFormatterTest`, `logging/DebugLogFileSinkTest`,
  `logging/DebugLogTest`, `logging/DebugMetricsTest`,
  `logging/DebugLogExportCopierTest`, `logging/DebugLogQueueTest`,
  `EngineDeltaTest`, `EngineDataTest`, `EngineDataStagingTest` (manifest
  groups, active language only, Q6 on context toggle/language switch, lazy
  emoji, incremental update/per-file skip, corrupt/partial recovery, debug
  fields/metrics), `DataProfileTest`, `assets/StagedAssetsTest` (public
  staging, no non-public assets, generated engine manifest, license catalog),
  `EngineStateFileTest`, `FastStateDeltaParserTest`, `FlickGestureTest`,
  `TwoFingerGestureTest`, `TwoFingerTrackerTest`, `PunctuationCycleTest`,
  `SwipeTraceTest`, `KeyboardGeometryTest`, `KeyboardSizeTest`,
  `ThemeRolesTest`, `ThemeCycleTest`, `ThemePickerModelTest`,
  `HapticSettingsTest`, `QuickActionsPrefsTest`.
  Instrumentation `EngineLifecycleTest` проверяет ленивую смену языка,
  `trimMemory` и явную ошибку загрузки; `EngineBridgeBenchTest` содержит
  сценарий `engine_cold_open_ru`.
- `python3 tools/android_e2e.py --self-test` проверяет парсинг раскладки,
  геометрии, uiautomator и IME-вывода без устройства.
- Debug-логи на устройстве (`files/logs/betterkb-perf-YYYY-MM-DD.log`)
  забираются `python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs`;
  без `run-as` помогает debug-broadcast экспорт в external files dir, разбор —
  Blood-команда `./build/betterkb analyze-logs <file|dir>` (human/JSON,
  фильтры и секции); формат, ротация, метрики и экспорт в
  [docs/logging.md](../docs/logging.md).
- `python3 tools/phone_e2e.py --serial <id> --scenario all` запускает
  `android_e2e.py` на телефоне с бэкапом `betterkb_ui.xml` и `state.txt` и
  восстановлением в `finally`; `--self-test` офлайн. Матрица покрытия:
  [docs/testing-matrix.md](../docs/testing-matrix.md).
- Сценарии `tools/android_e2e.py`: `start`, `type`, `swipe`, `delete`,
  `settings`, `hold`, `actions`, `launcher`, `ime` (или `all`). `launcher`
  проверяет, что лаунчер открывает `SettingsActivity`; `ime` включает
  `BetterKbService` на реальном arm64-устройстве или эмуляторе, открывает
  поле проверки ввода на главной настроек и печатает `привет`; `actions`
  проверяет, что быстрое действие «Темы» открывает встроенный выбор темы и
  применяет/закрывает его через debug-события `theme.picker.*`.
- `python3 tools/bench_engine.py --self-test` и
  `python3 tools/ci/bench_gate.py --self-test` проверяют бенчмарк-обвязку;
  подробности в [docs/benchmarks.md](../docs/benchmarks.md).
- APK (release и debug) ранее проверялся в TinyDroid v0.11.4 (Android 11,
  ARM64-трансляция, 720×1280): отрисовка, тапы, подсказки, next-word, RU/EN,
  свайп-набор, темы. Чистый прогон `--scenario all` на debug APK проходил
  сценарии `DebugActivity`; про актуальные прогоны см.
  [docs/testing-report.md](../docs/testing-report.md).

**Ограничение проверки IME:** TinyDroid предоставляет только собственную
`tinydroid/.Ime` и не даёт включить сторонний `InputMethodService`, поэтому
системная активация `BetterKbService` в нём не проверяется. Для сценария `ime`
нужен реальный arm64-девайс или эмулятор с полноценными настройками IME.
На TinyDroid `--scenario all` помечает `ime` как `SKIP`, а явный
`--scenario ime` завершается ошибкой, потому что запрошенная проверка не
выполнилась.

## Известные ограничения

- Только `arm64-v8a`: Blood собирает цель `android-arm64`, x86/x86_64
  библиотек в APK нет.
- Клавиатура не показывает встроенную панель эмодзи/настроек Android;
  эмодзи, темы, буфер, редактор, лаунчер, словарь и настройки открываются
  диалогами и экраном betterkb.
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  а изменения движка применяются к `InputConnection` через
  `deleteSurroundingText` + `commitText`. Текст после курсора не затрагивается.
- Слова с `ё` и автозамена работают по данным движка; облачные функции,
  магазин тем/расширений, реклама и аналитика отсутствуют. Material You
  (динамические цвета ОС) не портирован.
- Release APK не содержит `DebugActivity`; инструменту `tools/android_e2e.py`
  нужен debug APK.
