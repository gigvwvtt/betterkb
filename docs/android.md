# Android-приложение betterkb

Приложение это настоящая Android-клавиатура (IME) и экран настроек. Вся логика
ввода реализована Blood-движком (`libbetterkb_core.so`), Java-слой отвечает за
отрисовку, настройки, диалоги и обмен текстом с системой.

## Что внутри APK

- **IME-сервис** `ru.betterkb.mobile/.BetterKbService`: системная клавиатура
  для любого поля ввода (подтипы RU/EN, переключение языка, кандидаты,
  автокоррекция, свайп-набор, next-word, жесты, темы).
- **Настройки** `SettingsActivity`: Material3-экран с поиском и категориями
  «Клавиатура», «Проверка ввода», «Языки», «Вид», «Темы», «Жесты», «Набор»,
  «Словарь», «Звук», «Флаги функций». Единственный экран release APK и точка входа лаунчера.
  Движок загружается асинхронно, до готовности показывается заглушка.
- **Отладка** `DebugActivity`: собирается только в debug-варианте
  (`src/debug`) для `tools/android_e2e.py`; в release его нет.

## Debug-логи и диагностика

Debug-сборка пишет структурированный лог в `filesDir/logs/` и дублирует его в
logcat (`betterkb.perf`), release-сборка молчит и не создаёт файлов. Если
`run-as` недоступен (часть эмуляторов), debug-сборка умеет экспортировать
логи и метрики в `Android/data/ru.betterkb.mobile/files/debug-logs`:

```bash
adb shell am broadcast -a ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS -p ru.betterkb.mobile
adb pull /sdcard/Android/data/ru.betterkb.mobile/files/debug-logs betterkb-logs-export
python3 tools/analyze_debug_logs.py --input betterkb-logs-export
```

Приёмник экспорта есть только в debug-манифесте (`src/debug`). Полный формат
событий, метрик и анализатора описан в [logging.md](logging.md).

Скриншоты: [клавиатура RU AMOLED](screenshots/keyboard-ru-amoled.png),
[светлая тема](screenshots/keyboard-light.png),
[сетка тем](screenshots/themes-grid.png),
[отмена автокоррекции](screenshots/keyboard-reverted-feedback.png),
[настройки](screenshots/settings-top.png),
[жесты и набор](screenshots/settings-gestures.png).
Возможности и матрица покрытия в [../mobile/README.md](../mobile/README.md) и
[feature-matrix.md](feature-matrix.md), карта кода в
[android-architecture.md](android-architecture.md).

## Требования к устройству

- Android 9 (API 28) или новее.
- Архитектура **arm64-v8a** (ARM64). Blood собирает только цель
  `android-arm64`, поэтому в APK входят лишь библиотеки `arm64-v8a`;
  x86/x86_64-эмуляторы без ARM-трансляции не подойдут (установка завершится
  ошибкой `INSTALL_FAILED_NO_MATCHING_ABIS`).
- Для установки по USB нужны включённая отладка по USB и `adb`.

## Установка

Готовые APK лежат в `build/` (собираются по [build.md](build.md)):

| Файл | Описание |
|---|---|
| `build/betterkb-mobile-release.apk` | release-сборка, подписана dev-ключом `betterkb-dev.keystore`, устанавливается напрямую |
| `build/betterkb-mobile-debug.apk` | debug-сборка (`android:debuggable`), содержит `DebugActivity` |

```powershell
adb install -r build\betterkb-mobile-release.apk
# debug-вариант:
adb install -r build\betterkb-mobile-debug.apk
```

Без компьютера: скопируйте APK на устройство, откройте файл и разрешите
установку из неизвестного источника для файлового менеджера.

## Включение клавиатуры

### Через экран приложения

1. Запустите **betterkb**.
2. В категории «Клавиатура» нажмите **«Включить клавиатуру»**: откроются
   системные настройки «Экранная клавиатура / Способы ввода». Включите
   **betterkb (RU/EN)**.
3. Вернитесь в betterkb и нажмите **«Выбрать клавиатуру»**: выберите
   **betterkb (RU/EN)** в списке способов ввода.
