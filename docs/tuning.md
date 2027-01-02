# Тюнинг и локальный адаптивный тюнер

Бэкенд тюнинга хранит типизированные параметры, пресеты, сброс и
агрегированные сигналы адаптивного тюнера. UI настроек под эти параметры
проектируется отдельно: сейчас готовы чистые API, каталог метаданных,
персистентность, FFI/JNI/Engine и наблюдаемость.

## Параметры и безопасные границы

- `pkg/kb/keyboard/tuning.blood` — `TuningConfig` (`calibration` +
  `tuner`), каталог из 54 числовых параметров, `sanitize_tuning_config`,
  пресеты и персистентные строки.
- `pkg/kb/keyboard/tuner.blood` — ограниченный локальный агрегатор сигналов.
- Булевы ключи из `TuningSettings` (Android) остаются типизированными
  `bool`-параметрами с прежними значениями по умолчанию и метками в
  `strings.xml`; числовые параметры описаны в каталоге Blood с полями
  `key`, `kind` (`int`/`float`), `group`, `subgroup`, `lang`, `bucket`,
  `unit`, `step`, `default`, `min`, `max`, `label`, `description`.

Числовые параметры — это существующий `CalibrationConfig`, разбитый на
стабильные ключи:

| Группа | Ключи | Кол-во | Границы |
|---|---|---|---|
| Длины бакетов | `calibration.short_max_len`, `medium_max_len`, `long_max_len` | 3 (`int`, шаг 1) | 3..6, 4..10, 5..16; порядок `short < medium < long` восстанавливается санитайзером |
| Пороги | `calibration.<confidence_oov\|confidence_known\|evidence_oov\|evidence_known\|margin_oov\|margin_known>.<ru\|en>.<short\|medium\|long\|extra_long>` | 48 (`float`, шаг 0.001) | confidence 0.20..0.70, evidence 0.30..0.95, margin 0.00..0.25 |
| Релифы | `calibration.elongation_confidence_relief`, `user_confidence_relief`, `elongation_margin_relief` | 3 (`float`, шаг 0.001) | 0.00..0.10 |

Значения по умолчанию совпадают с `default_calibration_config()`; без
изменений решения автокоррекции остаются прежними. Жёсткие ограничения
(`autocorrect_policy`/guards: shape, длина, spatial/url, морфология,
blocked, prefix) в параметры не входят и тюнингом не меняются.

Пресеты `strict`, `balanced`, `relaxed` меняют булевы ключи из
`TuningSettings` и числовые пороги: `balanced` равен умолчанию, `strict`
поднимает confidence/evidence на 0.05 и margin на 0.025, `relaxed` опускает
их на те же 0.05/0.025. Все результаты проходят `sanitize_calibration_config`
и `calibration_config_in_bounds`. Сброс возвращает калибровку и тюнер к
умолчанию (`strict`/`balanced`/`relaxed` определяются по текущей
калибровке; изменённая вручную конфигурация — `custom`).

## Экспериментальные механики автокоррекции

Четыре экспериментальные механики вынесены в именованные переключатели
`pkg/kb/keyboard/autocorrect_features.blood` (`AutocorrectFeatures`,
`AutocorrectFeature`):

| Флаг | Что переключает | По умолчанию |
|---|---|---|
| `deep_scan` | повторный tier-1 скан (`AUTOCORRECT_DEEP_SCAN_LIMIT`) на commit, когда поверхностный кандидат требует ≥2 обычных правок | вкл |
| `known_weak_kept` | защита известного слова ниже `AUTOCORRECT_LOG_FREQ_FLOOR` (gate `known_weak_kept`) | вкл |
| `verb_guard` | guard-only русское правило `verb_guard` для императивов на `-и` | вкл |
| `ru_yo_fold` | узкое свёртывание е/ё в spatial-поиске для кандидатов той же длины с одной соседней опечаткой | вкл |

Жёсткие защиты не входят в этот конфиг и не отключаются: форма/регистр/цифры,
короткие аббревиатуры капсом (`all_caps_abbrev`), proper-like OOV с одной
далёкой заменой гласной (`proper_like_oov`), короткие OOV с несколькими
правками и сменой длины (`short_length_edit`), URL/пути, spatial gate, потолок
стоимости, rank/frequency floor, known-valid,
защита известных морфологических форм той же парадигмы (`morph_known_keep`),
prefix, multiword, морфологическая безопасность (кроме самого правила
`verb_guard`), user-fixed, blocked, incognito и политика поля продолжают
работать при любом профиле.

Профили (`autocorrect_profile_features`):

