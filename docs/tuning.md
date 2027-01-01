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
поднимает confidence/evidence на 0.05 и margin на 0.01, `relaxed` опускает
их на 0.05/0.005. Все результаты проходят `sanitize_calibration_config` и
`calibration_config_in_bounds`. Сброс возвращает калибровку и тюнер к
умолчанию (`strict`/`balanced`/`relaxed` определяются по текущей
калибровке; изменённая вручную конфигурация — `custom`).

## API

Blood (`kb.keyboard`): `tuning_catalog_json()`, `get_tuning_param()`,
`set_calibration_parameter()` (возвращает `known/clamped/applied`),
`set_tuning_value()`, `apply_tuning_preset()`, `reset_tuning_backend()`,
`detect_calibration_preset()`, `sanitize_tuning_config()`, а также
`observe_tuner_signal()`, `set_tuner_enabled()`, `apply_tuner_config()`,
`apply_tuner()`, `reset_tuner()`.

C ABI (`app/betterkb-mobile/ffi/tuning.blood`): `bkb_tuning_catalog`,
`bkb_tuning_status`, `bkb_tuner_status`, `bkb_set_tuning`,
`bkb_apply_tuning_preset`, `bkb_reset_tuning`, `bkb_set_tuner_enabled`,
`bkb_tuner_apply`, `bkb_tuner_reset`.

Android (`Engine`): `tuningCatalog()` → `List<TuningParam>`,
`tuningParam(key)`, `tuningValues()`, `tuningValue(key)`,
`tuningPreset()`, `tunerStatus()` → `TunerStatus`, `setTuningValue(key,
value)`, `applyTuningPreset(id)`, `resetTuning()`,
`applyCalibrationPreset(id)`, `resetCalibrationTuning()`,
`setTunerEnabled(bool)`, `applyTuner()`, `resetTuner()`. Полный снимок
состояния содержит объект `tuning` (`preset`, `values`, `tuner`);
`bkb_tuning_status`/`bkb_tuner_status` дают те же данные отдельно.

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

## Наблюдаемость

События пишутся только в debug-лог через `src=tuning`: `ev=set`
(`key`, `ok`, `clamped`, `applied`, `reason`), `ev=preset` (`id`, `known`),
`ev=reset`, `ev=tuner.enable`, `ev=tuner.signal`, `ev=tuner.reject`
(`reason=privacy`), `ev=tuner.apply` (`outcome`, `delta_milli`, `sample`,
`clamped`), `ev=tuner.reset`. Текстов пользователя в полях нет. Метрики:
`tuning.set`, `tuning.set.clamped`, `tuning.set.unknown`, `tuning.preset`,
`tuning.preset.unknown`, `tuning.tuner.accept`, `tuning.tuner.reject`,
`tuning.tuner.clamp` (плюс авто-метрики `src.event`). В release лог и
метрики остаются выключенными.

## Отложенное: clipboard_suggestions

Переключатель `clipboard_suggestions` убран из каталога `TuningSettings`,
пресетов и экрана настроек по решению владельца. Потребителя в Blood у
настройки нет; ключ `clipboard_suggestions` оставлен в Blood `BOOL_KEYS`
только для совместимости со старыми `state.txt`. Возвращать функцию и UI
стоит отдельной задачей после решения владельца.

## Тесты

- `pkg/kb/keyboard/tests/tuning_tests.blood`: метаданные/границы каталога,
  пресеты/санитайз, персистентность, set/reset, debug-события и метрики,
  приватность/incognito/`allows_learning`, окно/затухание/сброс тюнера,
  применение с границами и неизменностью guard-настроек.
- `app/betterkb-mobile/tests/tuning_tests.blood`: FFI каталог, статус,
  clamp/set, пресеты/сброс, экспорт/импорт состояния, тюнер по умолчанию,
  incognito/парольное поле.
- Android JUnit: `settings/TuningSettingsTest` (каталог без clipboard,
  пресеты/сброс, приватные флаги не затрагиваются),
  `engine/TuningBackendTest` (парсинг каталога/статуса/снимка состояния).