4. Тапните в любое поле ввода: появится клавиатура betterkb.

### Через adb

```powershell
adb shell ime list -s
adb shell ime enable ru.betterkb.mobile/.BetterKbService
adb shell ime set ru.betterkb.mobile/.BetterKbService
# проверка:
adb shell settings get secure default_input_method
```

Вернуть системную клавиатуру:

```powershell
adb shell ime reset
```

## Использование

- **Раскладки**: RU ЙЦУКЕН (33 буквы, включая `ё`) и EN QWERTY; кнопка
  `РУ`/`EN` слева переключает язык и раскладку. В настройках есть
  фонетическая русская раскладка.
- **Набор**: буквы, `⇧`/капс, авто-заглавные в начале фразы, автокоррекция при
  пробеле/знаке препинания, подсказки текущего слова и эмодзи. Настройка
  «Свайп-набор слов» включает и выключает свайп-режим.
- **Кандидаты**: строка из трёх центрированных слотов (предыдущий, текущий и
  следующий кандидат); текущий выделен акцентным цветом, боковые приглушены.
  При наборе движок держит быстрый список (до 6 кандидатов), а полные 20
  досчитываются лениво при флике по строке/букве или открытии попапа долгим
  нажатием (`flag_candidate_popover`). Тап применяет кандидата, долгое нажатие
  забывает слово. При пустом поле строка пустая; подсказка из буфера в неё
  больше не попадает.
- **Свайп-набор**: проведите пальцем по буквам слова, движок ранжирует
  кандидатов. Свайп по пробелу влево или вправо переключает язык; свайп по
  буквам влево удаляет слово, вправо ставит пробел или `. `; удержание свайпа
  влево по буквам повторяет удаление.
- **Следующее слово**: RNW2 для RU (`ru_next_words.bin`) и `nwpv3.idx` для EN.
  При старте (`load_lazy`) читаются только словарь и next-word модель активного
  языка; неактивный словарь, вторая модель и emoji-индекс подгружаются
  синхронно при переключении/поиске эмодзи. Ошибка загрузки языка возвращает
  ошибку и не меняет активный язык. `trim_memory`/`onTrimMemory` выгружает
  неактивные словарь и модель, emoji-индекс и кэш истории, сохраняя
  пользовательские слова, выученные пары и `state.txt`; всё выгруженное
  перезагружается по требованию.
- **Вертикальные флики Fleksy**:
  - быстрый флик вверх/вниз по букве листает кандидатов текущего слова;
  - флик по точке листает знак на клавише (`. , ? ! : ; - — … " ' ( )`) до
    тапа; после двойного пробела или smart-space флик по букве или строке
    кандидатов листает конечный знак препинания в тексте;
  - флик после пробела листает кандидатов предыдущего слова;
  - свайп вверх после автокоррекции сначала возвращает набранное слово, затем
    переключает словарную запись текущего или выбранного кандидата
    (выучить/забыть/переучить). В строке кандидатов показывается подсказка
    «Отменено», «Выучено», «Забыто» или «Уже в словаре».
- **Двухпальцевые жесты**: короткий тап двумя пальцами переключает
  буквы/символы, флик вверх переключает Shift, удержанный вверх (от 450 мс)
  включает Caps Lock, флик вниз скрывает клавиатуру. При `flag_one_handed`
  флик влево/вправо прижимает клавиатуру к стороне; повторный флик в ту же
  сторону возвращает полную ширину, флик в другую сторону меняет сторону.
- **Пробел и знаки**: двойной пробел после слова или числа ставит точку
  (`word  ` → `word. `, настройка «Двойной пробел — точка», работает при
  включённой автокоррекции). «Двойной пробел продолжает добавлять знаки»
  повторяет тот же конечный знак (`word! ` → `word!! `). При активном выделении
  пробел сначала заменяет выделение, а не срабатывает как двойной. Smart-space
  ставит пробел после знака; пробел в режимах символов/цифр возвращает буквы.