| Профиль | `deep_scan` | `known_weak_kept` | `verb_guard` | `ru_yo_fold` | Назначение |
|---|---|---|---|---|---|
| `legacy` | выкл | выкл | выкл | выкл | исходное поведение без экспериментальных механик |
| `safe` | выкл | вкл | вкл | выкл | оставить guard-механики, выключить расширенный recall |
| `balanced` | вкл | вкл | вкл | вкл | поведение текущего dev, значение по умолчанию |

Комбинация вне профилей определяется как `custom`. Профили не меняют
числовую калибровку и булевы настройки `TuningSettings`; их можно применять
независимо от `strict`/`balanced`/`relaxed`. Сброс `reset_tuning_backend`
возвращает и калибровку, и флаги (`balanced`), и тюнер. `sanitize_tuning_config`
сохраняет валидные булевы флаги; неизвестные id отклоняются.

Решение владельца от 2027-01-02 по русским `е`/`ё`: свёрнутое равенство
считается успехом в метриках, точное восстановление `ё` (`exact_yo`,
`target_has_yo`, `kind=yo`) информативно и не блокирует приём кандидата,
ранжирование, политику или раскатку; не тратить раунд тюнинга на принуждение
`ё`.

Опциональные механики уровня `Keyboard` не входят в `TuningConfig` и по
умолчанию выключены или сохраняют `legacy`: `Keyboard.autocorrect_scoring`
(`legacy` по умолчанию), `Keyboard.autocorrect_pool` (`false`) и
`Keyboard.autocorrect_deferred_decision` (`false`, отложенное единое решение
по объединённым кандидатам staged-этапов без раннего приёма). Включайте их
только для report-only экспериментов через флаги `betterkb eval external`
и сверяйте парные CI-измерения из `docs/eval.md`. Не увеличивайте и не ослабляйте пороги/гарды без новых измерений в CI;
`test`-сплит внешнего фикстура не используется для тюнинга. Новые внешние
оценочные фикстуры (контекстные опечатки из Tatoeba held-out и расширенные
protected negatives) строго evaluation-only и не входят в production-словари,
Q6-обучение или `data/public/`.

Персистентность (`kb.persist`): только отличия от умолчания пишутся как
`feature\t<id>\t<0|1>`; старые состояния без строк `feature` загружаются с
`balanced`. Неизвестные id и некорректные значения игнорируются.

## Runtime opt-in scoring mode, variant and safety guard

`pkg/kb/keyboard/autocorrect_runtime.blood` exposes the existing opt-in
unified scoring variant and safety guard selection to the Android runtime
without changing production defaults. `Keyboard.autocorrect_scoring` stays
`legacy`, `Keyboard.autocorrect_scoring_variant` stays `default` and
`Keyboard.autocorrect_guard` stays `off`; nothing is enabled by default.

- Valid modes: `legacy`/`unified`. Valid variants: all ids accepted by
  `unified_variant_valid` (the debug Developer UI exposes the validated
  `default` and `evshort2` entries); valid guards: `off`, `oov_ratio_1_25`,
  `oov_ratio_1_5`, `oov_rival_2`, `oov_rival_4`.
- Invalid setter calls are rejected without changing state. Persisted lines
  fall back safely: unknown mode to `legacy`, unknown variant to `default`,
  unknown guard to `off`.
- Non-default values persist as `scoring\tmode\t<id>`,
  `scoring\tvariant\t<id>` and `scoring\tguard\t<id>` lines in engine state;
  default state writes no `scoring` lines. `reset_autocorrect_runtime_config`
  restores all three defaults.
- Release builds ignore stored experiment overrides: `Engine` calls the reset
  path after state load/reopen when `FeaturePolicy.allowAutocorrectExperiments`
  is false. The Developer UI section is debug-only.
- Android `AutocorrectRuntimeSettings` mirrors the ids and safe fallbacks;
  C ABI adds `bkb_set_autocorrect_scoring_mode`,
  `bkb_set_autocorrect_scoring_variant`, `bkb_set_autocorrect_guard` and
  `bkb_reset_autocorrect_runtime_config`; JNI exposes
  `nativeSetAutocorrectScoringMode`, `nativeSetAutocorrectScoringVariant`,
  `nativeSetAutocorrectGuard` and `nativeResetAutocorrectRuntime`; `Engine`
  exposes matching getters/setters and `tuning` status JSON includes
  `scoring_mode`, `scoring_variant` and `guard`.
- No promotion or default change: `evshort2` remains the recall-neutral
  report-only unified candidate and `oov_ratio_1_25` remains the guard preset
  that passed the legacy keep bar; production defaults stay Legacy.

## API

