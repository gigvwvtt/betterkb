# Android-приложение betterkb

Приложение — настоящая Android-клавиатура (IME) плюс экран настроек. Вся логика
ввода реализована Blood-движком (`libbetterkb_core.so`), Java-слой отвечает за
отрисовку и обмен текстом с системой.

## Что внутри APK

- **IME-сервис** `ru.betterkb.mobile/.BetterKbService` — системная клавиатура
  для любого поля ввода (подтипы RU/EN, переключение языка, кандидаты,
  автокоррекция, свайп-набор, next-word, жесты пробела, темы).
- **Настройки** `SettingsActivity` — единственный экран в release APK и точка
  входа лаунчера. Отладочный экран `DebugActivity` собирается только в debug
  варианте для `tools/android_e2e.py` и в release не входит.

Скриншоты: [mobile-main.png](mobile-main.png), [mobile-swipe.png](mobile-swipe.png).
Возможности и матрица покрытия — в [../mobile/README.md](../mobile/README.md)
и [feature-matrix.md](feature-matrix.md).

## Требования к устройству

- Android 9 (API 28) или новее.
- Архитектура **arm64-v8a** (ARM64). В APK входят только `arm64-v8a`
  библиотеки, поэтому x86/x86_64-эмуляторы без ARM-трансляции не подойдут
  (установка завершится ошибкой `INSTALL_FAILED_NO_MATCHING_ABIS`).
- Для установки по USB — включённая отладка по USB и `adb`.

## Установка

Готовые APK лежат в `build/` (собираются по [build.md](build.md)):

| Файл | Описание |
|---|---|
| `build/betterkb-mobile-release.apk` | release-сборка, подписана debug-ключом, устанавливается напрямую |
| `build/betterkb-mobile-debug.apk` | debug-сборка (`android:debuggable`) |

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
2. Нажмите **«Включить клавиатуру»** — откроются системные настройки
   «Экранная клавиатура / Способы ввода». Включите **betterkb (RU/EN)**.
3. Вернитесь в betterkb и нажмите **«Выбрать»** — выберите
   **betterkb (RU/EN)** в списке способов ввода.
4. Тапните в любое поле ввода — появится клавиатура betterkb.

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
  `РУ`/`EN` слева переключает язык и раскладку.
- **Набор**: буквы, `⇧`/капс, авто-заглавные в начале фразы, автокоррекция при
  пробеле/знаке препинания, подсказки текущего слова и эмодзи.
- **Кандидаты**: тап по кандидату заменяет слово.
- **Свайп-набор**: проведите пальцем по буквам слова; движок ранжирует
  кандидатов. Свайп по пробелу влево удаляет слово, вправо ставит пробел или
  `. `.
- **Следующее слово**: RNW2 для RU (`ru_next_words.bin`) и `nwpv3.idx` для EN.
- **Удаление**: `⌫`, долгое нажатие — повторное удаление.
- **Режимы**: `123`/символы/`ABC`, знаки препинания, Enter (вставка `\n`).
- **Двухпальцевые жесты**: смахнуть двумя пальцами вверх — Shift (удержать
  дольше 450 мс — Caps Lock), вниз — скрыть клавиатуру, короткий тап двумя
  пальцами — переключить символы.
- **Темы**: кнопка «Тема» на демо-экране (диалог тем), долгое нажатие —
  переключение по кругу.
- **Дополнительно**: диалоги эмодзи, буфера обмена, редактора, лаунчера и
  тем доступны из экранных кнопок клавиатуры (`UiDialogs`).

## Архитектура