- **Удаление**: `⌫`, долгое нажатие повторяет удаление.
- **Режимы**: `123`/символы/`ABC`, знаки препинания, Enter (вставка `\n`).
  Долгое нажатие буквы открывает панель акцентов, долгое нажатие точки
  открывает панель знаков препинания.
- **Темы**: кнопка темы в панели инструментов клавиатуры открывает сетку всех
  166 тем с превью и поиском. `ThemeRoles` учитывает стиль темы при отрисовке
  клавиш, подбирает читаемые fallback-цвета для прозрачных ролей (например,
  Chameleon), рисует контурные границы и тени по метрикам стиля, а превью в
  сетке и диалоги используют те же разрешённые фон, клавиши и контрастный
  текст. В настройках «Темы» есть список тем, в «Вид» — размеры клавиатуры
  `XXS XS S M M+ L XL XXL`, шрифт, рамки клавиш и надпись на пробеле.
- **Словарь**: в настройках категория «Словарь» показывает число
  пользовательских и заблокированных слов, открывает диалог «Словарь и
  экспорт/импорт» (JSON/TXT) и действия добавить, удалить, заблокировать,
  разблокировать.
- **Звук**: включение звука и вибрации, громкость звука клавиш 0–100%.
  Категории звуков соответствуют типу клавиши (буквы/модификаторы, пробел,
  удаление, ввод); при `flag_haptic_ticks` длительность вибрации из настроек
  масштабирует тики курсора, жестов и долгого нажатия.
- **Доступность**: `KeyboardView` публикует текстовую сводку (исправление и
  первые кандидаты) и объявляет клавиши, кандидатов и context-fix при touch
  exploration.
- **Magic-клавиша**: короткий тап переключает эмодзи-раскладку (сетка
  категорий и поиск по флагам `flag_emoji_search_split`/`flag_emoji_search_row`)
  и возвращает буквы. Удержание открывает временную полосу быстрых действий
  (`Clipboard`, `Editor`, `Launcher`, `Themes`, `Settings`); палец ведёт к
  иконке, отпускание запускает действие, отпускание на magic или мимо
  отменяет. Набор и порядок кнопок настраиваются в «Быстрые действия».
- **Буфер обмена**: quick action `Clipboard` открывает панель-карточки вместо
  диалога: `Paste from system`, `Clear`, текст, время, `📌`/Pin и свайп влево
  для удаления; тап вставляет запись и возвращает буквы. При `flag_clipboard_pro`
  кнопка Pin/Unpin показывает короткий отклик, закреплённые карточки остаются
  сверху с акцентной рамкой, а `Clear` и истечение 24 ч удаляют только
  незакреплённые записи (feedback сообщает, сколько закреплённых сохранено).
- **Инкогнито**: при `flag_incognito` включается неприметным чекбоксом в
  «Набор»; новые слова и буфер не записываются, при переключении показывается
  короткий тост. Менеджер выученных слов остаётся в словаре.
- **Слайд-модификаторы**: обычная настройка «Жесты → Слайд с Shift или ?123»
  (`slide_modifiers`, по умолчанию включена).

## Флаги функций

В категории «Флаги функций» собраны опциональные возможности из разбора аналогов.
Все флаги по умолчанию выключены, хранятся в `state.txt` как обычные `setting`
и переключаются на ходу без переустановки APK. Слайд-модификаторы больше не
флаг, а обычная настройка `slide_modifiers` в «Жестах»:

| Флаг | Что включает |
|---|---|
| `flag_clipboard_pro` | Закрепление записей буфера (сохраняются при Clear и истечении срока), срок 24 ч для незакреплённых, метки времени, кнопки Pin/Unpin в панели буфера |
| `flag_candidate_popover` | Долгое нажатие на подсказку открывает прокручиваемый попап до 20 кандидатов с Remove/Block и отменой действия |
| `flag_one_handed` | Компактная клавиатура (78% ширины); сторона переключается двумя пальцами влево/вправо и в «Вид → Сторона компактной клавиатуры» |
| `flag_incognito` | Чекбокс «Инкогнито» в «Набор» на сессию (обучение и запись буфера на паузе), менеджер выученных слов в словаре |
| `flag_emoji_search_split` | Поиск эмодзи: результаты сверху, компактная буквенная клавиатура снизу |
| `flag_emoji_search_row` | Поиск эмодзи: обычная буквенная клавиатура и горизонтальная лента результатов над ней |
| `flag_haptic_ticks` | Тактильные тики на жесты/курсор/долгое нажатие и ползунок длительности вибрации в «Звук» |