Blood (`kb.keyboard`): `tuning_catalog_json()`, `get_tuning_param()`,
`set_calibration_parameter()` (возвращает `known/clamped/applied`),
`set_tuning_value()`, `apply_tuning_preset()`, `reset_tuning_backend()`,
`detect_calibration_preset()`, `sanitize_tuning_config()`, а также
`set_autocorrect_feature()`, `apply_autocorrect_profile()`,
`autocorrect_feature_ids()`, `autocorrect_profile_ids()`,
`detect_autocorrect_profile()`, `get_autocorrect_feature()`,
`set_autocorrect_feature_value()`, `set_autocorrect_scoring_mode()`,
`set_autocorrect_scoring_variant()`, `set_autocorrect_guard_preset()`,
`reset_autocorrect_runtime_config()`, `observe_tuner_signal()`,
`set_tuner_enabled()`, `apply_tuner_config()`, `apply_tuner()`, `reset_tuner()`.
Каталог `tuning_catalog_json()` дополнительно содержит `features`
(`key`, `kind=bool`, `group`, `default`, `label`, `description`) и
`feature_profiles`.

C ABI (`app/betterkb-mobile/ffi/tuning.blood`): `bkb_tuning_catalog`,
`bkb_tuning_status`, `bkb_tuner_status`, `bkb_set_tuning`,
`bkb_set_autocorrect_feature`, `bkb_apply_autocorrect_profile`,
`bkb_set_autocorrect_scoring_mode`, `bkb_set_autocorrect_scoring_variant`,
`bkb_set_autocorrect_guard`, `bkb_reset_autocorrect_runtime_config`,
`bkb_apply_tuning_preset`, `bkb_reset_tuning`, `bkb_set_tuner_enabled`,
`bkb_tuner_apply`, `bkb_tuner_reset`.

Android (`Engine`): `tuningCatalog()` → `List<TuningParam>`,
`tuningParam(key)`, `tuningValues()`, `tuningValue(key)`,
`tuningPreset()`, `tunerStatus()` → `TunerStatus`, `setTuningValue(key,
value)`, `setAutocorrectFeature(key, on)`, `applyAutocorrectProfile(id)`,
`autocorrectFeatureEnabled(key)`, `autocorrectFeatureProfile()`,
`applyTuningPreset(id)`, `resetTuning()`,
`applyCalibrationPreset(id)`, `resetCalibrationTuning()`,
`setTunerEnabled(bool)`, `applyTuner()`, `resetTuner()`. Полный снимок
состояния содержит объект `tuning` (`preset`, `feature_profile`, `features`,
`values`, `tuner`); `bkb_tuning_status`/`bkb_tuner_status` дают те же данные
отдельно. В debug-сборке Developer-раздел настроек показывает профиль и
четыре переключателя; release-сборка не показывает их и принудительно
использует `balanced` (`FeaturePolicy.allowAutocorrectExperiments(false)`),
игнорируя импортированные переопределения.

Персистентность идёт через `state.txt` (`kb.persist`): строки
`tuning\t<key>\t<value>` пишутся только для отличий от умолчания, тюнер —
одной строкой `tuner\t...` только при ненулевом/включённом состоянии.
Старые состояния без этих строк загружаются с умолчаниями; неизвестные
ключи игнорируются.

## Локальный адаптивный тюнер

Тюнер выключен по умолчанию и является полным no-op, пока его явно не
включат через `set_tuner_enabled`/`bkb_set_tuner_enabled`. Он считает только
агрегаты: `accepted_correction`, `manual_pick`, `undo`, `revert`,
`backspace_after_commit`. Сырой ввод, слова, кандидаты и буфер не
сохраняются и не логируются; сеть не используется.

Приватность: сигналы не принимаются в incognito и при выключенном
`allows_learning` (включая `IME_NO_PERSONALIZED_LEARNING` и
парольные/нетекстовые поля); включение incognito или переход в поле без
обучения очищает окно счётчиков. Приватные флаги и `flag_incognito` не
входят в каталог тюнинга и не меняются пресетами/сбросом.

Окно ограничено: 256 сигналов, при переполнении счётчики делятся пополам
(`decay_steps`), отдельные счётчики насыщаются на 65535, общий итог — на
1 000 000. Сброс тюнера возвращает выключенное состояние и нули.
`apply_tuner` требует минимум 24 сигнала в окне и явного вызова; при доле
негативных сигналов ≥ 30% пороги confidence/evidence поднимаются на 0.010,
margin на 0.005, при ≤ 10% опускаются на столько же, результат всегда
проходит безопасные границы. Хард-гарды и булевы настройки безопасности не
меняются никогда.

## Опциональная коррекционная обратная связь (session-only)

