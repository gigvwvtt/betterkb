# Архитектура backend

Backend состоит из трёх Blood-пакетов workspace: `pkg/kb` (движок),
`app/betterkb` (CLI и REPL) и `app/betterkb-mobile` (C ABI для Android).
Публичные namespace'ы `kb.*`, `betterkb` и `betterkb_mobile` остаются
контрактом для приложений, тестов и JNI. Вложенные каталоги организуют
исходники по темам; `blood` обходит их автоматически, а `*_tests.blood` и
`tests/` не попадают в собираемые бинарники.

## Точки входа

| Точка входа | Что делает |
|---|---|
| `app/betterkb/main.blood` | Разбор глобальных опций `--log`, `--log-file`, `--data` (флаг пропускается, каталог задаёт `BETTERKB_DATA`), help, version, features, privacy, REPL и вызов `dispatch_command`. |
| `app/betterkb/cli/commands.blood` | Диспетчер команд: `dict`, `suggest`, `next`, `swipe`, `autocorrect`, `emoji`, `themes`, `fonts`, `languages`, `layout`, `bench`, `bench-interaction`, `eval`, `prepare-corpus`, `gen-ngrams`, `check-public-assets`, `gen-public-pack`. |
| `app/betterkb/cli/public_pack_commands.blood` | `check-public-assets --verify` и `gen-public-pack --sources-dir`. |
| `app/betterkb/cli/gen_ngrams_commands.blood` | Сборка BKLM v1/v2/v3 модели из подготовленного текста. |
| `app/betterkb/cli/prepare_corpus_commands.blood` | Потоковая подготовка TSV Tatoeba, атрибуции и метаданных. |
| `app/betterkb-mobile/mobile.blood` | `Engine` с `Keyboard` и последним `ui_text` для дельты. |
| `app/betterkb-mobile/ffi/*.blood` | Экспорты `@export("bkb_*")`: lifecycle, input, candidates, dictionary, controls, io, logging. |
| `pkg/kb/keyboard/state.blood` | `Keyboard` и публичные типы `kb.keyboard`. |
| `pkg/kb/keyboard/input_policy.blood` | Политика `InputType`, auto-caps, начало предложения, сдвиг регистра и сброс временных режимов символов/цифр на новом поле (`set_input_for_field`). |
| `pkg/kb/keyboard/loading.blood` | Загрузка `Keyboard` с диска (`load`, `load_lazy`, `load_lazy_timed`), ленивые ресурсы (`ensure_language_lazy`, `ensure_q6`), `trim_memory`, выгрузка прежнего языка после успешного `switch_language`, применение `state.txt`. |
| `pkg/kb/keyboard/memory.blood` | `Keyboard.memory_report`, форматирование отчёта и debug-событие `engine.memory` для CLI `memory`, переключений и trim. |

Поток desktop-версии:

```text
data_dir -> kb.keyboard.load -> Keyboard -> CLI / REPL / bench / eval
```

Каталог данных определяется переменной `BETTERKB_DATA`, затем подготовленным
каталогом `data` в текущей папке, fallback `data/public`, затем `../../data`
и `../../data/public`. В корне каталога данных лежат
публичные файлы: `ru_frequency.txt`, `en_frequency.txt`, таблицы emoji,
акцентов, языков, расширений и junk-токенов, `themes.tsv`, `chameleon.tsv`,
`fonts/`, `open_morphology/` и модели `q6_ru.bin`, `q6_en.bin`. Канонические
исходники лежат в `data/public/`, `data/public/q6/` и
`data/open_morphology/`.

Поток Android:

```text
data/public + data/public/q6 + data/open_morphology + open assets
  -> Gradle syncEngineAssets / syncLicenseAssets / generateEngineDataManifest
  -> assets/data, assets/data/engine_manifest.tsv и assets/licenses
  -> EngineData (ленивые группы по манифесту) -> filesDir/engine-data
  -> bkb_open (load_lazy_timed, Q6 без загрузки) -> libbetterkb_core.so
  -> фоновая задача startup_q6: ensureForStartupQ6 + bkb_ensure_q6
  -> bkb_state / bkb_fast_delta / bkb_fast_state или команды ввода
```

