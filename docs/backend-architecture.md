# Архитектура backend

Backend состоит из трёх Blood-пакетов workspace: `pkg/kb` (движок),
`app/betterkb` (CLI и REPL) и `app/betterkb-mobile` (C ABI для Android).
Публичные namespace'ы (`kb.*`, `betterkb`, `betterkb_mobile`) остаются
контрактом для приложений, тестов и JNI. Папки внутри пакетов это модульная
организация исходников, а не новые пакеты: `blood` обходит вложенные каталоги
автоматически, а `*_tests.blood` и `tests/` не попадают в собираемые бинарники.

## Точки входа

| Точка входа | Что делает |
|---|---|
| `app/betterkb/main.blood` | `main`, разбор `--data`, help/version/features/privacy/repl и вызов `dispatch_command` |
| `app/betterkb/cli/commands.blood` | `dispatch_command`; обработчики `dict`/`suggest`/`next`/`swipe`/`autocorrect` в `dict_commands.blood`, `emoji*`/`themes`/`fonts`/`languages`/`layout` в `catalog_commands.blood`, `bench` в `bench.blood`, `eval` в `eval_commands.blood` |
| `app/betterkb-mobile/mobile.blood` | `Engine` с `Keyboard` и последним `ui_text` для дельты |
| `app/betterkb-mobile/ffi/*.blood` | Экспорты `@export("bkb_*")`: lifecycle/state, input, candidates, dictionary, controls |
| `pkg/kb/keyboard/state.blood` | `Keyboard` и публичные типы `kb.keyboard` |
| `pkg/kb/keyboard/input_policy.blood` | Политика `InputType`, auto-caps/sentence start и регистр замен |
| `pkg/kb/keyboard/loading.blood` | Загрузка `Keyboard` с диска (`load`/`load_lazy`), ленивые словарь/модель/emoji-индекс и `trim_memory`, применение `state.txt` |

Поток desktop: `data/` -> `kb.keyboard.load` -> `Keyboard` -> CLI/REPL/bench.
Поток Android: `data/` (assets) -> `bkb_open` (`load_lazy`) ->
`libbetterkb_core.so` -> `bkb_state`/`bkb_fast_delta`/`bkb_fast_state` или
команды ввода. JSON строят `app/betterkb-mobile/json/*`, C ABI оставляет
только разбор аргументов и вызовы движка.

## Карта `pkg/kb`

```text
pkg/kb/
  package.blood
  text/        text, lang, accents
  layout/      layout, layout_builders; row_logic/{text,filters,ranking}
  dictionary/  dictionary, word_index, dictionary_load, dictionary_suggest,
               blocked, learn_guard, transfer
  nextword/    nextword (RNW2), nextword_predict, nextword_learned,
               ngram_store (per-locale user n-grams + pending writes),
               en_next (nwpv3)
  swipe/       geometry, gesture, shape, smoothing, matcher, rescue,
               ranking
  emoji/       emoji, ml_data, ml_net
  morphology/  morphology (RU/EN keep-only suffix/hyphen/yo/possessive
               guards, rule parser, BKMS compact public lexicon filters)
  config/      settings, themes, extensions, persist, launcher, privacy
  assets/      jet, fonts, languages
  editor/      editor, editor_ops, clipboard
  keyboard/    state, input_policy, loading, candidates, spatial, fuzzy_prefix,
               prediction, context_fix, previous_word, typing, autocorrect,
               autocorrect_policy, autocorrect_costs, autocorrect_guards,
               autocorrect_morphology, autocorrect_phrases, autocorrect_search,
               row_rules,
               editing, gestures, picker, dictionary_ops, blocked_sync,
               learning, history, clipboard,
               preferences
  logging/     logging (levels, fields, bounded Log ring + metrics),
               metrics (bounded counters/histograms), observability
               (sink/level config seam), file_sink
  eval/        autocorrect_corpus, autocorrect_scorecard, swipe_corpus,
               swipe_scorecard, spatial_noise_eval, noise_sweep,
               heldout_corpus, nextword_eval, unified_scorecard,
               timing, golden, golden_snapshots, fixtures/ (local evaluation)
```

