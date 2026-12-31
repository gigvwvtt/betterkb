# Разработка

## Структура репозитория

```text
betterkb/
├─ workspace.blood            # workspace: pkg/kb, app/betterkb, app/betterkb-mobile
├─ pkg/kb/                    # переносимое ядро клавиатуры на Blood
├─ app/betterkb/              # desktop CLI + REPL (main.blood)
├─ app/betterkb-mobile/       # C ABI движка для Android (mobile.blood)
├─ mobile/
│  ├─ build.ps1               # сборка APK (см. docs/build.md)
│  ├─ README.md               # описание Android-приложения
│  └─ android/                # Gradle-проект, Java-слой, JNI-мост (jni/betterkb_jni.c)
├─ data/                      # словари, модели, темы, шрифты, .jet-архивы
├─ tools/                     # Python-скрипты извлечения данных из APK
├─ docs/                      # документация (этот каталог)
├─ build/                     # артефакты сборки (в .gitignore)
└─ Fleksy-11.2.1-3672-RU.apk  # исходный APK (референс, в .gitignore)
```

Полный список пакетов и их назначение — в таблице «Что внутри» корневого
[README.md](../README.md).

## Архитектура

- **`pkg/kb/*.blood`** — независимое от платформы ядро: текст и раскладки,
  словари, свайп-геометрия и матчер, ранжирование свайпа, next-word модели
  (RU RNW2, EN nwpv3), эмодзи и ML-инференс, темы, шрифты, редактор с
  undo/redo, буфер обмена, настройки, расширения, лаунчер, офлайн-политика,
  интеграция `kb.keyboard.Keyboard`.
- **`app/betterkb/main.blood`** — CLI-диспетчер и REPL поверх `kb.keyboard`.
- **`app/betterkb-mobile/mobile.blood`** — экспортирует C ABI `bkb_*` для
  Android: состояние и раскладка отдаются JSON-строками в буфер, handle
  хранится через `std.hot.box_*`.
- **`mobile/android`** — Java-слой (`NativeEngine` → JNI → `libbetterkb_core.so`),
  IME-сервис `BetterKbService`, отрисовка `KeyboardView`, экран-демо
  `SettingsActivity` (единственный экран release APK), debug-only
  `DebugActivity` для e2e, диалоги `UiDialogs`, распаковка данных `EngineData`.

Поток данных desktop-версии: `data/` → загрузчик `kb.keyboard.load` →
`Keyboard` (редактор, словарь, свайп, next-word, темы) → CLI/REPL.
Android: те же данные копируются в `assets/data` задачей `syncEngineAssets`
и распаковываются в `filesDir/engine-data`; JNI вызывает C ABI движка.

## Автотесты и проверки

Тесты встроены в `.blood`-файлы (`test "..." { ... }`) в `pkg/kb/`,
`app/betterkb/main.blood` и `app/betterkb-mobile/mobile.blood`.

```powershell
blood test      # все тесты workspace
blood check     # проверка типов/семантики
blood lint      # линтер; advice-подсказки не считаются ошибками
```

Полезно для разработки на Blood (0.0.25, pre-alpha):

```powershell
blood guide                  # справка по CLI/языку
blood show --docs <символ>   # документация стандартной функции
blood map --sig <пакет>      # сигнатуры пакета
```

Чек-лист перед завершением изменений:

```powershell
blood test
blood check
blood lint
```

Если менялся код Android-движка/ABI или данные — дополнительно пересоберите
APK по [build.md](build.md) и проверьте по [android.md](android.md).

## CI и ветки

- Рабочая ветка — `dev`. Pull request'ы и push идут только в неё.
- `.github/workflows/ci.yml` запускается на PR в `dev` и push в `dev`
  только при изменениях в `pkg/**`, `app/**`, `data/**`, `mobile/**`,
  `workspace.blood` или самом workflow (документация и README CI не будят):
  `check` (Blood check/test/lint, CLI) и `android` (debug и release APK).
