# betterkb для Android

Мобильное приложение (Android APK) с движком betterkb на Blood:

- **IME-клавиатура** `ru.betterkb.mobile/.BetterKbService` — системная клавиатура
  для любого поля ввода (RU/EN, раскладка, жесты, подсказки).
- **Настройки** `SettingsActivity` — единственный экран приложения в release
  APK и точка входа лаунчера. Отладочный экран `DebugActivity` собирается
  только в debug-варианте и используется `tools/android_e2e.py`; в release его
  нет.

Скриншоты: [набор и подсказки](../docs/mobile-main.png),
[свайп-набор](../docs/mobile-swipe.png).

## Готовые APK

Собираются в `build/`:

| Файл | Размер | Подпись |
|---|---|---|
| `build/betterkb-mobile-release.apk` | ~4.8 МБ | debug-ключ (устанавливается напрямую) |
| `build/betterkb-mobile-debug.apk` | ~5.5 МБ | debug-ключ, `android:debuggable` |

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

- Раскладки RU (33 буквы, включая `ё`) и EN QWERTY; порядок RU-раскладки —
  `arrange_ru` из `pkg/kb/layout.blood`.
- Набор, авто-заглавные в начале фразы, `⇧`/капс, автокоррекция при пробеле/знаке,
  подсказки текущего слова и эмодзи.
- Строка кандидатов: тап по кандидату заменяет слово; кнопка `РУ`/`EN` слева
  переключает язык и раскладку.
- Свайп-набор: провести пальцем по буквам слова; кандидаты ранжируются движком
  (`kb.swipe` / `swipe_rank`). Свайп по пробелу влево/вправо — удаление слова /
  пробел или `. ` (обрабатывается `kb.keyboard.swipe_points`).
- Следующее слово: RNW2 для RU (`ru_next_words.bin`) и `nwpv3.idx` для EN.
- Долгое нажатие `⌫` — повторное удаление.
- Двухпальцевые жесты: вверх — Shift (удержание — Caps Lock), вниз — скрыть
  клавиатуру, короткий тап — переключить символы.
- Режимы `123`/символы/`ABC`, знаки препинания, Enter (вставка `\n`).
- Темы: в демо-экране кнопка «Тема» переключает 6 тем из `themes.tsv`
  (Midnight по умолчанию, Fresh, True Material Dark, TValentine, Hexsy, Stardust).

Движок и UI работают в одном APK: Java-слой только рисует клавиатуру и
пересылает действия/текст, вся логика ввода — в Blood.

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
  NativeEngine   JNI-обёртка
  Engine         парсинг JSON состояния/раскладки, действия
  KeyboardView   отрисовка клавиш/кандидатов, тапы и свайпы
  BetterKbService  InputMethodService, синхронизация текста с InputConnection
  DebugActivity  debug-only экран для e2e (в release отсутствует)
  EngineData     распаковка data/* из assets в filesDir/engine-data
```

ABI (`app/betterkb-mobile`): `bkb_open`, `bkb_close`, `bkb_state`, `bkb_layout`,
`bkb_tap`, `bkb_swipe`, `bkb_choose`, `bkb_cycle`, `bkb_revert`, `bkb_set_lang`,
`bkb_toggle_lang`, `bkb_set_text`, `bkb_set_theme`. Состояние и раскладка
передаются как JSON в буфер; состояние движка живёт в handle (`std.hot.box_*`),
поток JNI регистрируется через `blood_thread_enter()`.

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

- `blood test`: 78/78 (включая `betterkb_mobile` — handle движка, tap,
  `set_text`, смена языка и темы, ошибочный путь данных).
- `blood check` — ok; `blood lint` — без warning'ов в новом пакете.
- C ABI проверен через `ctypes` на Windows-сборке `betterkb_core.dll`:
  открытие, состояние, раскладка, набор, backspace, автокоррекция, next-word,
  RU↔EN, тема, свайп `привет` — все вернули ожидаемые значения.
- APK (release и debug) установлен и запущен в **TinyDroid v0.11.4**
  (Android 11, ARM64-трансляция, 720×1280): проверены отрисовка, тапы букв,
  подсказки, выбор кандидата тапом, next-word после пробела, переключение RU/EN,
  свайп-набор через `input motionevent` (получилось «Привет» + кандидат
  «привет»), смена темы.

**Ограничение проверки IME:** TinyDroid предоставляет только собственную
`tinydroid/.Ime` и не даёт включить сторонний `InputMethodService`, поэтому
системная активация `BetterKbService` в нём не проверялась — проверены сборка
APK, манифест (`aapt2 dump badging` показывает `provides-component:'ime'`),
запуск движка и сам UI в демо-режиме. На реальном устройстве/эмуляторе с
полноценными настройками IME нужно один раз включить клавиатуру вручную.

## Известные ограничения

- Клавиатура не показывает встроенную панель эмодзи/настроек Android; доступны
  только кандидаты-эмодзи из движка и 6 быстрых тем в демо-экране.
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  а изменения движка применяются к `InputConnection` через
  `deleteSurroundingText` + `commitText`. Текст после курсора не затрагивается.
- Слова с `ё` и автозамена работают по данным движка; облачные функции,
  магазин тем/расширений и реклама отсутствуют (как и в основном порте).