`pkg/kb/logging` — структурированный debug-лог: уровни `debug/info/warn/error`,
`key=value` поля, ограниченный кольцевой буфер `Log` и ротируемый `FileSink`.
Лог выключен по умолчанию; при выключенном логгере горячие пути платят только
проверку `Log.wants` до форматирования. `Log` также владеет ограниченным
`Metrics` (счётчики/гистограммы `count/min/max/sum/avg` по `src.event`,
`metrics.dropped` при переполнении каталога имён); `observability.blood`
фиксирует структурированный конфиг будущих sink'ов/уровней. `Keyboard.log` —
явный seam для ядра; CLI включает его опциями `--log LEVEL` и `--log-file PATH`,
Android FFI — экспортами `bkb_set_log`, `bkb_log_pending`, `bkb_log_drain`,
`bkb_metrics_enable`, `bkb_metrics_clear`, `bkb_metrics_snapshot`
(существующий `perf` в JSON и ABI не меняются). Полное описание формата,
ротации, метрик, debug-экспорта и анализатора — в [logging.md](logging.md).

`pkg/kb/keyboard` делит интеграцию по ответственностям:

- `state` хранит типы, поля `Keyboard`, раскладку и общее состояние сессии;
  `input_policy` изолирует `InputType`/caps-политику, `sentence_start`, сдвиг и
  регистр замен.
- `loading` единственный читает файлы данных и применяет сохранённое состояние.
  Контракт загрузки: `load` синхронно парсит оба словаря, обе next-word модели,
  emoji-индекс ключевых слов и вспомогательные таблицы; `load_lazy` (старт
  Android) парсит только словарь и next-word модель активного языка, оставляя
  неактивный язык и emoji-индекс невыгруженными. `ensure_dict`/`ensure_next_model`
  (публичная обёртка) и `ensure_emoji_index` догружают ресурс по требованию, а
  `switch_language`/`ensure_language` синхронно грузят словарь и модель и только
  затем меняют язык; при ошибке загрузки возвращается `false`, прежний язык и
  его словарь остаются активными, а в debug-лог уходит
  `resource.load_failed` (пустой словарь никогда не используется для
  подсказок). При загрузке неактивного словаря в него переносятся уже
  накопленные user-записи (из `state.txt`/ручного словаря). `trim_memory`
  помимо истории/кэшей выгружает неактивный словарь (сохраняя только
  user-записи), неактивную next-word модель и emoji-индекс; активный язык
  остаётся готов, а выгруженное перезагружается по требованию; выученные пары,
  пользовательские слова и настройки не теряются.