`pkg/kb/keyboard/autocorrect_feedback.blood` добавляет ограниченную
сессионную память для автокоррекции. По умолчанию она выключена:
`set_correction_feedback_enabled(mut k, true)` включается явно; выключение
стирает таблицу и ожидающее свидетельство. Хранятся только точные пары
`(lang, typed, candidate)` в нижнем регистре: счётчики `positive`/`negative`,
`last_update` и `last_used`. Сырые предложения, история, координаты касаний и
время не сохраняются. Размер таблицы ограничен `FEEDBACK_MAX_ENTRIES=64`,
слово - `FEEDBACK_MAX_WORD_CHARS=48`, счётчик - `FEEDBACK_MAX_COUNT=63`.
Счётчики затухают каждые `FEEDBACK_DECAY_TICKS=8` тиков (максимальный сдвиг
`FEEDBACK_MAX_DECAY_SHIFT=6`), при переполнении вытесняется LRU-запись по
`last_used`.

Положительное свидетельство ставится в pending после принятой
автокоррекции и подтверждается следующим не-отменяющим действием
(`accepted`). Отмена/правка (`revert`, `backspace`, `undo`, `edit`) отменяет
pending и записывает отрицательный счётчик; при `negative >= 1` и
`negative > positive` точная пара подавляется (`KeepReason.FeedbackSuppressed`,
`gate="feedback_suppressed"`). Вклад в скоринг аддитивен и ограничен:
`FEEDBACK_POSITIVE_WEIGHT=0.05`, `FEEDBACK_NEGATIVE_WEIGHT=0.18`,
`FEEDBACK_MAX_BOOST=0.12`, `FEEDBACK_MAX_PENALTY=0.36`. Он добавляется к
legacy confidence и к `UnifiedCandidateScore.feedback_term` после жёстких
гардов; пустая таблица не меняет legacy или unified решения.

Свидетельство очищается в incognito, при `allows_learning=false`
(`IME_NO_PERSONALIZED_LEARNING`), смене языка, `trim_memory`, загрузке
состояния (`kb.persist.apply`), `clear_learned_words`, смене блок-листа
(`blocked` удаляет затронутые записи) и при правке/возврате слова,
зафиксированного в `user_fixed`. Персистентность намеренно изолирована в
хуках `correction_feedback_persistence_export`,
`apply_correction_feedback_persistence_line` и
`import_correction_feedback_lines` и не подключена к `kb.persist.serialize`:
таблица остаётся session-only до отдельного продуктового решения о
персистентности. Компромисс: после перезапуска/смены языка предпочтения
теряются, зато состояние и миграции не расширяются, а приватность и
поведение legacy по умолчанию не меняются.

Наблюдаемость: debug-события `src=autocorrect ev=feedback` (`enable`,
`clear`, `write`, `read`, `decision`, `prune`) и метрики
`autocorrect.feedback.write|read|suppressed|decision|clear|evict|prune`;
unified-строки содержат `feedback=`, legacy decision сохраняет gate
`feedback_suppressed`. В release и при выключенном debug логе события и
метрики не пишутся. Детерминированный report-only replay:
`betterkb eval feedback --data-dir fixtures/mini` (см. [eval.md](eval.md)),
фикстура `pkg/kb/eval/fixtures/feedback_replay.tsv`.

## Опциональное ограниченное автозаучивание (session buffer)

`pkg/kb/keyboard/autolearn_store.blood` добавляет opt-in механизм, по
умолчанию выключенный: `autolearn_store=false` в `kb.settings.Settings`
(ключ сохраняется как обычный `setting\tautolearn_store\t0|1`). Механизм
работает только когда одновременно включены `autolearn_store`, `auto_learn`
и `can_learn(k)`; при выключенном `autolearn_store` поведение legacy
(`maybe_learn_word` сразу добавляет слово) не меняется. Включение/выключение
доступно через `set_autolearn_store_enabled(mut k, on)` или
`set_setting(mut k, "autolearn_store", on)`; выключение очищает буфер.

