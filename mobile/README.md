# betterkb для Android

Мобильное приложение (Android APK) с движком betterkb на Blood:

- **IME-клавиатура** `ru.betterkb.mobile/.BetterKbService` — системная клавиатура
  для любого поля ввода (RU/EN, раскладка, жесты, подсказки).
- **Экран-демо** `MainActivity` — инструкция по включению, кнопка выбора
  клавиатуры и встроенное поле ввода с тем же движком и темой.

Скриншоты: [набор и подсказки](../docs/mobile-main.png),
[свайп-набор](../docs/mobile-swipe.png).

## Готовые APK

Собираются в `build/`:

| Файл | Размер | Подпись |
|---|---|---|
| `build/betterkb-mobile-release.apk` | ~15.4 МБ | debug-ключ (устанавливается напрямую) |
| `build/betterkb-mobile-debug.apk` | ~16.5 МБ | debug-ключ, `android:debuggable` |

Установка и включение (APK только для **arm64-v8a**, Android 9 / API 28+):

```powershell
adb install -r build\betterkb-mobile-release.apk
```

1. Открыть **betterkb** → «Включить клавиатуру» → включить **betterkb (RU/EN)**.
2. «Выбрать» → выбрать **betterkb (RU/EN)**.
3. В любом приложении тапнуть в поле ввода — появится клавиатура betterkb.

То же через adb:

```powershell
adb shell ime enable ru.betterkb.mobile/.BetterKbService
adb shell ime set ru.betterkb.mobile/.BetterKbService
```

Пошаговая инструкция, отладка через adb и ограничения —
[docs/android.md](../docs/android.md); частые ошибки —
[docs/troubleshooting.md](../docs/troubleshooting.md).

## Что работает

- Раскладки RU (33 буквы, включая `ё`; плюс фонетическая RU), EN QWERTY,
  оригинальные symbols/numbers/number-pad из APK; порядок RU-раскладки —
  `arrange_ru` из `pkg/kb/layout.blood`.
- Набор, авто-заглавные в начале фразы и по `cursorCapsMode`, `⇧`/капс,
  автокоррекция при пробеле/знаке (с `WaveRowLogic`), подсказки текущего слова
  и эмодзи; в password-полях свайп отключён.
- Строка кандидатов: тап по кандидату заменяет слово; кнопка `РУ`/`EN` слева
  переключает язык и раскладку.
- Свайп-набор: провести пальцем по буквам слова; кандидаты ранжируются движком
  (`kb.swipe` / `swipe_rank`). Свайп по пробелу влево/вправо — удаление слова /
  пробел или `. ` (обрабатывается `kb.keyboard.swipe_points`).
- Следующее слово: RNW2 для RU (`ru_next_words.bin`) и `nwpv3.idx` для EN.
- Долгое нажатие буквы — popup акцентов/альтернатив из `data/accents.tsv`.
- Долгое нажатие пробела — trackpad-режим (выделение слова, движение пальцем
  расширяет/сжимает выделение).
- Долгое нажатие `⌫` — повторное удаление; вибрация и системный звук клавиш.
- Режимы `123`/символы/`ABC`/number-pad, знаки препинания, Enter (вставка `\n`).
- Панель инструментов: язык, эмодзи (8 категорий APK + поиск), буфер обмена
  (история из `ClipboardManager`, удаление/очистка, вставка из системы),
  редактор (undo/redo, cut/copy/paste, select all, курсор/слово/home/end),
  лаунчер (до 6 установленных приложений), темы (все **166** тем APK),
  настройки (все 11 переключателей + phonetic + звук/вибрация + слоты
  расширений + словарь).
- Словарь: добавление/удаление/блокировка слов, экспорт/импорт JSON и TXT
  (`fleksy-dictionary`) в `Android/data/ru.betterkb.mobile/files/`.
- Состояние (настройки, тема, слова, блок-лист, буфер, swipe choices, learned
  пары, расширения, лаунчер) сохраняется в `files/engine-data/state.txt` и
  восстанавливается при следующем запуске.

Движок и UI работают в одном APK: Java-слой только рисует клавиатуру и
пересылает действия/текст, вся логика ввода — в Blood; шрифты Roboto/Gilroy и
иконки `flicon.ttf` берутся из ассетов APK.

## Архитектура

```text
app/betterkb-mobile/mobile.blood   C ABI движка (@export bkb_*)
        │  blood build --emit cdylib --target android-arm64
        ▼
libbetterkb_core.so                движок + kb.*, data читается из filesDir
        ▲
libbetterkb_jni.so                 JNI-мост (mobile/android/.../jni/betterkb_jni.c)
        ▲
Java-слой (mobile/android/app/src/main/java/ru/betterkb/mobile):
  NativeEngine   JNI-обёртка (30+ методов ABI)
  Engine         парсинг JSON состояния/раскладки/тем, персистентность state.txt
  Accents        long-press акценты из data/accents.tsv
  KeyboardView   отрисовка (темы, шрифты, flicon, акценты, trackpad), тапы/свайпы
  UiDialogs      настройки, 166 тем, эмодзи, буфер, редактор, лаунчер, словарь
  Privacy        очистка tracker-файлов при старте (порт WavePrivacy)
  BetterKbService  InputMethodService, sync с InputConnection, clipboard listener
  MainActivity   экран-демо и инструкция
  EngineData     распаковка data/* из assets в filesDir/engine-data
```