- `candidates` строит строку кандидатов: prefix, fuzzy, corrections, split и
  реранк. `spatial` ищет fuzzy-кандидатов по length-бакетам с маской букв,
  проверкой счётчиков символов и ограниченным DP по геометрии клавиш.
  `fuzzy_prefix` — отдельный источник typo-tolerant дополнений поверх общих
  `by_prefix2`-бакетов: DP-строки по уровням префикса с бюджетом правок и
  layout-weighted стоимостью из геометрии активной раскладки, свободный
  суффикс после введённого префикса, жёсткие лимиты бакетов/сканирования и
  `FuzzyPrefixTrace` со счётчиками. `candidates` вызывает его только при
  слабом точном префиксе (<5 кандидатов), добавляет результат после точных
  кандидатов; при наличии точных слотов оставляет для fuzzy не более 2 в
  быстрой строке и 4 в popover, а без точных кандидатов ограничивает их
  общим лимитом строки/popover. Fuzzy не обходит точное дополнение или
  принятый autocorrect. `refresh_candidates` считает быструю строку (до
  `FAST_PREDICTION_CANDIDATES` = 6), а `expand_candidates` по требованию
  пересчитывает полный упорядоченный список до `MAX_PREDICTION_CANDIDATES` = 20
  из текущего слова/контекста и выставляет `candidates_expanded`; тот же
  признак входит в JSON состояния. Любой новый ввод, смена языка/режима,
  blocked-инвалидация или deferred refresh сбрасывают expanded и возвращают
  быстрый лимит; повторный expand на уже раскрытом списке — дешёвый no-op.
  `prediction` отвечает за next-word для RU и EN. `context_fix`
  предлагает замену предыдущего слова без немедленной правки текста.
  `row_rules` — тонкий production-адаптер к `kb.row_logic`: сопоставляет
  `Keyboard` с входами правил, логирует решения под `Debug` через
  `src=row_rules ev=decision` (rule/selected/index/count) и держит узкие
  границы. `enforce` применяется к верху swipe/кандидатной строки
  (`enforce_row_top`, только learned-choice и blocked-fallback) и к явному
  выбору пользователя (`enforce_selection`, cleanup-уровень: blocked/junk с
  `close_alternative` через `junk-alt`); остальные агрессивные правила Wave
  (`valid`/`split`/буквенные) не включаются на ручном выборе, чтобы не
  ломать осознанный выбор кандидата. `context_choice` вызывается для
  OOV-набранного слова в коммите (`autocorrect` неизвестное слово) и при
  выборе подсказки, когда верх строки не является реальным словом.
  `entry_in_text` + `with_text_spelling` синхронизируют регистр/написание
  записи строки с текстом после коммита и при cycle предыдущего слова.
  Порядок `candidates`/`picker`/`gestures`: blocked-фильтр и exact-first
  fuzzy остаются после rerank; `enforce_row_top` не может вернуть
  заблокированное слово; история коммитов и `blocked_sync` не меняют
  контракт.
- `typing` обрабатывает нажатия, пунктуацию, пробел и double-space, `autocorrect`
  отвечает за замену текущего слова, а `editing` за backspace/enter, undo/redo,
  trackpad, выделение, курсор и синхронизацию текста из хоста. `autocorrect` —
  тонкая оркестрация: `autocorrect_costs` владеет чистым edit-class cost model
  (proximity, omission, вставка, transposition, substitution, apostrophe/hyphen
  omission, space, completion, terminal multi-word, exact-match boost и
  case/accent/digraph штрафы) и даёт признаки для rerank и confidence;
  `autocorrect_phrases` владеет чистыми multi-word guard'ами (минимальная длина,
  consecutive single-letter, лимит space-правок, weak language, next-word
  evidence, RU preposition/prefix split) и quote-aware границами слова с
  reattach хвостовых кавычек без дублирования внутреннего апострофа;
  `autocorrect_guards` связывает эти проверки с клавиатурой и next-word
  моделью, `autocorrect_policy` применяет стоимость правок и confidence гейт,
  `autocorrect_search` остаётся генерацией кандидатов.
  `pkg/kb/morphology` — чистый keep-only модуль без побочных эффектов:
  `morphology.blood` держит авторские RU/EN правила (окончания, суффиксы,
  притяжательные/сокращения, дефис/частицы, `ё`), парсер таблиц и компактных
  BKMS v1 hash-фильтров, а также no-op при отсутствии/порче данных.
  `autocorrect_morphology` — тонкий мост, выбирающий активный словарь и язык;
  `autocorrect` применяет защиту только на unknown-пути (и для non-letter
  форм), сохраняя прежние исправления; одно-стемовые опечатки вроде
  `occured -> occurred`/`runing -> running` разрешены, обычные опечатки не
  блокируются. Данные лежат отдельно в `data/open_morphology/` (manifest +
  лицензии, strict-permissive источники), старые `data/` не трогаются. `current_word_bounds`
  использует quote-aware границы, поэтому кавычки остаются вне заменяемого
  слова. `gestures`
  отвечает за свайпы, side-flick и цикл пунктуации. `picker` выбирает кандидата
  по его типу (`CandidateKind`) и циклит строку. `previous_word` хранит
  альтернативы уже введённого слова.