JSON-состояние и раскладку формирует `app/betterkb-mobile/json/*` через
`std.json.Writer` и `std.json.encode`. C ABI преобразует аргументы и вызывает
движок; быстрый путь тапа возвращает префиксную дельту текста.

## Карта `pkg/kb`

```text
pkg/kb/
  package.blood
  text/        text, lang, accents
  layout/      layout, layout_builders; row_logic/{text,filters,ranking}
  dictionary/  dictionary, storage, indexes, memory, word_index, parse,
               load_store, load_lines, dictionary_load, dictionary_suggest,
               edit_distance, blocked, learn_guard, transfer, yo_display
  nextword/    nextword, nextword_predict, nextword_learned, ngram_store,
               en_next
  context_lm/  tokenize, format, generate, runtime
  morphology/  morphology
  config/      settings, themes, extensions, persist, launcher, privacy
  assets/      fonts, languages
  editor/      editor, editor_ops, clipboard
  keyboard/    state, input_policy, loading, candidates, spatial, fuzzy_prefix,
               prediction, context_fix, previous_word, typing, autocorrect,
               tap_bias, tap_geometry, noise_habits, autocorrect_scoring,
               autocorrect_policy, autocorrect_costs, autocorrect_guards,
               autocorrect_safety_guard, autocorrect_prefix, autocorrect_morphology,
               autocorrect_phrases, autocorrect_search,
               row_rules, editing, gestures, picker, dictionary_ops,
               blocked_sync, learning, autolearn_store, history, clipboard, preferences
  emoji/       emoji
  logging/     logging, metrics, observability, file_sink, std_log
  eval/        autocorrect_corpus, autocorrect_scorecard, swipe_corpus,
               swipe_scorecard, spatial_noise_eval, noise_sweep, tap_bias_eval,
               tap_geometry_eval, noise_habits_eval,
               heldout_corpus, nextword_eval, morphology_cases,
               hard_negative_attr,
               unified_scorecard, timing, golden, golden_snapshots,
               fixtures/
  public_pack/ public_pack, generate, authored_data
  corpus_prep/ corpus_prep, tatoeba.lock
```

### Контекстная модель

`pkg/kb/context_lm` реализует контракт BKLM v1/v2/v3: токенизацию, канонические
ключи, детерминированный held-out split, подсчёт униграмм, биграмм и триграмм,
прунинг, квантизацию и бинарный формат. Runtime загружает `q6_ru.bin` и
`q6_en.bin` из каталога данных, проверяет заголовок, метаданные и CRC-32 и
оценивает кандидатов по униграммам, биграммам и триграммам с явным backoff.
Runtime не разворачивает модель в `Vec<str>` и `Vec<u64>`: словарь хранится
front-coded байтами с restart-смещениями и декодируется по требованию, id
используют `u16` до 65 535 суммарных id и `u32` для больших моделей, стоимости
v2/v3 остаются `u8` (v1 сохраняет q16), а контексты триграмм хранятся двумя
уровнями (`w1` + `w1_offsets` + `w2`). Код разделён на `runtime.blood`
(публичная загрузка/API), `runtime_compact.blood` (типы и память),
`runtime_vocab.blood` (front-coded словарь), `runtime_decode.blood`
(компактный декодер BKLM v1/v2/v3) и `runtime_score.blood` (контекст, скор и
подсказки); формат файла не меняется. Подробности в
[context-lm-format.md](context-lm-format.md) и
[context-lm-runtime.md](context-lm-runtime.md).

