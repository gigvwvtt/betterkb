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
2. каталог `data` в текущей рабочей папке;
3. каталог `../../data` (удобно при запуске из `app/betterkb`).

Если запускаете `build\betterkb.exe` из другой папки, задайте
`BETTERKB_DATA`:

```powershell
$env:BETTERKB_DATA = "D:\repos\personal\betterkb\data"
build\betterkb.exe dict ru привет
```

> Флаг `--data DIR`, упомянутый в выводе `help`, на практике не переключает
> каталог данных — используйте `BETTERKB_DATA` (см.
> [troubleshooting.md](troubleshooting.md)).

## Команды CLI

`betterkb <команда> [аргументы]`; при неизвестной команде или нехватке
аргументов возвращает код 1 и подсказку.

| Команда | Описание | Пример |
|---|---|---|
| `help`, `--help`, `-h` | справка по командам | `betterkb help` |
| `version`, `--version` | версия | `betterkb version` |
| `features` | карта перенесённых функций | `betterkb features` |
| `privacy` | сводка офлайн-политики | `betterkb privacy` |
| `repl` | интерактивный симулятор клавиатуры (RU) | `betterkb repl` |
| `bench [ITERS]` | in-process замеры сценариев движка (`total_ns`, `checked`) | `betterkb bench 10` |
| `dict LANG WORD` | поиск слова в словаре (49 кодов языков; `ru`/`en` и остальные) | `betterkb dict ru привет`, `betterkb dict de der` |
| `suggest LANG PREFIX` | префиксные подсказки (до 8) | `betterkb suggest en hel` |
| `next LANG TEXT...` | предсказание следующего слова после `TEXT` (RNW2 для RU, nwpv3 для EN) | `betterkb next ru "я "`, `betterkb next en "hello "` |
| `swipe LANG WORD` | синтезирует идеальную траекторию и декодирует её (`ru`, `en`) | `betterkb swipe ru привет` |
| `autocorrect LANG WORD` | прогон автокоррекции (`ru`, `en`) | `betterkb autocorrect ru превет` |
| `emoji QUERY` | поиск эмодзи по ключевым словам (до 20) | `betterkb emoji heart` |
| `emoji-word WORD` | правило `WaveEmoji` для слова | `betterkb emoji-word кот` |
| `emoji-ml WORDS...` | нейросетевой подбор эмодзи (`emoji_net_weights.bin`) | `betterkb emoji-ml birthday` |
| `emoji-keywords QUERY` | поиск по `emoji_keywords.cereal` (до 12) | `betterkb emoji-keywords justice` |
| `themes` | список всех тем APK (`key<TAB>name`) | `betterkb themes` |
| `theme NAME` | цвета темы по имени/ключу | `betterkb theme "Catppuccin Mocha"` |
| `fonts` | список шрифтов APK | `betterkb fonts` |
| `font NAME` | путь и метаданные одного шрифта | `betterkb font "Manrope Medium"` |
| `languages` | реестр 49 языковых кодов (`tag`, имя, направление, словарь, источник) | `betterkb languages` |
| `layout LANG` | раскладка языка или специальной клавиатуры (`ru-phonetic`, `symbols`, `numbers`, `number-pad`) | `betterkb layout de-DE`, `betterkb layout ru-phonetic` |

Примеры вывода:

```text
> betterkb dict ru привет
word: привет
count: 177992
cost: 0.0294
rare: false
spelling: привет
index: ...

> betterkb swipe ru привет
text: Привет 
0. привет

> betterkb autocorrect ru превет
input: превет
output: привет
changed: true
```

Полный список кодов языков для `dict`/`layout`/`next` — `betterkb languages`;
для 47 языков кроме `ru`/`en` доступны `layout`, `dict`, `suggest`, `next`
(открытые словари из `data/dicts/`), а `swipe`/`autocorrect` поддерживают
`ru` и `en`.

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
| `theme [ИМЯ]` | показать/сменить тему |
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