Временный буфер хранит только `(lang, lowercase word)` и счётчики
`count`/`accepts` по текущему языку: размер ограничен
`AUTOLEARN_MAX_ENTRIES=40`, длина слова `AUTOLEARN_MAX_WORD_CHARS=32`,
счётчик `AUTOLEARN_MAX_COUNT=63`. Одно зафиксированное слово даёт +1 к
`count`, явное принятие (`record_autolearn_acceptance`) даёт
`AUTOLEARN_ACCEPT_WEIGHT=2`; повышение в обычный learned user-dictionary
(`USER_LEARNED_WEIGHT=8000`, `learned_words`) происходит при
`count >= AUTOLEARN_PROMOTE_AT=3` после нескольких свидетельств/принятий.
Старое свидетельство затухает каждые `AUTOLEARN_DECAY_EVENTS=16` тиков
(максимальный сдвиг `AUTOLEARN_MAX_DECAY_SHIFT=4`); истечение при
максимальном сдвиге пишет `action=decay` с `reason=stale_evidence` и
сбрасывает счётчики записи, при переполнении вытесняется LRU-запись по
`last_tick`. Сырые предложения, история и координаты не хранятся; сам
временный буфер session-only и не пишется в `kb.persist.serialize`, а
повышенные слова сохраняются существующим путём `ru_user/en_user` и
`learned_word`. При загрузке состояния ручные `user_word` и learned-слова
остаются раздельными, а слова, попавшие в `blocked`, вычищаются из обеих
пользовательских словарных записей и не возвращаются после `unblock_word`.

Свидетельство очищается в incognito, при `allows_learning=false`
(`IME_NO_PERSONALIZED_LEARNING`), выключении `auto_learn`/`autolearn_store`,
смене языка, `trim_memory`, загрузке состояния (`kb.persist.apply`),
`clear_learned_words`, блокировке/забывании слова (`blocked_sync`,
`remove_user_word`, `remove_learned_word`, `forget_autolearn_word`), ручном
learn-toggle и добавлении/ручном импорте пользовательского слова (оба
ручных пути являются явным принятием). Undo/redo последнего commit receipt
восстанавливает снимок буфера и снимает/возвращает повышенные в этом коммите
learned-слова, но не воскрешает заблокированные, забытые или очищенные
слова и не снимает/не восстанавливает обучаемое состояние в поле без
обучения или при выключенной настройке.

Наблюдаемость: debug-события `src=autolearn ev=store` (`enable`, `disable`,
`evidence`, `accept`, `promote`, `evict`, `decay`, `reject`, `prune`,
`clear`, `rollback`, `redo`) и метрики
`autolearn.evidence|accept|promote|evict|decay|reject|prune|clear|rollback|redo`;
в release и при выключенном debug логе события и метрики не пишутся. Тесты:
`pkg/kb/keyboard/tests/autolearn_tests.blood`.

## Опциональные адаптивные привычки шума касаний (session-only)

`pkg/kb/keyboard/noise_habits.blood` добавляет opt-in механизм, по умолчанию
выключенный: `Settings.noise_habits = false` (ключ
`setting\tnoise_habits\t0|1`, алиас `noiseHabits`). Он хранит только
агрегаты: по осям X/Y сумму, сумму квадратов и счётчик сэмплов нормализованных
отклонений касаний от центров клавиш, а также затухающие счётчики принятых и
отменённых исправлений. Слова, пары кандидатов, предложения, координаты
касаний и время не сохраняются. Точные пары `(lang, typed, candidate)`
остаются в `autocorrect_feedback.blood`; этот модуль получает только
агрегатный сигнал жизненного цикла обратной связи и не дублирует её таблицу.

Границы: окно осей ограничено `NOISE_HABITS_MAX_SAMPLES=384` сэмплами, минимум
для оценки `NOISE_HABITS_MIN_SAMPLES=20`, выбросы сверх
`NOISE_HABITS_MAX_OBSERVED=1.0` по модулю отклоняются. При переполнении окна
суммы и счётчик делятся пополам (`halvings`), счётчики привычек ограничены
`NOISE_HABITS_MAX_COUNT=31`, тик насыщается на `NOISE_HABITS_MAX_TICK`,
старые счётчики затухают каждые `NOISE_HABITS_DECAY_TICKS=12` тиков с
максимальным сдвигом `NOISE_HABITS_MAX_DECAY_SHIFT=3`. Базовая дисперсия оси
выбрана независимо: `NOISE_HABITS_BASELINE_VAR=0.02`. Масштаб оси равен
`sqrt(var / baseline)` в границах `[1.0, NOISE_HABITS_MAX_SCALE=1.45]`, где
дисперсия считается вокруг среднего. Если суммарных событий привычки не
меньше `NOISE_HABITS_MIN_HABITS=12` и доля отмен не меньше одной трети
(`reverts * 3 >= accepts + reverts`), множитель привычки равен
`1.0 + NOISE_HABITS_HABIT_BUMP=0.18 * (reverts / total)`; итоговые масштабы
осей ограничены тем же `NOISE_HABITS_MAX_SCALE`.