`kb.keyboard.loading.ensure_q6` загружает модель по требованию и кэширует
результат на сессию. `load_lazy` не читает Q6 на старте, `load` пытается
загрузить оба языка. При выключенном `context_model` файл не читается.
Успешный `switch_language` сразу выгружает словарь, next-word и Q6 прежнего
языка, сохраняя пользовательские слова и выученные пары; `trim_memory`
выгружает неактивный язык и emoji-индекс. Ошибка загрузки модели не блокирует
смену языка и не меняет обычный путь предсказания. `betterkb memory [ru|en]`
печатает retained-байты словаря и Q6 по ёмкостям массивов; устройство
представления и план компактного формата описаны в
[memory-architecture.md](memory-architecture.md).

`pkg/kb/keyboard/prediction.blood` вызывает `apply_context_model` после
обычных кандидатов следующего слова. Модель добавляет свои продолжения и
сортирует оставшиеся кандидаты по вероятности Q6; слова из пользовательского
словаря, выученные пары и пользовательские n-граммы сохраняют приоритет.
Заблокированные слова отфильтровываются до попадания в строку. В incognito
скоринг остаётся только чтением и не сохраняет текст.

### Логирование и метрики

`pkg/kb/logging` содержит уровни `debug/info/warn/error`, `key=value`
формат, ограниченный кольцевой буфер `Log`, bounded `Metrics`, ротируемый
`FileSink`, конфигурационный seam `ObservabilityConfig` и адаптер
`std_log.blood`.

Адаптер `pkg/kb/logging/std_log.blood` реализует `std.Log` поверх `Log`.
Новый код может вызывать `std.Log.debug/info/warn/error`, открывать
`std.Log.span`/`with_span` и передавать borrowed `std.log.Field`. Адаптер
преобразует события в тот же `key=value` формат, пишет в тот же буфер и
метрики и не требует дополнительных capabilities. `StdLogSink` является
shared-хэндлом на время операции; `std.Log` не хранится внутри `Keyboard` и
`std.hot` состояния. Тесты используют `std.Log.Sim` и
`std.sim.Log` без production-drain.

`Keyboard.log` остаётся явным seam. CLI включает лог через `--log LEVEL` и
`--log-file PATH`, Android FFI экспортирует `bkb_set_log`,
`bkb_log_pending`, `bkb_log_drain`, `bkb_metrics_enable`,
`bkb_metrics_clear`, `bkb_metrics_snapshot`. Release-сборки остаются
тихими. Формат строк, ротация, экспорт и анализатор описаны в
[logging.md](logging.md).

### Клавиатура и ввод

`pkg/kb/keyboard` делит интеграцию по ответственностям:

- `state` хранит типы, поля `Keyboard`, раскладку и состояние сессии;
  `input_policy` изолирует `InputType`, caps-политику, регистр замен и сброс
  временного режима symbols/numbers при переходе в новое поле ввода с
  сохранением выбранного режима внутри того же поля.
- `loading` читает данные и применяет сохранённое состояние. `load` синхронно
  грузит словари обоих языков, опциональные модели и вспомогательные таблицы;
  `load_lazy`/`load_lazy_timed` стартуют Android и парсят только активный
  язык, оставляя неактивный словарь, emoji-индекс и Q6 до востребования.
  `ensure_dict`, `ensure_next_model`, `ensure_language_lazy`, `ensure_q6`,
  `ensure_emoji_index`, `ensure_language` и `switch_language` догружают
  ресурсы. При ошибке загрузки
  словаря возвращается `false`, прежний язык остаётся активным, а в debug-лог
  пишется `resource.load_failed`. `trim_memory` выгружает неактивные ресурсы,
  сохраняя пользовательские слова, выученные пары и настройки.
- `candidates` строит строку: точный префикс, fuzzy-дополнения, исправления,
  split и реранк. `spatial` ищет fuzzy-кандидатов по length-бакетам с маской
  букв и DP по геометрии. `fuzzy_prefix` добавляет typo-tolerant дополнения
  поверх точного префикса при слабом точном результате и ограничивает их
  лимитами быстрой строки и popover. `refresh_candidates` считает до 6
  кандидатов, `expand_candidates` по требованию раскрывает до 20.