Автокапитализация включается только в пустом поле и после `.`, `!`, `?`, `…`
(а также перевода строки); режим `CAP_MODE_WORDS` из поля ввода больше не
капитализирует каждое слово.

## Архитектура

```text
app/betterkb-mobile/ffi/*.blood   C ABI движка (@export bkb_*), json/ и mobile.blood
        │  blood build --emit cdylib --target android-arm64
        ▼
libbetterkb_core.so                 движок kb.*, данные читаются из filesDir
        ▲
libbetterkb_jni.so                  JNI-мост (mobile/android/.../jni/betterkb_jni.c)
        ▲
Java-слой (mobile/android/app/src/main/java/ru/betterkb/mobile):
  BetterKbService   InputMethodService, синхронизация с InputConnection
  SettingsActivity  Material3-настройки с поиском (точка входа launcher)
  DebugActivity     debug-only экран для e2e (src/debug, не в release)
  engine/           Engine, EngineState, EngineStateFile, EngineDelta, NativeEngine,
                    EngineData, EngineHolder
  input/            FlickGesture, TwoFingerGesture, TwoFingerTracker, PunctuationCycle,
                    Accents, SwipeTrace, ImeTextMirror, ClipboardWatcher
  panels/           EmojiPanel, EmojiQuery, EmojiPanelRenderer, ClipboardPanel,
                    ClipboardPanelState,
                    QuickActionsPanel, EmojiCatalog, PanelHost, PanelMode,
                    PanelColors, PanelTouchState
  logging/          DebugLog, DebugLogConfig, LogSink, LogcatSink,
                    DebugLogFileSink, LogFormatter, LogEvent, LogLevel,
                    DebugMetrics, DebugLogExportCopier, DebugLogExport
  settings/         SettingsScreenBuilder, SettingsFilter, QuickActionsDialog,
                    QuickActionsPrefs, HapticSettings
  theme/            ThemeRoles
  ui/               KeyboardView, KeyboardRenderer, KeyboardTouchRouter,
                    KeyboardCanvas, KeyPainter, CandidateStrip, KeyboardFeedback,
                    KeyboardAccessibility, KeyboardGeometry, KeyboardSize,
                    TapRules, HoldPanelLayout, SlideModifier, SideDeleteGesture,
                    EdgeToEdge, ImeWindowChrome, UiDialogs и диалоги (темы,
                    эмодзи, буфер, редактор, лаунчер, попап кандидатов, словарь)
```

C ABI (`app/betterkb-mobile`): `bkb_open`, `bkb_close`, `bkb_state`,
`bkb_fast_state`, `bkb_fast_delta`, `bkb_layout`, `bkb_tap`, `bkb_tap_at`,
`bkb_tap_deferred`, `bkb_swipe`, `bkb_choose`, `bkb_choose_text`, `bkb_cycle`,
`bkb_toggle_word`, `bkb_toggle_current_word`, `bkb_toggle_candidate_word`,
`bkb_revert`, `bkb_accept_context_fix`, `bkb_set_lang`, `bkb_toggle_lang`,
`bkb_set_text`, `bkb_set_text_deferred`, `bkb_set_shift`, `bkb_set_theme`,
`bkb_export_state`, `bkb_import_state`, `bkb_trim_memory`, а также функции
редактора, буфера, словаря, эмодзи, лаунчера и расширений. Состояние и
раскладка передаются как JSON в буфер; быстрый путь тапа получает
`bkb_fast_delta`, который присылает текст префиксной дельтой от прошлого
снимка UI. Состояние движка живёт в handle (`std.hot.box_*`), поток JNI
регистрируется через `blood_thread_enter()`.