Влияние на пространственный gate консервативно: адаптированное расстояние равно
`max(прежнее расстояние, ax * scale_x + ay * scale_y)`. Масштабы никогда не
опускаются ниже `1.0`, поэтому холодное состояние и обычный шум (например
радиус 0.13) дают побайтно прежнее решение, а шумные касания и высокая доля
отмен только сужают допуск. Порог `SPATIAL_GATE_MAX_AVG_DIST2=0.35` не
меняется.

Свидетельство очищается в incognito, при `allows_learning=false`
(`IME_NO_PERSONALIZED_LEARNING` и нетекстовые/парольные поля), смене
языка/раскладки/режима/фонетики/варианта, `trim_memory`, загрузке состояния,
`clear_learned_words` и выключении настройки. Блокировка и забывание слова не
могут адресовать агрегат без идентификатора слова; `blocked_sync` не меняет
статистику. Undo/redo последнего commit receipt восстанавливают снимок
агрегатов через новые поля `noise_habits_undo`; отмена/возврат слова
записывает счётчик отмен после отката снимка.

Наблюдаемость: debug-события `src=autocorrect ev=noise_habits` (`enable`,
`observe`, `reject`, `evict`, `cap`, `habit`, `decay`, `decision`, `clear`,
`rollback`, `redo`) и `src=autocorrect ev=noise_habits_apply` (`decision`);
метрики `noise_habits.observe|reject|evict|cap|habit|habit.accept|habit.revert|decay|clear|rollback|redo|enable`
и `autocorrect.noise_habits_apply|applied|cold|blocked`. Поля содержат
`action`, `via`, `gate`, `reason`, `lang`, `accepted`, `rejected`, `samples`,
`accepts`, `reverts`, `tick`, `halvings`, `outliers`, `caps`, `mean_x/y`,
`var_x/y`, `scale_x/y`, `habit_scale`, `active`, `enabled`, `evicted`,
`capped`; decision-событие добавляет `base_dist2`, `dist2`, `threshold`,
`raw_allowed`, `base_allowed`, `allowed`, `blocked`. В release и при
выключенном debug логе события и метрики не пишутся. Детерминированный
report-only replay: `betterkb eval noise-habits --data-dir fixtures/mini`
(`noise_habits_eval key=value`, см. [eval.md](eval.md)). Тесты:
`pkg/kb/keyboard/tests/noise_habits_tests.blood` и
`pkg/kb/eval/noise_habits_eval_tests.blood`.

## Наблюдаемость

События пишутся только в debug-лог через `src=tuning`: `ev=set`
(`key`, `ok`, `clamped`, `applied`, `reason`), `ev=preset` (`id`, `known`),
`ev=feature` (`feature`, `enabled`, `ok`, `changed`, `profile`, `gate`,
`reason`), `ev=feature_profile` (`id`, `known`, `profile`, `features`,
`gate`), `ev=reset`, `ev=tuner.enable`, `ev=tuner.signal`, `ev=tuner.reject`
(`reason=privacy`), `ev=tuner.apply` (`outcome`, `delta_milli`, `sample`,
`clamped`), `ev=tuner.reset`. Текстов пользователя в полях нет. Метрики:
`tuning.set`, `tuning.set.clamped`, `tuning.set.unknown`, `tuning.preset`,
`tuning.preset.unknown`, `tuning.feature.set`, `tuning.feature.unknown`,
`tuning.feature_profile`, `tuning.feature_profile.unknown`,
`tuning.tuner.accept`, `tuning.tuner.reject`, `tuning.tuner.clamp` (плюс
авто-метрики `src.event`). Автокоррекция логирует `feature_gate`,
`feature="deep_scan"`/`feature="known_weak_kept"`/`feature="verb_guard"` и
снимок `feature_profile`/`features` в decision/calibration; метрики
`autocorrect.feature.<id>.enabled|disabled`. Подавление известной формы той же
парадигмы пишет `gate="morph_known_keep"` в `ev=decision` и считает
`autocorrect.morph_known_keep`. Защита коротких аббревиатур, proper-like OOV
и коротких multi-edit смен длины пишет `gate="all_caps_abbrev"` /
`gate="proper_like_oov"` / `gate="short_length_edit"` и считает
`autocorrect.guard.all_caps_abbrev` / `autocorrect.guard.proper_like_oov` /
`autocorrect.guard.short_length_edit`. Fallback соседних слов той же длины
пишет `ev=neighbor_search` (`gate="same_length_neighbor"`,
`gate="no_neighbor"` или `gate="neighbor_rejected"`, плюс `reason=`) и
метрики `autocorrect.neighbor_search` / `.accepted` / `.rejected`. Поиск
разделения слитного слова пишет `ev=split_search` (`gate="split"`,
`gate="no_split"` или `gate="split_rejected"`, плюс `cand=`/`reason=`) и
метрики `autocorrect.split_search` / `.accepted` / `.rejected`; refresh
кандидатов пишет `split=` и метрику `candidates.split_shown`. Разрешение
near-tie контекстом пишет `gate="context_resolved"` /
`ev=context_resolution` и метрику `autocorrect.context_resolution`. В release
лог и метрики остаются выключенными.