- `prediction` отвечает за следующее слово для RU и EN, learned-пары,
  пользовательские n-граммы и интеграцию Q6. `context_fix` предлагает замену
  предыдущего слова без немедленной правки текста. `row_rules` адаптирует
  правила `kb.row_logic` к `Keyboard`, логируя решения под `Debug`.
- `typing` обрабатывает нажатия, пунктуацию, пробел и double-space.
  `autocorrect` оркестрирует замену: `autocorrect_costs` считает стоимость
  правок, `autocorrect_phrases` проверяет многословные ограничения,
  `autocorrect_guards` связывает проверки с моделью, `autocorrect_prefix`
  сохраняет русский префикс `вы-` (не даёт заменить слово антонимом),
  `autocorrect_policy` применяет порог уверенности, `autocorrect_search`
  генерирует кандидатов.
  `autocorrect_morphology` подключает keep-only защиту морфологии на
  unknown-пути, поэтому допустимые редкие формы не переписываются, а обычные
  опечатки по-прежнему исправляются.
- `editing` отвечает за backspace/enter, undo/redo, trackpad, выделение,
  курсор и синхронизацию текста из хоста. `history` хранит rollback-квитанции
  коммитов и обратимые изменения выбора, learned-пар и n-gram стора.
  `gestures` обрабатывает свайпы, side-flick и цикл пунктуации.
  `picker` выбирает кандидата и циклит строку. `previous_word` хранит
  альтернативы уже введённого слова.
- `dictionary_ops` меняет пользовательские, выученные и заблокированные слова.
  `blocked_sync` инвалидирует кандидатов, свайп, previous-word, context-fix и
  pending-learn после изменения blocked-лексикона и очищает заблокированные
  слова из learned-пар, per-locale n-gram стора и pending-очереди n-граммов
  при блокировке, загрузке состояния и undo/redo. `learning` ведёт очередь
  отложенного автозаучивания; `autolearn_store` добавляет opt-in буфер
  повторного свидетельства и повышение слов в user-словарь.
  `pkg/kb/keyboard/noise_habits.blood` и `noise_habits_tests.blood` добавляют
  opt-in адаптивные привычки шума касаний: агрегатные моменты осей X/Y и
  затухающие счётчики принятых/отменённых исправлений, консервативное
  усиление пространственного gate без ослабления холодного пути, очистка
  приватности/смены раскладки/trim/state load, undo/redo откат снимка и
  debug-логи/метрики. `clipboard` и
  `preferences` изолируют историю буфера и настройки, темы и расширения.

`pkg/kb/dictionary` разделён на типы и операции (`dictionary`), компактное
хранение арены слов, кодов, частот и масок (`storage`), плоские CSR-индексы с
пользовательским оверлеем (`indexes`), отчёт о памяти (`memory`),
open-addressed индекс (`word_index`), парсер строк и публичную формулу веса
(`parse`), накопление записей и LUT весов (`load_store`), быстрые строковые
загрузчики (`load_lines`), оркестрацию загрузки и таблицу `ё`
(`dictionary_load`), edit distance (`edit_distance`), префиксные и
fuzzy-подсказки (`dictionary_suggest`), блокировку (`blocked`), порог обучения
(`learn_guard`), `ё`-отображение (`yo_display`) и JSON export/import на
`std.json` (`transfer`). Словарь хранит слова в общей байтовой арене, коды
букв в `u8` (или `u16` для больших алфавитов), веса публичных файлов через
LUT, а индексные гриды как плоские CSR-пары; поведение и golden-выводы
сохранены.

`pkg/kb/morphology` не имеет побочных эффектов: авторские правила RU/EN,
парсер таблиц, компактные BKMS v1/v2 hash-фильтры (RU отдельно хранит whole words и стемы) и no-op при отсутствии или
порче данных. Runtime загружает данные из `open_morphology/` в каталоге
данных.

`pkg/kb/swipe` делит геометрию и жест (`geometry`, `gesture`), форму слова и
ошибку (`shape`), сглаживание и rescue (`smoothing`, `rescue`), кандидатов
(`matcher`) и ранжирование (`ranking`).