Данные при сборке копирует Gradle-задача `syncEngineAssets` из корневого
`data/` в `assets/data` (список `engineFiles` в `app/build.gradle`). При первом
запуске `EngineData` распаковывает 10 базовых файлов в `filesDir/engine-data`:
`ru_swipe_frequency.txt`, `en_50k.txt`, `ru_next_words.bin`, `en_nwpv3.idx`,
`emoji_rules.tsv`, `emoji_keywords.tsv`, `themes.tsv`, `chameleon.tsv`,
`extensions.tsv`, `ru_engine_junk.txt`. Остальные файлы из assets (`accents.tsv`,
`emojis.json`, `fleksy-emojis.json`, `chameleon.json`, `extensions.json`,
`fonts/*`) читаются Java-слоем напрямую из assets. Исключение —
`fonts/NotoColorEmojiCompat.ttf`: эмодзи рисуются системным шрифтом
(`Typeface.DEFAULT`), поэтому в APK этот 10-мегабайтный ассет не попадает.

### Производительность UI

- Быстрый путь тапа использует `bkb_tap_deferred` и `bkb_fast_delta`: UI
  получает только динамические поля и текстовую дельту, без полного
  `bkb_state`.
- Кандидаты пересчитываются в фоновом потоке `betterkb-candidates` с задержкой
  адаптивной к темпу набора (80 мс, 160 мс при быстром наборе); устаревшие
  результаты отбрасываются по `refreshSeq`.
- `KeyboardView` переиспользует буферы прямоугольников и другие объекты при
  отрисовке и обработке касаний, кэширует метрики темы и шрифты.
- `BetterKbService` пропускает синхронизацию выбора для собственных правок и
  читает системный буфер обмена в отдельном потоке `betterkb-clip`.
- `NativeEngine` читает JSON в переиспользуемый thread-local буфер; свайп
  выполняется асинхронно, сохранение состояния уходит в `betterkb-io`.
- `BetterKbService` и `SettingsActivity` не блокируют main на распаковке данных
  и открытии движка: `EngineData.ensure()`/`bkb_open` (ленивый) идут в
  `betterkb-init`, UI получает движок через `whenReady`; `onTrimMemory` при
  `TRIM_MEMORY_COMPLETE` пишет состояние через `flushStateAsync()`. Cold open
  измеряется метриками `engine.cold_open_ms`/`engine.cold_data_ms` и
  instrumentation-сценарием `engine_cold_open_ru` в `EngineBridgeBenchTest`.

## Отладка

```powershell
# установленные пакеты и версия
adb shell pm list packages | Select-String betterkb
adb shell dumpsys package ru.betterkb.mobile | Select-String versionName

# какой IME выбран
adb shell settings get secure default_input_method

# логи падений, системы и perf-метрики
adb logcat -c
adb logcat AndroidRuntime:E ActivityManager:I betterkb.perf:D *:S

# перезапуск приложения после переустановки
adb shell am force-stop ru.betterkb.mobile
adb shell am start -n ru.betterkb.mobile/.SettingsActivity
```

При проблемах с IME убедитесь, что сервис виден системе:

```powershell
adb shell ime list -s
adb shell dumpsys input_method | Select-String betterkb
```

Сквозные проверки на устройстве или эмуляторе:

```bash
python3 tools/android_e2e.py --self-test
python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts
# безопасный прогон с бэкапом shared_prefs/betterkb_ui.xml и
# files/engine-data/state.txt и восстановлением в finally:
python3 tools/phone_e2e.py --serial <id> --apk build/betterkb-mobile-debug.apk \
  --scenario all --out artifacts
```

`phone_e2e.py` требует debug APK (`run-as`), хранит бэкапы в
`/home/nbook/Projects/tmp/phone-backups/<timestamp>/` (меняется `--backup-dir`),
восстанавливает состояние даже при падении или таймауте и имеет офлайн
`--self-test`. Карта покрытия по функциям, настройкам и флагам —
[testing-matrix.md](testing-matrix.md).

