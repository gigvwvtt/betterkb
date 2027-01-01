# Использование CLI и REPL

## Запуск

```powershell
# без сборки, из app/betterkb
cd app\betterkb
blood run -- <команда> [аргументы]

# собранный exe (из корня репозитория, чтобы нашёлся каталог data)
build\betterkb.exe <команда> [аргументы]
```

Каталог данных определяется так:

1. переменная окружения `BETTERKB_DATA`, если задана;
2. подготовленный каталог `data` в текущей рабочей папке (с публичными
   файлами в корне);
3. fallback на `data/public`, если в `data` нет публичных словарей;
4. каталог `../../data` или `../../data/public` (удобно при запуске из
   `app/betterkb`).

Flat-раскладку для desktop можно собрать из публичного пака:
`data/public/.` + `data/public/q6/.` + `data/open_morphology` +
`data/themes.tsv` + `data/chameleon.tsv` + `data/fonts` + `data/licenses`.
Именно так её собирают Android staging и CI package.

Если запускаете `build\betterkb.exe` из другой папки, задайте
`BETTERKB_DATA`:

```powershell
$env:BETTERKB_DATA = "D:\betterkb-data"
build\betterkb.exe dict ru привет
```

Каталог данных должен содержать публичные файлы в корне: `ru_frequency.txt`,
`en_frequency.txt`, `emojis.json`, `emoji_keywords.tsv`, `emoji_rules.tsv`,
`accents.tsv`, `extensions.tsv`, `languages.tsv`, `lang_packs.txt`,
`ru_engine_junk.txt`, `themes.tsv`, `chameleon.tsv`, `fonts/`,
`open_morphology/`, `q6_ru.bin` и `q6_en.bin`. Канонические файлы лежат в
`data/public/`, `data/public/q6/` и `data/open_morphology/`. Android staging
собирает такую раскладку автоматически.

> Флаг `--data DIR`, упомянутый в выводе `help`, на практике не переключает
> каталог данных. Используйте `BETTERKB_DATA` (см.
> [troubleshooting.md](troubleshooting.md)).

## Команды CLI

`betterkb <команда> [аргументы]`; при неизвестной команде или нехватке
аргументов возвращает код 1 и подсказку.

| Команда | Описание | Пример |
|---|---|---|
| `help`, `--help`, `-h` | справка по командам | `betterkb help` |
| `version`, `--version` | версия | `betterkb version` |
| `features` | карта возможностей движка | `betterkb features` |
| `privacy` | сводка офлайн-политики | `betterkb privacy` |
| `repl` | интерактивный симулятор клавиатуры (RU) | `betterkb repl` |
| `bench [ITERS]` | in-process замеры сценариев движка (`total_ns`, `checked`) | `betterkb bench 10` |
| `dict LANG WORD` | поиск слова в частотном словаре языка | `betterkb dict ru привет`, `betterkb dict en hello` |
| `suggest LANG PREFIX` | префиксные подсказки (до 8) | `betterkb suggest en hel` |
| `next LANG TEXT...` | предсказание следующего слова после `TEXT` (изученные пары, публичные Q6-модели, частотные словари) | `betterkb next ru "я "`, `betterkb next en "hello "` |
| `swipe LANG WORD` | синтезирует идеальную траекторию и декодирует её (`ru`, `en`) | `betterkb swipe ru привет` |
| `autocorrect LANG WORD` | прогон автокоррекции (`ru`, `en`) | `betterkb autocorrect ru превет` |
| `emoji QUERY` | поиск эмодзи по ключевым словам (до 20) | `betterkb emoji heart` |
| `emoji-word WORD` | правило эмодзи-подсказки для слова из `data/public/emoji_rules.tsv` | `betterkb emoji-word кот` |
| `emoji-ml WORDS...` | нейросетевой подбор эмодзи из опционального локального ML-каталога (в публичный пак не входит) | `betterkb emoji-ml birthday` |
| `emoji-keywords QUERY` | поиск по опциональной локальной таблице ключевых слов (в публичный пак не входит) | `betterkb emoji-keywords justice` |
| `themes` | список открытых тем (`key<TAB>name`) | `betterkb themes` |
| `theme NAME` | цвета темы по имени/ключу | `betterkb theme "Catppuccin Mocha"` |
| `fonts` | список открытых шрифтов | `betterkb fonts` |
| `font NAME` | путь и метаданные одного шрифта | `betterkb font "Manrope Medium"` |
| `languages` | реестр 49 языковых кодов (`tag`, имя, направление, словарь, источник) | `betterkb languages` |
| `layout LANG` | раскладка языка или специальной клавиатуры (`ru-phonetic`, `symbols`, `numbers`, `number-pad`) | `betterkb layout de-DE`, `betterkb layout ru-phonetic` |