ABI (`app/betterkb-mobile`): `bkb_open`, `bkb_close`, `bkb_state`, `bkb_layout`,
`bkb_tap`, `bkb_swipe`, `bkb_choose`, `bkb_cycle`, `bkb_revert`, `bkb_set_lang`,
`bkb_toggle_lang`, `bkb_set_text`, `bkb_set_theme`, `bkb_themes`, `bkb_undo`,
`bkb_redo`, `bkb_copy`, `bkb_cut`, `bkb_paste`, `bkb_insert_text`, `bkb_select_all`,
`bkb_trackpad_toggle`, `bkb_trackpad_move`, `bkb_cursor`, `bkb_set_mode`,
`bkb_set_variant`, `bkb_set_input`, `bkb_set_setting`, `bkb_set_phonetic`,
`bkb_add_word`, `bkb_remove_word`, `bkb_block_word`, `bkb_unblock_word`,
`bkb_remember_clip`, `bkb_set_clipboard_text`, `bkb_clipboard_delete`,
`bkb_clipboard_clear`, `bkb_emoji_search`, `bkb_launcher_add`,
`bkb_launcher_remove`, `bkb_toggle_extension`, `bkb_transfer_export`,
`bkb_transfer_import`, `bkb_export_state`, `bkb_import_state`. Состояние и
раскладка передаются как JSON в буфер; состояние движка живёт в handle
(`std.hot.box_*`), поток JNI регистрируется через `blood_thread_enter()`.

Данные движка при сборке копируются Gradle-задачей `syncEngineAssets` из
корневого `data/` в assets APK (список `engineFiles` в `app/build.gradle`):
10 базовых файлов (`ru_swipe_frequency.txt`, `en_50k.txt`, `ru_next_words.bin`,
`en_nwpv3.idx`, `emoji_rules.tsv`, `emoji_keywords.tsv`, `themes.tsv`,
`chameleon.tsv`, `extensions.tsv`, `ru_engine_junk.txt`), а также
`accents.tsv`, `emojis.json`, `fleksy-emojis.json`, `chameleon.json`,
`extensions.json` и `fonts/*`. При первом запуске `EngineData` распаковывает
10 базовых файлов в `filesDir/engine-data`; остальные читаются Java-слоем из
assets напрямую.

## Сборка

Требования:

- Blood 0.0.25 (`blood` в PATH);
- Android SDK с `platforms/android-36` и `build-tools` (проверено на 36.0.0);
- Android NDK 27.1.12297006 (API 28+, Clang + `wasm`/`lld` не нужны);
- JDK 17+ (`JAVA_HOME`, проверено на Temurin 21).

`ANDROID_HOME` / `ANDROID_NDK_HOME` можно не задавать — скрипт сам найдёт SDK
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
подпись своим ключом, очистка) — [docs/build.md](../docs/build.md).

## Проверка

- `blood test`: **86/86** (включая `betterkb_mobile` — handle движка, tap,
  `set_text`, смена языка/темы, JSON состояния, темы, персистентность/transfer,
  настройки, буфер, trackpad и ошибочный путь данных).
- `blood check` — ok; `blood lint` — только advice-подсказки.
- APK (release и debug) пересобран и установлен в **TinyDroid v0.11.4**
  (Android 11, ARM64-трансляция, 720×1280): проверены отрисовка тем (Fresh и
  Charcoal из 166), шрифты/иконки `flicon`, набор, кандидаты, свайп через
  `input motionevent` («Привет»), диалог настроек, панель эмодзи (8 категорий +
  поиск), long-press акценты (`е` → `ё`), редактор, сохранение темы между
  перезапусками.

**Ограничение проверки IME:** TinyDroid предоставляет только собственную
`tinydroid/.Ime` и не даёт включить сторонний `InputMethodService`, поэтому
системная активация `BetterKbService` в нём не проверялась — проверены сборка
APK, манифест (`aapt2 dump badging` показывает `provides-component:'ime'`),
запуск движка и сам UI в демо-режиме. На реальном устройстве/эмуляторе с
полноценными настройками IME нужно один раз включить клавиатуру вручную.

## Известные ограничения

- Эмодзи-панель использует 8 категорий из `assets/emojis.json`; выбор тона кожи,
  недавние эмодзи и панель эмодзи-нейросети в Android-UI не реализованы
  (нейросетевой инференс `emoji_net` есть в Blood-движке/CLI).
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  а изменения движка применяются к `InputConnection` через
  `deleteSurroundingText` + `commitText`. Текст после курсора не затрагивается.
- История буфера хранится в приватном файле приложения без AES/Keystore
  (оригинал шифровал `clipboard.bin` ключом Android Keystore); Android-панель
  диктует `ClipboardManager` и всё равно получает системный буфер.
- Экспорт/импорт словаря пишет файлы в `getExternalFilesDir(null)` вместо
  системного SAF-пикера.
- Голосовой ввод/контакты/GIF/облачные функции, магазин тем/расширений и
  реклама отсутствуют (как и в основном порте); кнопка микрофона в
  symbols/numbers — только как элемент оригинальной раскладки.
- Динамическая палитра Material You (`wave_dynamic`) не применяется к системным
  цветам; темы MY01–MY04 доступны со статическими палитрами из каталога.