Пилот Maestro для UI-сценариев лежит в [e2e/README.md](../e2e/README.md)
(`e2e/maestro/*.yaml`, запуск `maestro test --config e2e/maestro/config.yaml
e2e/maestro`). Безопасная обёртка `tools/maestro_e2e.py` бэкапит и
восстанавливает те же файлы состояния, принимает `--flow`/`--tag`,
`--apk`, `--serial`/`ANDROID_SERIAL` и имеет офлайн `--self-test`. Нужен
debug APK; обёртка сама запускает `DebugActivity` через `am start -n` и
стримит вывод Maestro. `.github/workflows/android-e2e.yml` запускается
только вручную (`workflow_dispatch`) перед релизом: собирает debug APK,
ставит Maestro CLI, гоняет flows на бесплатном GitHub-hosted `ubuntu-24.04`
с эмулятором API 35 `google_apis` x86_64 (ARM-трансляция
`libndk_translation`), затем запускает `connectedDebugAndroidTest`.

Сценарии (`--scenario`): `all`, `start`, `type`, `swipe`, `delete`, `settings`,
`hold`, `actions`, `launcher`, `ime`. Для сценариев интерфейса нужен debug APK:
`DebugActivity` есть только в нём. Сценарий `ime` проверяет реальный
`BetterKbService` на arm64-устройстве или эмуляторе с поддержкой сторонних IME;
если IME включить не удалось, `all` пишет `SKIP`, а явный `--scenario ime`
завершается ошибкой. На TinyDroid сторонний IME недоступен, поэтому там
проверяется `DebugActivity`.

Логи производительности пишутся с тегом `betterkb.perf`:
`candidates bg=..ms refresh=..ms ...`, `flick ...`, `swipe trace=...`,
`twoFinger ...`, `EngineHolder open ..ms data=..ms`, `engine.tap=... native=..ms act=..ms`.

В debug-сборке structured-логи дополнительно пишутся в приватный файл
`files/logs/betterkb-perf-YYYY-MM-DD.log` (2 МиБ на файл, ротация до 5 файлов,
фоновая запись, заголовок сессии и маркеры start/stop). Выключенный логгер
работает как no-op; release-сборка файлы не создаёт и не платит за форматирование.
Забрать и слить файлы на компьютер:

```bash
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
# один текущий файл без скрипта:
adb exec-out run-as ru.betterkb.mobile cat files/logs/betterkb-perf-$(date +%F).log
```

Формат событий, CLI-опции (`--log LEVEL --log-file PATH`) и карта кода в
[logging.md](logging.md). Старый host-коллектор, читающий logcat
`betterkb.perf`, остаётся совместимым fallback-каналом.

## Обновление и удаление

```powershell
adb install -r build\betterkb-mobile-release.apk   # обновление поверх старой версии
adb uninstall ru.betterkb.mobile                   # удаление
```

## Известные ограничения

- Только `arm64-v8a`; Blood поддерживает цель `android-arm64`, поэтому
  x86/x86_64 библиотек нет.
- Нет встроенной панели эмодзи/настроек Android: эмодзи, темы, буфер,
  редактор, лаунчер, словарь и настройки открываются интерфейсом betterkb.
- Material You (динамические цвета ОС), облачные функции, магазин
  тем/расширений, реклама и аналитика не портированы.
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  изменения применяются через `deleteSurroundingText` + `commitText`; текст
  после курсора не затрагивается.
- В TinyDroid v0.11.4 нельзя активировать сторонний `InputMethodService`:
  сценарии интерфейса проверяют `DebugActivity`, а активацию IME нужно
  проверять на реальном arm64-устройстве или эмуляторе.
- Release APK не содержит `DebugActivity`; `tools/android_e2e.py` для
  UI-сценариев требует debug-сборку.

## Сборка

См. [build.md](build.md) (раздел «Сборка Android APK») и
[../mobile/README.md](../mobile/README.md). Частые ошибки в
[troubleshooting.md](troubleshooting.md).