```text
app/betterkb-mobile/mobile.blood    C ABI движка (@export bkb_*)
        │  blood build --emit cdylib --target android-arm64
        ▼
libbetterkb_core.so                 движок kb.*, данные читаются из filesDir
        ▲
libbetterkb_jni.so                  JNI-мост (mobile/android/.../jni/betterkb_jni.c)
        ▲
Java-слой (mobile/android/app/src/main/java/ru/betterkb/mobile):
  NativeEngine      JNI-обёртка (System.loadLibrary)
  Engine            парсинг JSON состояния/раскладки/темы, действия
  KeyboardView      отрисовка клавиш и кандидатов, тапы и свайпы
  BetterKbService   InputMethodService, синхронизация с InputConnection
  DebugActivity     debug-only экран для e2e (src/debug, не в release)
  EngineData        распаковка базовых data/* из assets в filesDir/engine-data
  Accents           альтернативные символы (долгое нажатие)
  UiDialogs         диалоги тем, эмодзи, буфера, редактора, лаунчера
```

C ABI (`app/betterkb-mobile`): `bkb_open`, `bkb_close`, `bkb_state`,
`bkb_fast_state`, `bkb_fast_delta`, `bkb_layout`, `bkb_tap`, `bkb_swipe`,
`bkb_choose`, `bkb_cycle`, `bkb_toggle_word`, `bkb_toggle_current_word`,
`bkb_toggle_candidate_word`, `bkb_revert`, `bkb_set_lang`, `bkb_toggle_lang`,
`bkb_set_text`, `bkb_set_theme`. Состояние и раскладка передаются как JSON в
буфер; быстрый путь тапа (`bkb_fast_delta`) присылает текст только префиксной
дельтой от прошлого снимка UI; состояние движка живёт в handle
(`std.hot.box_*`), поток JNI регистрируется через `blood_thread_enter()`.

Данные при сборке копирует Gradle-задача `syncEngineAssets` из корневого
`data/` в `assets/data` (список `engineFiles` в `app/build.gradle`). При первом
запуске `EngineData` распаковывает 10 базовых файлов в `filesDir/engine-data`:
`ru_swipe_frequency.txt`, `en_50k.txt`, `ru_next_words.bin`, `en_nwpv3.idx`,
`emoji_rules.tsv`, `emoji_keywords.tsv`, `themes.tsv`, `chameleon.tsv`,
`extensions.tsv`, `ru_engine_junk.txt`. Остальные файлы из assets (`accents.tsv`,
`emojis.json`, `fleksy-emojis.json`, `chameleon.json`, `extensions.json`,
`fonts/*`) читаются Java-слоем напрямую из assets.

## Отладка

```powershell
# установленные пакеты и версия
adb shell pm list packages | Select-String betterkb
adb shell dumpsys package ru.betterkb.mobile | Select-String versionName

# какой IME выбран
adb shell settings get secure default_input_method

# логи падений и системы
adb logcat -c
adb logcat AndroidRuntime:E ActivityManager:I *:S

# перезапуск приложения после переустановки
adb shell am force-stop ru.betterkb.mobile
adb shell am start -n ru.betterkb.mobile/.SettingsActivity
```

При проблемах с IME убедитесь, что сервис виден системе:

```powershell
adb shell ime list -s
adb shell dumpsys input_method | Select-String betterkb
```

## Обновление и удаление

```powershell
adb install -r build\betterkb-mobile-release.apk   # обновление поверх старой версии
adb uninstall ru.betterkb.mobile                   # удаление
```

## Известные ограничения

- Только `arm64-v8a`; нет x86/x86_64 библиотек.
- Нет встроенной панели эмодзи/настроек Android — доступны кандидаты-эмодзи
  движка и быстрые темы в интерфейсе приложения.
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  изменения применяются через `deleteSurroundingText` + `commitText`; текст
  после курсора не затрагивается.
- Облачные функции, магазин тем/расширений, реклама и аналитика отсутствуют.
- В TinyDroid v0.11.4 нельзя активировать сторонний `InputMethodService`:
  проверяются сборка APK, манифест (`provides-component:'ime'`), движок и
  демо-экран; включение IME нужно проверить на реальном устройстве или
  эмуляторе с полноценными настройками.

## Сборка

См. [build.md](build.md) (раздел «Сборка Android APK») и
[../mobile/README.md](../mobile/README.md). Частые ошибки —
в [troubleshooting.md](troubleshooting.md).