## Отложенное: clipboard_suggestions

Переключатель `clipboard_suggestions` убран из каталога `TuningSettings`,
пресетов и экрана настроек. Потребителя в Blood у
настройки нет; ключ `clipboard_suggestions` оставлен в Blood `BOOL_KEYS`
только для совместимости со старыми `state.txt`. Возвращать функцию и UI
стоит отдельной задачей.

## Тесты

- `pkg/kb/keyboard/tests/tuning_tests.blood`: метаданные/границы каталога
  (включая `features`/`feature_profiles`), пресеты/санитайз,
  персистентность, set/reset, debug-события и метрики,
  приватность/incognito/`allows_learning`, окно/затухание/сброс тюнера,
  применение с границами и неизменностью guard-настроек.
- `pkg/kb/keyboard/tests/autocorrect_features_tests.blood`: стабильные id
  флагов/профилей, поведение on/off каждого из четырёх флагов, профили,
  персистентность/сброс/старые состояния, debug-события и метрики,
  независимость жёстких guard-ов от всех флагов.
- `pkg/kb/keyboard/tests/autocorrect_split_neighbor_tests.blood`: сосед `полкчше`/`полусше` -> `получше` и отказ `сдклай`, разделение `можетбыть`/`утромтначал`/`можнотбыть`, сохранение `можеття`/`приветмир`/`переехална`/`какдела` и blocked-частей, логи/метрики `split_search`/`neighbor_search` и debug-off тишина.
- `pkg/kb/keyboard/tests/autocorrect_known_morph_tests.blood`: защита
  известных словоформ `предположим`/`ТЕЛЕФОНЕ` (включая регистр),
  `gate="morph_known_keep"` и метрика, сохранение положительного recall
  (`вооще`, `слоыарь`, `можнр`, `сдклать`, `изза`, `ПРИЛОЖКНИИ`,
  `ПОЛТЗОВАТЕЛЬ`, `ПРОИСХОЛМОО`, `worss`, `веером`) и независимость guard-а
  от профилей `legacy`/`safe`/`balanced`.
- `app/betterkb-mobile/tests/tuning_tests.blood`: FFI каталог, статус,
  clamp/set, фичи/профили, пресеты/сброс, экспорт/импорт состояния, тюнер
  по умолчанию, incognito/парольное поле.
- Android JUnit: `settings/TuningSettingsTest` (каталог без clipboard,
  пресеты/сброс, приватные флаги не затрагиваются),
  `settings/AutocorrectFeatureSettingsTest` (id флагов/профилей совпадают с
  Blood, release-гейт), `engine/TuningBackendTest`
  (парсинг каталога/статуса/снимка состояния и `tuning.features`).

## Консолидированный инвентарь ручек и защит (аудит 2027-01-02)

После накопления исправлений автокоррекции ручки разделены на четыре
группы. Менять поведение можно только через явные пользовательские
настройки или инженерный API; жёсткие защиты и значения по умолчанию
фиксируются контрактными тестами.