Примеры вывода:

```text
> betterkb dict ru привет
word: привет
count: ...
cost: ...
rare: ...
spelling: ...
index: ...

> betterkb swipe ru привет
text: Привет 
0. привет

> betterkb autocorrect ru превет
input: превет
output: привет
changed: true
```

Полный список кодов языков и их раскладок показывает `betterkb languages`.
Реестр содержит 49 кодов с алфавитами, раскладками и RTL-флагами. Публичные
частотные словари в `data/public/` покрывают `ru` и `en` (включая варианты
`en-*`); для остальных кодов доступны `languages` и `layout`, а `dict`,
`suggest` и `next` требуют соответствующий частотный файл в активном каталоге
данных. `swipe` и `autocorrect` поддерживают `ru` и `en`.

## REPL

Запуск: `blood run -- repl` (из `app/betterkb`) или `build\betterkb.exe repl`
(из корня). Приглашение `betterkb>`; `quit` — выход.

```text
betterkb> type привет
text: Привет|
candidates: [0] приветствую [1] приветик ... [5] 👋
betterkb> key space
text: Привет |
candidates: [0] я [1] это [2] ребята
betterkb> swipe кот
text: Привет кот |
candidates: [0] кот [1] крот
betterkb> choose 1
text: Привет крот |
betterkb> revert
text: Привет |
betterkb> flick right
text: Привет. |
```

### Команды REPL

| Команда | Действие |
|---|---|
| `type ТЕКСТ` | ввести текст как с клавиатуры |
| `text` | показать текущий текст и состояние (как `status`) |
| `key ИМЯ` | нажатие клавиши (`space`, `⌫`, `⏎`, `⇧`, `123`, `ABC`, ...) |
| `tap X Y` | тап по координатам в раскладке |
| `swipe СЛОВО` | свайп-набор по идеальной траектории |
| `choose N` | выбрать N-го кандидата |
| `next` / `prev` | следующий/предыдущий кандидат (циклически) |
| `lang ru\|en` | сменить язык |
| `mode letters\|numbers\|symbols` | режим раскладки |
| `theme [ИМЯ]` | показать или сменить открытую тему |
| `settings` | показать настройки |
| `set KEY on\|off` | изменить настройку |
| `undo` / `redo` | отмена/повтор |
| `revert` | откатить последнюю автозамену/свайп |
| `left` / `right` / `wordleft` / `wordright` / `home` / `end` | перемещение курсора |
| `select all\|left\|right` | выделение текста |
| `copy` / `cut` / `paste` | буфер обмена |
| `flick left\|right` | свайп по пробелу (удаление слова / пробел или `. `) |
| `delete` / `del` | удалить символ |
| `block WORD` / `add WORD` | заблокировать слово / добавить в пользовательские |
| `emoji QUERY` | поиск эмодзи |
| `ext list\|toggle KEY` | расширения: список / переключение |
| `launcher list\|add LABEL\|COMPONENT\|remove COMPONENT` | ярлыки лаунчера |
| `clipboard` | история буфера обмена |
| `clear` | очистить текст |
| `status` | текущее состояние |
| `help` | справка REPL |
| `quit` / `exit` | выход |