- `dictionary_ops` меняет пользовательские, выученные и заблокированные слова,
  включая конечный автомат swipe-up toggle. `blocked_sync` — единый seam
  инвалидации после изменения blocked/user/learned-лексикона: синхронно чистит
  `candidates`, активную swipe-сессию, `previous_word`, `context_fix` и
  `pending_learn`, затем принудительно обновляет строку даже при
  `defer_candidates`, чтобы заблокированное слово не публиковалось из
  отложенной очереди. `learning` ведёт очередь отложенного автозаучивания.
  `clipboard` и `preferences` изолируют историю буфера и
  настройки/темы/расширения. Заблокированные слова хранятся в
  `kb.blocked.Blocked` в канонической форме (trim + lowercase, включая
  Ё/Ё и латинские акценты): блокировка идемпотентна, не плодит варианты по
  регистру, сразу применяется к кандидатам/fuzzy/autocorrect/swipe/next-word,
  удаляет совпадения из пользовательских/выученных слов обоих словарей,
  next-word пар и счётчиков learn guard, а разблокировка не воскрешает
  удалённые пользовательские слова. `persist` и mobile JSON пишут blocked
  в отсортированном порядке, а загрузка состояния прогоняет тот же seam
  инвалидации.
- `history` ведёт epoch и per-commit rollback receipts для autocorrect/swipe
  коммитов: снимок текста/разделителя и suggestion span, обратимые изменения
  `ChoiceStore`, `nextword.Learned` и `nextword.NgramStore`, проверку
  «последний коммит ещё актуален» и undo/redo/revert. `ChoiceStore`, `Learned`
  и `NgramStore` дают явные capture/apply undo-redo хуки, чтобы обучение
  откатывалось точно и только через этот шов. Любая правка текста, ручной
  выбор кандидата, смена поля/языка/incognito увеличивает epoch и сбрасывает
  устаревшие receipts. `learning` также ведёт `pending_learn` и
  `ngram_pending`: наблюдения n-граммов копятся в deferred-очереди вне
  сохраняемого стора, backspace/revert отменяют последнее наблюдение, а
  смена поля/incognito/очистка истории отменяют всю очередь. В persisted store
  попадает только результат `flush_ngram_history_writes`, который вызывается
  на границе debounced save/export (в Android — на фоновом IO-потоке), а
  незавершённый commit получает exact `NgramUndo` для последующего undo/redo.

`pkg/kb/eval` содержит локальный детерминированный корпус и scorecard для
свайпа (`swipe_corpus`, `swipe_scorecard`), autocorrect (`autocorrect_corpus`,
`autocorrect_scorecard`), held-out сплит и replay-манифест (`heldout_corpus`),
touch-noise sweep для autocorrect и кандидатов (`spatial_noise_eval`,
`noise_sweep`), next-word (`nextword_eval`), единый отчёт текст/JSON
(`unified_scorecard`), оценку загрузки in-process (`timing`) и golden-снимки
движка с check/update (`golden`, `golden_snapshots`). Всё построено только из
собственных раскладок, словарей и локально авторских данных; CLI-команда
`betterkb eval` (`app/betterkb/cli/eval_commands.blood`) печатает отчёт,
проверяет/обновляет golden-файлы и выводит тайминги загрузки. Тесты лежат
рядом с модулями в `pkg/kb/eval/*_tests.blood`. `pkg/kb/swipe/smoothing` оценивает джиттер
трассы и мягко сглаживает шумные жесты, `pkg/kb/swipe/rescue` добавляет
ограниченный fuzzy-rescue ниже основного geometric beam с порогом уверенности.