| Категория | Что осталось | Где живёт | Статус и стабильность |
|---|---|---|---|
| Пользовательские настройки | `auto_correct`, `autocorrect_after_punctuation`, `typo_guard`, `auto_learn`, `backspace_undo_autocorrection`, `auto_yo`, `context_model`; пресеты `strict`/`balanced`/`relaxed` и сброс | `pkg/kb/config/settings.blood`, Android `TuningSettings.java` и экран настроек | Пользовательские, стабильные; значения по умолчанию закреплены в тестах настроек |
| Числовая калибровка | 54 параметра `calibration.*` (длины 3, таблицы порогов 6×2×4, релифы 3) | `autocorrect_calibration.blood`, `tuning.blood` | Инженерный API и будущий UI; стабильные ключи, безопасные границы, пресеты и персистентность; значения по умолчанию закреплены `autocorrect_contract_tests.blood` |
| Экспериментальные механики | 4 флага (`deep_scan`, `known_weak_kept`, `verb_guard`, `ru_yo_fold`), профили `legacy`/`safe`/`balanced`/`custom`, debug-раздел Developer | `autocorrect_features.blood`, `tuning.blood`, FFI/JNI, Android Developer | Только debug-сборка; в release принудительно `balanced`; персистентны только отличия от умолчания |
| Адаптивный тюнер | Агрегатные сигналы и явный `apply_tuner`; по умолчанию выключен | `tuner.blood`, `tuning.blood` | Инженерный, opt-in, privacy-gated; сброс и границы стабильны |
| Per-key геометрия касаний | `Keyboard.tap_geometry_enabled` (по умолчанию `false`), `TapGeometryState` с агрегатами по меткам клавиш; холодный путь совпадает с legacy | `tap_geometry.blood`, `spatial_gate.blood`, `spatial.blood` | Opt-in, privacy-gated, ограничено 64 метками и окном 256 сэмплов; при baseline scatter геометрия использует ближайшее legacy aggregate расстояние (fallback-envelope), scatter только усиливает штраф; сброс на incognito/необучаемых полях/state load/смене раскладки/языка/trim; debug-логи и метрики только при включённом режиме |
| Жёсткие защиты | Форма/регистр/цифры/короткие аббревиатуры, длина и стоимость, rank/log-freq полы, distant-edit, `proper_like_oov`, `short_length_edit`, `prefix_guard`, multiword/phrase, пороги разделения слитного слова (clean rank `0.995`/log `0.85`, boundary rank `0.96`/log `0.75`; вторая половина не предлог/префикс), URL/путь, spatial gate 0.35 (порог не меняется; `tap_bias.blood` хранит ограниченную агрегатную оценку смещения касаний и вычитает её из расстояния до центра клавиши только при активном пороге `TAP_BIAS_MIN_SAMPLES=24`, с очисткой в incognito, необучаемых полях и при загрузке состояния), known short/valid/rare/morph, morphology, blocked/user-fixed, incognito и политика поля; для fallback соседей той же длины действуют отдельные полы `AUTOCORRECT_NEIGHBOR_RANK_FLOOR=0.58`, `AUTOCORRECT_NEIGHBOR_LOG_FREQ_FLOOR=0.25` и boost `0.06` только при `neighbor=true` и ровно одной правке той же длины | `autocorrect_policy.blood`, `autocorrect_guards.blood`, `autocorrect_prefix.blood`, `autocorrect_morphology.blood`, `autocorrect_phrases.blood`, `autocorrect_search.blood`, `spatial_gate.blood`, `spatial.blood`, `tap_bias.blood`, `tap_geometry.blood` | Не отключаются флагами и профилями; пороги закреплены контрактным тестом; opt-in per-key геометрия холодным путём не меняет порог 0.35 и legacy-стоимость |

### Что удалено или свёрнуто аудитом

- Удалён неиспользуемый константный порог `AUTOCORRECT_MIN_SCORE`.
- Из `CalibrationFeatures` убраны поля, которые никто не читал:
  `typed_user`, `edit_cost`, дубль `normalized_cost` (равный `spatial_cost`),
  `rank_score`, `log_freq`. `evaluate_known_candidate_with` свёрнут в
  `evaluate_known_candidate_for` без промежуточной обёртки.
- Удалены мёртвые хелперы стоимости и фраз: `EditClass` с
  `edit_class_cost`/`edit_class_name`, дубли `is_apostrophe`/`is_hyphen`,
  дубль поля `ExactMatchQuality.perfect`, `phrase_guard_name`,
  `trim_trailing_quotes_end`.
- Удалены неиспользуемые обёртки и функции: `autocorrect_feature_id`,
  `spatial.blood:sub_cost`, публичная `spatial_suggest` (используется
  кэшированная `spatial_suggest_cached`), `tuning.blood:array_value`,
  `tuning_configs_equal`, `calibration_preset_ids`, `tuner_allowed`.
- Поведение, калибровочные значения по умолчанию, профили, логи, метрики и
  персистентность не изменились. Документация пресетов исправлена по факту:
  сдвиг margin равен половине сдвига confidence/evidence (0.025).

### Кандидаты на следующие шаги (не форсировались)

- Свернуть четыре experimental-флага в один профиль после завершения
  экспериментов: сейчас каждый флаг реально переключает поведение и покрыт
  тестами, поэтому удаление сломало бы API и debug-UI без выигрыша для
  пользователя.
- Убрать тестовое поле `Keyboard.spatial_gate_enabled` после перевода
  noise-eval на явный параметр: сейчас оно используется только eval и
  golden-снимками, в проде всегда `true`.
- Сгенерировать Android `TuningSettings.DEFAULTS` из Blood `settings.blood`
  или усилить parity-тест, чтобы два каталога булевых настроек не разошлись.
- Очистить устаревший ключ `clipboard_suggestions` после окончания окна
  совместимости старых `state.txt`.