- Новый push или мердж в ту же ветку отменяет предыдущий запуск через
  `concurrency` (`cancel-in-progress`).
- PR мержится только зелёным и сразу удаляет свою ветку:
  `gh pr merge <N> --merge --delete-branch`.
- Артефакты хранятся 14 дней: `betterkb-linux-x64` и
  `betterkb-mobile-apk` (`betterkb-mobile-debug.apk`,
  `betterkb-mobile-release.apk`).

## Работа с данными

Данные в `data/` — извлечённые из референсного APK и открытых источников
ассеты. Лицензии и происхождение описаны в корневом [README.md](../README.md)
и файлах `*_notice.txt`, `data/fonts/NOTICE.md`, `data/dicts/NOTICE.md`.

Python-инструменты (`tools/`):

| Скрипт | Что делает | Запуск |
|---|---|---|
| `extract_jet.py` | разбирает FLsa-архивы `resourceArchive-*.jet` из APK, извлекает файлы в `data/jet/extracted/` | `python tools/extract_jet.py [--apk PATH] [--root PATH]` |
| `extract_emoji_ml.py` | достаёт `emoji_*.cereal`, `emoji_net.pt/.mlmodel`, `main_char_dictionary.txt` из `en-US.jet` и конвертирует веса в `data/ml/emoji_net_weights.bin` | `python tools/extract_emoji_ml.py [--apk PATH] [--out DIR]` |
| `fetch_language_dicts.py` | скачивает открытые частотные словари FrequencyWords в `data/dicts/` | `python tools/fetch_language_dicts.py [--force]` |

Форматы данных кратко:

- `data/ru_swipe_frequency.txt`, `data/en_50k.txt`, `data/dicts/<lang>.txt` —
  частотные списки `слово count` (далее может идти spell-форма/флаги).
- `data/ru_next_words.bin` — бинарная таблица RNW2 (русская next-word модель).
- `data/en_nwpv3.idx` — английская next-word модель из `context/nwpv3.idx`.
- `data/languages.tsv` — реестр 49 кодов: тег, алфавит, раскладка, RTL,
  привязка к словарю.
- `data/themes.tsv`, `data/chameleon.tsv`, `data/extensions.tsv`,
  `data/emoji_rules.tsv`, `data/emoji_keywords.tsv` — TSV-таблицы.
- `data/ml/` — cereal-словари и f32-веса `emoji_net_weights.bin`.
- `data/fonts/` — 17 шрифтов APK.

### Как добавить данные в APK

1. Положите файл в `data/`.
2. Если движок должен читать его в Android-приложении, добавьте имя в
   `engineFiles` в `mobile/android/app/build.gradle`.
3. Если файл должен распаковываться в `filesDir/engine-data`, добавьте его в
   массив `FILES` в `mobile/android/app/src/main/java/ru/betterkb/mobile/EngineData.java`.
4. Пересоберите APK (см. [build.md](build.md)) и обновите документацию.

### Как добавить ABI-функцию движка

1. Добавьте `@export`-функцию `bkb_*` в `app/betterkb-mobile/mobile.blood`.
2. Объявите её в JNI-мосте `mobile/android/app/src/main/jni/betterkb_jni.c`.
3. Добавьте обёртку в `NativeEngine.java` и, при необходимости, метод в `Engine.java`.
4. Покройте тестом в `mobile.blood`, прогоните `blood test`, пересоберите APK.

## Документация и процесс

- Обзор проекта и быстрый старт — [README.md](../README.md).
- Сборка и окружение — [build.md](build.md).
- Android-устройство и IME — [android.md](android.md).
- Команды CLI/REPL — [usage.md](usage.md).
- Ошибки и решения — [troubleshooting.md](troubleshooting.md).
- Статус функций — [feature-matrix.md](feature-matrix.md), результаты
  тестирования — [testing-report.md](testing-report.md), реверс-инжиниринг —
  [reverse-engineering.md](reverse-engineering.md).

При изменении поведения или команд обновляйте соответствующее руководство и
корневой README.