`pkg/kb/dictionary` разделён по ответственностям: `dictionary` держит типы,
индексный доступ и пользовательские слова, `word_index` — open-addressed
индекс, `dictionary_load` — разбор и загрузку частотных файлов,
`dictionary_suggest` — edit distance, префиксные и fuzzy-подсказки, rank/log
нормализация частот и проверки префиксных/составных слов.
`pkg/kb/eval` содержит локальный корпус и scorecard для autocorrect-качества
(только собственные данные и детерминированные синтетические примеры);
`phrase_cases` покрывает RU/EN hyphen, apostrophe, quote и multiword guard
семейства отдельно от базового корпуса.
`pkg/kb/nextword` делит RNW2-модель (`nextword`), контекст/предсказание
(`nextword_predict`), learned-пары с `NextWords` (`nextword_learned`) и
независимый per-locale пользовательский n-gram стор (`ngram_store`, до 4-gram).
`ngram_store` хранит ограниченные `MAX_LOCALE_NGRAMS` записи на локаль,
детерминированно вытесняет старые контексты с grace-слотами, использует
commit-clock aging/halving decay, хранит истинные знаменатели контекстов и
общий счётчик наблюдений, поддерживает точные capture/undo/redo и
детерминированную сортировку. `pending_ngram_writes` держит отложенные
наблюдения с coalescing и cancellation; `suggest_with_pending` даёт
next-word предсказанию evidence/fallback поверх flushed-стора, не меняя
оценки существующих моделей. Формат `persist`: `ngram_meta`,
`ngram_denom`, `ngram` (токены через `\t`, locale в поле); старые
`state.txt` без этих строк загружаются с пустым стором, а слишком большой
загруженный стор обрезается до границ.
`nextword_learned` хранит ограниченный per-language набор пар (до `MAX_PAIRS`),
grace-слоты для новых продолжений (`GRACE_SLOTS`), commit-clock aging и
периодическое halving decay с защитой свежих наблюдений (`DECAY_GRACE_TICKS`),
а также истинные знаменатели контекстов (`denoms`) и общий счётчик наблюдений
(`total`). `persist` пишет `learned_tick`/`learned_meta`/`learned_denom_*` и
расширенные строки пар с `seen`/`recent`; старые `learned_ru`/`learned_en`
без новых полей загружаются и выводят отсутствующие знаменатели из сумм пар.
Capture/undo/redo в `Learned` восстанавливает пары, знаменатели, `seen`,
`recent`, `tick`, `clock` и `total` целиком.
`pkg/kb/layout` отделяет геометрию и метрики (`layout`) от описаний
раскладок (`layout_builders`), а `pkg/kb/editor` — базовый буфер от
операций удаления/истории/буфера обмена (`editor_ops`).

## Границы и расширение

- Новый код движка кладите в тематическую папку `pkg/kb/*` с существующим
  namespace (`kb.keyboard`, `kb.swipe` и т.д.), чтобы не менять публичные
  вызовы из CLI, mobile и тестов.
- Новый модуль, который нужен только внутри пакета, можно оформить как
  `priv fn` в том же namespace; приватный метод структуры `priv fn T.f`
  остаётся в своём файле.
- Новый C ABI метод добавляйте в подходящий `app/betterkb-mobile/ffi/*.blood`
  с `@export("bkb_*")`, затем в `betterkb_jni.c`, `NativeEngine.java` и
  `Engine.java`. Сигнатуры и JSON-поля не меняйте без синхронной правки
  Android-слоя. Логирующие экспорты и их drain — в `ffi/logging.blood`.
- Диагностические события ядра пишите через `kb.logging` (`k.log`) только под
  проверкой `kb.logging.Log.wants(k.log, .Debug)`; не добавляйте логи в
  `perf`-строку или JSON без необходимости и не трогайте release-путь.
  Числовые метрики — через `kb.logging.Log.metrics_observe`/`metrics_snapshot`
  (или `Metrics` напрямую рядом с модулем) с ограниченным каталогом имён.
- JSON-поля и порядок ключей задают `app/betterkb-mobile/json/writer.blood` и
  сериализаторы `state.blood`, `layout.blood`, `themes.blood`. Общий
  `JsonWriter` держит запятые, экранирование и булевы значения в одном месте.
- Тесты кладите рядом с модулем в `*_tests.blood` (или в `tests/` пакета) с тем
  же namespace. `blood test` сам находит их в подпапках.

## Проверка

```bash
blood check --offline
blood test --offline
blood lint
python3 tools/smoke_cli.py ./build/betterkb
python3 tools/android_e2e.py --self-test
python3 tools/bench_engine.py --self-test
python3 tools/pull_debug_logs.py --self-test
```

Сборка CLI и APK описана в [build.md](build.md). Карта Android-слоя в
[android-architecture.md](android-architecture.md).