`pkg/kb/config` хранит ключи и значения по умолчанию (`settings`), 16
открытых/оригинальных тем, системную тему и палитру (`themes`), расширения
(`extensions`), формат
`state.txt` (`persist`), лаунчер (`launcher`) и офлайн-политику (`privacy`).
Флаг `context_model` входит в `Settings` и `BOOL_KEYS`, по умолчанию включён
и сохраняется как `setting<TAB>context_model<TAB>1|0`.

`pkg/kb/layout` отделяет геометрию (`layout`) от описаний раскладок
(`layout_builders`). `pkg/kb/editor` делит базовый буфер (`editor`) и
операции с историей и буфером обмена (`editor_ops`, `clipboard`).
`pkg/kb/emoji` содержит публичный каталог, индекс ключевых слов и
авторские русские правила.

### Публичные данные и оценка

`pkg/kb/public_pack` генерирует `data/public/` и проверяет manifest, SHA-256,
размеры, allowlist лицензий, запрещённые имена, хэши и содержимое, а также
опциональный пакет `data/public/q6/`. `pkg/kb/corpus_prep` потоково готовит
Tatoeba TSV, атрибуции и метаданные. Политика и команды описаны в
[public-data-pack.md](public-data-pack.md), [q6-public-data.md](q6-public-data.md)
и [clean-room.md](clean-room.md).

`pkg/kb/eval` содержит локальные детерминированные корпуса и scorecard для
autocorrect, свайпа, touch-noise, next-word, golden-снимков, timing и единого
отчёта. CLI-команда `betterkb eval` выводит отчёт, проверяет или обновляет
golden-файлы и печатает тайминги загрузки. Описание и workflow в
[eval.md](eval.md).

## Границы и расширение

- Новый код движка кладите в тематическую папку `pkg/kb/*` с существующим
  namespace, чтобы не менять публичные вызовы CLI, mobile и тестов.
- Внутренний помощник можно оформить как `priv fn` в том же namespace.
  Приватный метод структуры остаётся в своём файле.
- Новый C ABI метод добавляйте в подходящий `app/betterkb-mobile/ffi/*.blood`
  с `@export("bkb_*")`, затем в `betterkb_jni.c`, `NativeEngine.java` и
  `Engine.java`. Сигнатуры и JSON-поля меняйте синхронно с Android-слоем.
  Экспорты логирования и drain живут в `ffi/logging.blood`.
- Диагностические события пишите через `kb.logging` или через адаптер
  `std.Log` на границе вызова, проверяя уровень до форматирования. Не
  добавляйте чувствительный текст в release-логи. Метрики ведите через
  ограниченный каталог имён `Metrics`.
- JSON-поля и порядок ключей задают `app/betterkb-mobile/json/state.blood`,
  `layout.blood`, `themes.blood` и `writer.blood` (`json_quote` использует
  `std.json.encode`; построители используют `std.json.Writer`). Другие
  модули также используют `std.json.Writer`, `std.json.Doc` и
  `std.json.encode` вместо ручных JSON-построителей.
- Новые публичные данные добавляйте только по правилам
  [clean-room.md](clean-room.md): источник, ревизия, SHA-256, лицензия из
  allowlist, changes, manifest и проверка.
- Тесты кладите рядом с модулем в `*_tests.blood` или в `tests/` пакета с тем
  же namespace. `blood test` находит их в подпапках.

## Проверка

```bash
blood check
blood test
blood lint
python3 tools/smoke_cli.py ./build/betterkb
python3 tools/gen_morphology_data.py --verify
./build/betterkb check-public-assets --verify
python3 tools/android_e2e.py --self-test
python3 tools/bench_engine.py --self-test
python3 tools/pull_debug_logs.py --self-test
```

Сборка CLI и APK описана в [build.md](build.md). Карта Android-слоя в
[android-architecture.md](android-architecture.md).
