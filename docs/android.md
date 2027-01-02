# Android-приложение betterkb

Приложение это настоящая Android-клавиатура (IME) и экран настроек. Вся логика
ввода реализована Blood-движком (`libbetterkb_core.so`), Java-слой отвечает за
отрисовку, настройки, диалоги и обмен текстом с системой.

## Что внутри APK

- **IME-сервис** `ru.betterkb.mobile/.BetterKbService`: системная клавиатура
  для любого поля ввода (подтипы RU/EN, переключение языка, кандидаты,
  автокоррекция, свайп-набор, next-word, жесты, темы).
- **Настройки** `SettingsActivity`: единственный экран release APK и точка
  входа лаунчера. Нативный Material3-экран Final в трёх карточках («Как
  выглядит», «Как печатает», «Звук и вибрация»), с поиском, темами, живым
  превью `XXS..XXL`, тюнингом, словарём, быстрыми действиями и
  локализованными лицензиями. Движок загружается асинхронно, до готовности
  показывается заглушка. Developer-раздел с профилем данных и отправкой логов
  доступен только при `BuildConfig.DEBUG`; release-сборка его не показывает.
- **Настройка вида**: маршрут `APPEARANCE` внутри `SettingsActivity` (тонкий
  хост) открывает живое интерактивное превью `KeyboardView`, темы, открытые
  шрифты, стиль значков, размер `XXS..XXL`, текстовый размер, параметры
  клавиш и «Продвинутые настройки вида» с ползунками анимации строки подсказок:
  длительность (60–400 мс, по умолчанию 200 мс), дистанция сдвига (0–12 dp,
  по умолчанию 6 dp) и сила сглаживания (0–100%, по умолчанию 65%) плюс
  сброс к значениям по умолчанию. Быстрое действие «Темы» открывает панель
  выбора темы прямо на клавиатуре: две колонки карточек с превью, прокрутка
  перетаскиванием, Close возвращает буквы, тап применяет тему. Маршрут
  `APPEARANCE` в `SettingsActivity` по-прежнему открывается из «Вид → Настройка
  вида». Изменения применяются и сохраняются сразу (в `betterkb_ui`), без перезапуска;
  старые удалённые значения темы/шрифта безопасно откатываются к
  `fresh`/`Manrope-Medium.ttf`.
- **Отладка** `DebugActivity`: собирается только в debug-варианте
  (`src/debug`) для `tools/android_e2e.py`; в release его нет.

## Debug-логи и диагностика

Debug-сборка пишет структурированный лог в `filesDir/logs/` и дублирует его в
logcat (`betterkb.perf`), release-сборка молчит и не создаёт файлов. В
debug-настройках есть отправка логов во внешнее приложение с редактированием
текста и опциональным шифрованием паролем (см. [logging.md](logging.md)). Если
`run-as` недоступен (часть эмуляторов), debug-сборка умеет экспортировать
логи и метрики в `Android/data/ru.betterkb.mobile/files/debug-logs`:

```bash
adb shell am broadcast -a ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS -p ru.betterkb.mobile
adb pull /sdcard/Android/data/ru.betterkb.mobile/files/debug-logs betterkb-logs-export
./build/betterkb analyze-logs betterkb-logs-export
```

Приёмник экспорта есть только в debug-манифесте (`src/debug`). Полный формат
событий, метрик и анализатора описан в [logging.md](logging.md).

Скриншоты: [клавиатура RU AMOLED](screenshots/keyboard-ru-amoled.png),
[светлая тема](screenshots/keyboard-light.png),
[сетка тем](screenshots/themes-grid.png),
[отмена автокоррекции](screenshots/keyboard-reverted-feedback.png),
[настройки](screenshots/settings-top.png),
[жесты и набор](screenshots/settings-gestures.png).
Возможности и матрица покрытия в [../mobile/README.md](../mobile/README.md) и
[feature-matrix.md](feature-matrix.md), карта кода в
[android-architecture.md](android-architecture.md).

## Требования к устройству

- Android 9 (API 28) или новее.
- Архитектура **arm64-v8a** (ARM64). Blood собирает только цель
  `android-arm64`, поэтому в APK входят лишь библиотеки `arm64-v8a`;
  x86/x86_64-эмуляторы без ARM-трансляции не подойдут (установка завершится
  ошибкой `INSTALL_FAILED_NO_MATCHING_ABIS`).
- Для установки по USB нужны включённая отладка по USB и `adb`.

## Установка

Готовые APK лежат в `build/` (собираются по [build.md](build.md)):

| Файл | Описание |
|---|---|
| `build/betterkb-mobile-release.apk` | release-сборка, подписана dev-ключом `betterkb-dev.keystore`, устанавливается напрямую |
| `build/betterkb-mobile-debug.apk` | debug-сборка (`android:debuggable`), содержит `DebugActivity` |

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
2. В категории «Клавиатура» нажмите **«Включить клавиатуру»**: откроются
   системные настройки «Экранная клавиатура / Способы ввода». Включите
   **betterkb (RU/EN)**.
3. Вернитесь в betterkb и нажмите **«Выбрать клавиатуру»**: выберите
   **betterkb (RU/EN)** в списке способов ввода.
4. Тапните в любое поле ввода: появится клавиатура betterkb.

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
  `РУ`/`EN` слева переключает язык и раскладку. В настройках есть
  фонетическая русская раскладка. Переход в другое поле ввода сбрасывает
  временную раскладку символов/цифр на буквы, а повторный показ или
  перезапуск того же поля сохраняет выбранный режим.
- **Набор**: буквы, `⇧`/капс, авто-заглавные в начале фразы, автокоррекция при
  пробеле/знаке препинания, подсказки текущего слова и эмодзи. Настройка
  «Свайп-набор слов» включает и выключает свайп-режим.
- **Кандидаты**: строка из трёх центрированных слотов (предыдущий, текущий и
  следующий кандидат); текущий выделен акцентным цветом, боковые приглушены.
  При наборе движок держит быстрый список (до 6 кандидатов), а полные 20
  досчитываются лениво при флике по строке/букве или открытии попапа долгим
  нажатием. Тап применяет кандидата, долгое нажатие
  забывает слово. При пустом поле строка пустая; подсказка из буфера в неё
  больше не попадает.
- **Свайп-набор**: проведите пальцем по буквам слова, движок ранжирует
  кандидатов. Свайп по пробелу влево или вправо переключает язык; свайп по
  буквам влево удаляет слово, вправо ставит пробел или `. `; удержание свайпа
  влево по буквам повторяет удаление.
- **Следующее слово**: публичные Q6-модели (`q6_ru.bin`, `q6_en.bin`) и
  частотные словари из публичного пака; при отсутствии опциональных файлов
  движок безопасно откатывается на изученные пары и n-граммы. При старте
  (`load_lazy_timed`) читаются только словарь и next-word модель активного
  языка; Q6 не читается до открытия handle, а догружается фоновой задачей
  `startup_q6` после открытия и применения стартовых настроек. Неактивный
  словарь, вторая модель и emoji-индекс подгружаются синхронно при
  переключении/поиске эмодзи. Успешное переключение сразу выгружает словарь,
  next-word и Q6 прежнего языка, сохраняя пользовательские слова и выученные
  пары. Ошибка загрузки обязательного словаря возвращает ошибку и не меняет
  активный язык. `trim_memory`/`onTrimMemory` выгружает неактивные словарь и
  модель, emoji-индекс и кэш истории и возвращает освобождённые native-страницы
  ОС (`mallopt(M_PURGE, 0)`), сохраняя пользовательские слова, выученные пары и
  `state.txt`; всё выгруженное перезагружается по требованию. Подробности о
  публичных данных, debug-профилях и лицензиях:
  [android-public-data.md](android-public-data.md), модель памяти и оценки:
  [memory-architecture.md](memory-architecture.md).
- **Вертикальные флики**:
  - быстрый флик вверх/вниз по букве листает кандидатов текущего слова;
  - флик по точке листает знак на клавише (`. , ? ! : ; - — … " ' ( )`) до
    тапа; после двойного пробела или smart-space флик по букве или строке
    кандидатов листает конечный знак препинания в тексте;
  - флик после пробела листает кандидатов предыдущего слова;
  - свайп вверх после автокоррекции сначала возвращает набранное слово, затем
    переключает словарную запись текущего или выбранного кандидата
    (выучить/забыть/переучить). В строке кандидатов показывается подсказка
    «Отменено», «Выучено», «Забыто» или «Уже в словаре».
- **Двухпальцевые жесты**: короткий тап двумя пальцами переключает
  буквы/символы, флик вверх переключает Shift, удержанный вверх (от 450 мс)
  включает Caps Lock, флик вниз скрывает клавиатуру. Флик влево/вправо
  прижимает компактную клавиатуру к стороне; повторный флик в ту же сторону
  возвращает полную ширину, флик в другую сторону меняет сторону. Сторона также
  выбирается в «Вид → Сторона клавиатуры одной рукой».
- **Пробел и знаки**: двойной пробел после слова или числа ставит точку
  (`word  ` → `word. `, настройка «Двойной пробел — точка», работает при
  включённой автокоррекции). «Двойной пробел продолжает добавлять знаки»
  повторяет тот же конечный знак (`word! ` → `word!! `). При активном выделении
  пробел сначала заменяет выделение, а не срабатывает как двойной. Smart-space
  ставит пробел после знака; пробел в режимах символов/цифр возвращает буквы.
- **Удаление**: `⌫`, долгое нажатие повторяет удаление.
- **Режимы**: `123`/символы/`ABC`, знаки препинания, Enter (в многострочных полях `\n`, в остальных — действие поля или key event; см. [enter-key-actions.md](enter-key-actions.md)).
  Долгое нажатие буквы открывает панель акцентов, долгое нажатие точки
  открывает панель знаков препинания.
- **Темы, шрифты, значки и размер**: «Вид → Настройка вида» открывает
  маршрут `APPEARANCE` в `SettingsActivity` с живым превью, а быстрое действие
  «Темы» открывает панель выбора темы поверх клавиатуры (системная тема и все
  темы движка; тап применяет тему и возвращает буквы, Close закрывает панель).
  В каталоге
  16 открытых/оригинальных тем (Catppuccin ×4, Nord, Dracula, Gruvbox ×2,
  Solarized ×2, Rosé Pine ×3, Fresh, Graphite и AMOLED) и системная тема с
  генератором `tools/gen_themes.py`, лицензиями в `data/licenses/themes/` и
  авторской таблицей chameleon. Шрифты по умолчанию — Manrope Medium (SemiBold/Bold и
  открытые Roboto/Fira Sans/Montserrat/Oswald; `data/fonts/NOTICE.md`), значки —
  векторные Material Icons (Apache-2.0) в стиле outline/filled
  (`KeyboardIcons`/`IconStyle`), размеры `XXS..XXL`. Свайп по карточкам тем или
  по превью переключает тему; тап по клавишам печатает в превью; изменения
  сохраняются мгновенно. `ThemeRoles` учитывает стиль темы, подбирает читаемые
  fallback-цвета для прозрачных ролей, рисует контурные границы и тени по
  метрикам стиля. В «Вид» остаются ссылка на «Настройку вида», сторона
  компактной клавиатуры, надпись на пробеле и рамки клавиш.
- **Словарь**: в настройках категория «Словарь» показывает число
  пользовательских и заблокированных слов, открывает диалог «Словарь и
  экспорт/импорт» (JSON/TXT) и действия добавить, удалить, заблокировать,
  разблокировать.
- **Локальный частотный список (свой файл)**: кнопка «Локальный частотный
  список…» в разделе «Словарь» открывает отдельный экран `PRIVATE_PACK`. Это
  пользовательская функция вне поддержки: файл выбирается через системный
  выбор файлов, никуда не скачивается и не отправляется, хранится только в
  приватном хранилище приложения (`files/engine-data/<lang>_frequency.user.txt`)
  и заменяет встроенный словарь только для активного языка. Принимается обычный
  текст UTF-8 до 8 МБ, по строке `слово число` (пробел или табуляция), пустые
  строки и `#`-комментарии игнорируются; RU — кириллица (дефис внутри слова),
  EN — латиница, до 32 символов. ZIP-архивы и бинарные BKD-пакеты
  не поддерживаются и отклоняются с понятной ошибкой; ошибки формата сообщают
  номер строки. Кнопка замены выбирает новый файл, «Удалить свой список»
  возвращает встроенный словарь; при сбое перезагрузки предыдущий файл
  восстанавливается. На отладочном приватном профиле данных импорт отключён.
  См. [dictionary-pack-format.md](dictionary-pack-format.md).
- **Звук**: включение звука и вибрации, громкость звука клавиш 0–100%.
  Категории звуков соответствуют типу клавиши (буквы/модификаторы, пробел,
  удаление, ввод); обычная настройка «Тактильные тики» (по умолчанию выкл.) и
  ползунок длительности вибрации масштабируют тики курсора, жестов и долгого
  нажатия.
- **Доступность**: `KeyboardView` публикует текстовую сводку (исправление и
  первые кандидаты) и объявляет клавиши, кандидатов и context-fix при touch
  exploration.
- **Magic-клавиша**: короткий тап переключает эмодзи-раскладку (сетка
  категорий; в release поиск всегда в режиме горизонтальной ленты row, в debug
  `DebugActivity` можно сравнить эксперименты split/row) и возвращает буквы. Удержание открывает временную полосу быстрых действий
  (`Clipboard`, `Editor`, `Launcher`, `Themes`, `Settings`); палец ведёт к
  иконке, отпускание запускает действие, отпускание на magic или мимо
  отменяет. Набор и порядок кнопок настраиваются в «Быстрые действия».
  Действие `Themes` открывает встроенную панель выбора темы: карточки в две
  колонки с цветовым превью и названием, текущая тема отмечена галочкой,
  вертикальное перетаскивание прокручивает список, `Close` возвращает буквы,
  а тап применяет выбранную тему (системная тема разрешается по дню/ночи, как
  в настройках) с короткой подсказкой и возвратом к буквам без открытия
  экрана настроек; «Оформление» по-прежнему доступно из настроек. Скрытое по
  умолчанию действие `Snippets` (прототип в черновой ветке) открывает
  панель закреплённых сниппетов; см. [snippets-pins-prototype.md](snippets-pins-prototype.md).
- **Сниппеты и закреплённые (прототип)**: закрепите запись в «Буфере
  обмена», затем удерживайте magic-клавишу и выберите `Snippets` из
  скрытых действий в настройках быстрых действий. Панель показывает только
  закреплённые записи, тап вставляет полный текст в курсор и возвращает
  буквы, свайп по вертикали прокручивает список. Отдельного хранилища и
  редактора сниппетов пока нет; используемое хранение — существующее
  состояние движка.
- **Буфер обмена**: quick action `Clipboard` открывает панель-карточки вместо
  диалога: `Paste from system`, `Clear`, текст, время, `📌`/Pin и свайп влево
  для удаления; тап вставляет запись и возвращает буквы. Закреплённые карточки
  остаются сверху с акцентной рамкой, а `Clear` и истечение 24 ч удаляют только
  незакреплённые записи (feedback сообщает, сколько закреплённых сохранено).
  Подсказка о свайпе вынесена в отдельный footer под списком, длинный текст
  карточки обрезается многоточием с отступом перед Pin.
- **Редактор**: quick action `Editor` открывает встроенную панель на месте
  клавиатуры (без модального диалога): группы History (Undo/Redo), Clipboard
  (Cut/Copy/Paste/Select all) и Cursor (left/right/word left/right/home/end) с
  иконками и подписями; Close возвращает буквы. Действия и системный буфер
  обмена остаются прежними.
- **Строка кандидатов**: при пустом тексте без кандидатов, context-fix,
  feedback и без панели, которой нужна строка, она сворачивается до 0 dp и
  окно IME отдаёт хосту 30 dp; размер клавиш не меняется. Панели Clipboard и
  Editor строку не используют, Emoji search сохраняет её. Показ и скрытие
  анимируются ограниченными fade/slide (по умолчанию 200 мс, 6 dp, ease-out
  65%) с непрерывным продолжением при быстрой смене show→hide и кроссфейдом
  содержимого за 120 мс; параметры регулируются в «Вид → Настройка вида →
  Продвинутые настройки вида». Высота окна IME меняется платформой мгновенно,
  без покадровой анимации resize; интерполируется только содержимое внутри
  строки (clip по её высоте).
- **Инкогнито**: обычный чекбокс в «Набор»; новые слова и буфер не
  записываются, при переключении показывается короткий тост. Менеджер выученных
  слов всегда доступен в словаре.
- **Тюнинг**: пресеты «Строгий/Сбалансированный/Расслабленный» и сброс в
  «Тюнинг» применяют и булевы настройки, и числовую калибровку; типизированный
  бэкенд, границы, локальный тюнер и API для будущего редизайна UI описаны в
  [tuning.md](tuning.md). Переключатель `clipboard_suggestions` скрыт.
- **Слайд-модификаторы**: обычная настройка «Жесты → Слайд с Shift или ?123»
  (`slide_modifiers`, по умолчанию включена).

## Настройка вида и эксперименты

Пользовательских «Флагов функций» в настройках больше нет. Стабильные
возможности стали обычными настройками или поведением по умолчанию:

- **Настройка вида** (`SettingsActivity`, маршрут `APPEARANCE`): тема, шрифт,
  стиль значков, размер, текстовый размер, подсказки/прозрачность/boxed,
  продвинутые ползунки анимации строки подсказок (длительность/сдвиг/
  сглаживание) и сброс, живое интерактивное превью и полноэкранный
  предпросмотр; ссылка из
  «Вид → Настройка вида»; быстрое действие «Темы» открывает отдельную
  встроенную панель выбора темы на клавиатуре. Архитектура,
  паттерны, оптимизации и observability: [settings-frontend-architecture.md](settings-frontend-architecture.md).
- **Инкогнито** — чекбокс в «Набор»; менеджер выученных слов в словаре.
- **Тактильные тики** — чекбокс в «Звук» (по умолчанию выкл.) + длительность.
- **Сторона компактной клавиатуры** — список в «Вид»; двухпальцевый свайп
  всегда активен.
- **Тюнинг** — категория «Тюнинг»: пресеты и сброс через
  `Engine.applyTuningPreset`/`Engine.resetTuning` (типизированный бэкенд,
  каталог и тюнер описаны в [tuning.md](tuning.md); без изменения темы,
  раскладки, словаря и профиля данных).
- **Закрепление/срок/метки времени в буфере**, **попап кандидатов по долгому
  нажатию**, **слайд-модификаторы** (`slide_modifiers`, вкл. по умолчанию) —
  стабильное поведение без флагов.

В debug-сборке `DebugActivity` остаются только экспериментальные переключатели
сравнения поиска эмодзи: `flag_emoji_search_split` и `flag_emoji_search_row`.
Release-сборка игнорирует сохранённые значения этих флагов и всегда использует
выбранный победитель — горизонтальную ленту `row` (`FeaturePolicy`,
`BuildConfig.DEBUG`). Старые ключи `flag_*` в `state.txt` читаются для
совместимости, но не включают экспериментальные ветки в release.

Автокапитализация включается только в пустом поле и после `.`, `!`, `?`, `…`
(а также перевода строки); режим `CAP_MODE_WORDS` из поля ввода больше не
капитализирует каждое слово.

## Debug-профили данных и лицензии

Debug-сборка умеет переключать профиль данных `public` ↔ `private`, где
`private` это внешний локальный каталог данных вне приложения и репозитория
(по умолчанию `Android/data/ru.betterkb.mobile/files/private-data/`):
кнопки в `DebugActivity`, пункт «Профиль данных (debug)» в настройках, intent
extra `data_profile`/`private_data_dir` и переменная окружения
`BETTERKB_DATA_PROFILE`. Переключение сохраняет выбор, аккуратно закрывает и
перезапускает движок; на экране виден бейдж активного профиля, в логах
`ev=profile.resolve`/`ev=profile.switch` с ключами `profile=`, `source=`,
`fallback=`, `reason=`. При отсутствии или неполноте приватной папки
показывается откат на public без падения. Release-сборка всегда принудительно
использует `public` и игнорирует переключатель/override.

Экран «Настройки → О программе → Лицензии и данные» показывает
публичный пак, Q6/Tatoeba CC BY 2.0 FR с attribution, морфологию, темы,
шрифты, иконки и полные тексты лицензий (selectable, без WebView). Точные
adb-команды для копирования внешнего каталога, что проверять в каждом
профиле, ключи логов и список документов:
[android-public-data.md](android-public-data.md).

## Архитектура

```text
app/betterkb-mobile/ffi/*.blood   C ABI движка (@export bkb_*), json/ и mobile.blood
        │  blood build --emit cdylib --target android-arm64
        ▼
libbetterkb_core.so                 движок kb.*, данные читаются из filesDir
        ▲
libbetterkb_jni.so                  JNI-мост (mobile/android/.../jni/betterkb_jni.c)
        ▲
Java-слой (mobile/android/app/src/main/java/ru/betterkb/mobile):
  BetterKbService   InputMethodService, синхронизация с InputConnection
  SettingsActivity  тонкий хост Material3-настроек Final (launcher и IME)
  settings/        core/theme/ui/home/tuning/appearance/sound/language/gestures/
                   dictionary/quick/info/developer: feature-модули настроек
  DebugActivity     debug-only экран для e2e (src/debug, не в release)
  engine/           Engine, EngineState, EngineStateFile, EngineDelta, NativeEngine,
                    EngineData, EngineDataManifest, EngineHolder
  input/            FlickGesture, TwoFingerGesture, TwoFingerTracker, PunctuationCycle,
                    Accents, SwipeTrace, ImeTextMirror, ClipboardWatcher
  panels/           EmojiPanel, EmojiQuery, EmojiPanelRenderer, ClipboardPanel,
                    ClipboardPanelState, EditorPanel, EditorPanelLayout,
                    SnippetsPanel, SnippetsModel, ThemePickerPanel,
                    QuickActionsPanel, QuickActionsLayout, EmojiCatalog,
                    PanelHost, PanelMode, PanelColors, PanelTouchState
  logging/          DebugLog, DebugLogConfig, LogSink, LogcatSink,
                    DebugLogFileSink, LogFormatter, LogEvent, LogLevel,
                    DebugMetrics, DebugLogExportCopier, DebugLogExport
  settings/         QuickActionsPrefs, HapticSettings, StripMotionSettings,
                    LicenseCatalog,
                    TuningSettings, TuningCatalog, AutocorrectFeatureSettings,
                    FeaturePolicy; feature-пакеты core/theme/ui/home/tuning/
                    appearance/sound/language/gestures/dictionary/quick/info/
                    developer
  theme/            ThemeRoles, ThemePickerModel, ThemeResolver
  ui/               KeyboardView, KeyboardRenderer, KeyboardTouchRouter,
                    KeyboardCanvas, KeyPainter, CandidateStrip,
                    CandidateStripVisibility, StripTransition, StripEasing,
                    KeyboardFeedback,
                    KeyboardAccessibility, KeyboardGeometry, KeyboardSize,
                    TapRules, HoldPanelLayout, SlideModifier, SideDeleteGesture,
                    EdgeToEdge, ImeWindowChrome, UiDialogs и диалоги (темы,
                    эмодзи, буфер, лаунчер, попап кандидатов, словарь)
```

C ABI (`app/betterkb-mobile`): `bkb_open`, `bkb_close`, `bkb_state`,
`bkb_fast_state`, `bkb_fast_delta`, `bkb_layout`, `bkb_tap`, `bkb_tap_at`,
`bkb_tap_deferred`, `bkb_enter_newline`, `bkb_enter_action`, `bkb_swipe`,
`bkb_choose`, `bkb_choose_text`, `bkb_cycle`,
`bkb_toggle_word`, `bkb_toggle_current_word`, `bkb_toggle_candidate_word`,
`bkb_revert`, `bkb_accept_context_fix`, `bkb_set_lang`, `bkb_toggle_lang`,
`bkb_set_text`, `bkb_set_text_deferred`, `bkb_set_shift`, `bkb_set_theme`,
`bkb_export_state`, `bkb_import_state`, `bkb_trim_memory`, `bkb_ensure_q6`, а
также функции редактора, буфера, словаря, эмодзи, лаунчера и расширений.
Состояние и
раскладка передаются как JSON в буфер; быстрый путь тапа получает
`bkb_fast_delta`, который присылает текст префиксной дельтой от прошлого
снимка UI. Состояние движка живёт в handle (`std.hot.box_*`), поток JNI
регистрируется через `blood_thread_enter()`.

Данные при сборке копируют Gradle-задачи `syncEngineAssets` и
`syncLicenseAssets`: только публичный пак из `data/public/` и `data/public/q6/`,
открытая морфология из `data/open_morphology/`, открытые темы/шрифты и полные
тексты лицензий в `assets/licenses/`. Задача `generateEngineDataManifest`
дописывает `assets/data/engine_manifest.tsv` с группами `core`, `morphology`,
`dict_ru`, `dict_en`, `q6_ru`, `q6_en`, `emoji`, размерами и SHA-256
файлов. При запуске `EngineHolder` читает `state.txt` и вызывает
`EngineData.ensureForStartup()`: копируются только `core`, `morphology` и
словарь активного языка (и сохранённого языка состояния, если он отличается).
`q6_<lang>.bin` при включённой `context_model` копируется фоновой задачей
`startup_q6` после открытия handle и применения стартовых настроек, затем
вызывается `bkb_ensure_q6`; отсутствие или повреждение Q6 не ломает старт.
`emoji_keywords.tsv` догружается при первом поиске эмодзи, а `q6_<lang>.bin`
для другого языка или после включения `context_model` копируется перед
сменой языка/пересозданием нативного handle (при включении флага handle
пересоздаётся с синхронной загрузкой Q6). Установленный маркер
`filesDir/engine-data/.staged` хранит версию и per-file размеры/SHA-256:
обновление APK перезаписывает только отсутствующие или изменённые файлы,
сохраняет остальные и удаляет устаревшие имена; запись идёт через временный файл
и атомарный rename, повреждённый маркер восстанавливается сверкой хешей.
`EngineData.ensure()` по-прежнему копирует все группы для инструментальных
тестов и прямых вызовов. `emojis.json`, `accents.tsv` и `fonts/*` читаются
Java-слоем из активного профиля (assets или внешний локальный debug-профиль).
Внешний локальный каталог данных в APK не попадает, а приватный профиль не
вызывает публичную распаковку. Эмодзи рисуются системным шрифтом
(`Typeface.DEFAULT`), отдельного emoji-шрифта в APK нет. События
`ev=data.stage`/`ev=data.stage_failed` и метрики `data.stage.*` пишутся только
в debug-сборке, подробности в [android-public-data.md](android-public-data.md).

### Производительность UI

- Быстрый путь тапа использует `bkb_tap_deferred` и `bkb_fast_delta`: UI
  получает только динамические поля и текстовую дельту, без полного
  `bkb_state`.
- Кандидаты пересчитываются в фоновом потоке `betterkb-candidates` с задержкой
  адаптивной к темпу набора (80 мс, 160 мс при быстром наборе); устаревшие
  результаты отбрасываются по `refreshSeq`.
- `KeyboardView` переиспользует буферы прямоугольников и другие объекты при
  отрисовке и обработке касаний, кэширует метрики темы и шрифты.
- `BetterKbService` пропускает синхронизацию выбора для собственных правок и
  читает системный буфер обмена в отдельном потоке `betterkb-clip`.
- `NativeEngine` читает JSON в переиспользуемый thread-local буфер; свайп
  выполняется асинхронно, сохранение состояния уходит в `betterkb-io`.
- `BetterKbService` и `SettingsActivity` не блокируют main на стартовой
  распаковке данных и открытии движка: `EngineData.ensureForStartup()`/`bkb_open`
  (ленивый, без Q6) идут в `betterkb-init`, UI получает движок через
  `whenReady`. Пока идёт разрешение профиля и распаковка, отдельный поток
  предзагружает native-библиотеку (`NativeEngine.prepare()`); Q6 активного
  языка копируется и загружается фоновой задачей `startup_q6` с
  generation-защитой от устаревшего языка. Смена языка, включение
  `context_model` и первый поиск эмодзи догружают только нужные группы перед
  соответствующим нативным вызовом; `onTrimMemory` при
  `TRIM_MEMORY_COMPLETE` пишет состояние через `flushStateAsync()`. Cold open
  измеряется метриками `engine.cold_open_ms`, `engine.cold_data_ms`,
  `engine.cold_profile_ms`, `engine.cold_hints_ms`, `engine.cold_stage_ms`,
  `engine.cold_engine_ms`, `engine.init_library_ms`,
  `engine.init_library_wait_ms`, `engine.init_q6_ms`, `engine.init_q6.loaded`/
  `unavailable`, `engine.trim_ms` и instrumentation-сценарием
  `engine_cold_open_ru` в `EngineBridgeBenchTest`; подробности полей логов и
  событий в [logging.md](logging.md) и
  [android-public-data.md](android-public-data.md).

## Отладка

```powershell
# установленные пакеты и версия
adb shell pm list packages | Select-String betterkb
adb shell dumpsys package ru.betterkb.mobile | Select-String versionName

# какой IME выбран
adb shell settings get secure default_input_method

# логи падений, системы и perf-метрики
adb logcat -c
adb logcat AndroidRuntime:E ActivityManager:I betterkb.perf:D *:S

# перезапуск приложения после переустановки
adb shell am force-stop ru.betterkb.mobile
adb shell am start -n ru.betterkb.mobile/.SettingsActivity
```

При проблемах с IME убедитесь, что сервис виден системе:

```powershell
adb shell ime list -s
adb shell dumpsys input_method | Select-String betterkb
```

Сквозные проверки на устройстве или эмуляторе:

```bash
python3 tools/android_e2e.py --self-test
python3 tools/android_e2e.py --serial <id> --scenario all --out artifacts
# безопасный прогон с бэкапом shared_prefs/betterkb_ui.xml и
# files/engine-data/state.txt и восстановлением в finally:
python3 tools/phone_e2e.py --serial <id> --apk build/betterkb-mobile-debug.apk \
  --scenario all --out artifacts
```

`phone_e2e.py` требует debug APK (`run-as`), хранит бэкапы в
`<backup-dir>/<timestamp>/` (каталог задаётся `--backup-dir`), восстанавливает
состояние даже при падении или таймауте и имеет офлайн `--self-test`. Карта
покрытия по функциям, настройкам и флагам — [testing-matrix.md](testing-matrix.md).

Пилот Maestro для UI-сценариев лежит в [e2e/README.md](../e2e/README.md)
(`e2e/maestro/*.yaml`, запуск `maestro test --config e2e/maestro/config.yaml
e2e/maestro`). Безопасная обёртка `tools/maestro_e2e.py` бэкапит и
восстанавливает те же файлы состояния, принимает `--flow`/`--tag`,
`--apk`, `--serial`/`ANDROID_SERIAL` и имеет офлайн `--self-test`. Нужен
debug APK; обёртка сама запускает `DebugActivity` через `am start -n` и
стримит вывод Maestro. `.github/workflows/android-e2e.yml` запускается
только вручную (`workflow_dispatch`) перед релизом: собирает debug APK,
ставит Maestro CLI, гоняет flows на бесплатном GitHub-hosted `ubuntu-24.04`
с эмулятором API 35 `google_apis` x86_64 (ARM-трансляция
`libndk_translation`), затем запускает `connectedDebugAndroidTest`.

Сценарии (`--scenario`): `all`, `start`, `type`, `swipe`, `delete`, `settings`,
`hold`, `actions`, `launcher`, `ime`. Для сценариев интерфейса нужен debug APK:
`DebugActivity` есть только в нём. Сценарий `ime` проверяет реальный
`BetterKbService` на arm64-устройстве или эмуляторе с поддержкой сторонних IME;
если IME включить не удалось, `all` пишет `SKIP`, а явный `--scenario ime`
завершается ошибкой. На TinyDroid сторонний IME недоступен, поэтому там
проверяется `DebugActivity`.

Ручная проверка плавности строки подсказок на Redmi (после CI-сборки):
пустое поле → ввод → очистка (пустая → непустая → пустая строка кандидатов);
быстрый набор нескольких слов и знаков; принудительное быстрое show→hide и
hide→show; переходы Letters ↔ Emoji search ↔ Clipboard ↔ Editor ↔ Letters;
feedback при видимых/скрытых кандидатах; переключение светлой/тёмной/системной
темы; смена размера/ориентации/one-handed без изменения размера клавиш;
в «Вид → Настройка вида → Продвинутые настройки вида» ползунки 60/400 мс,
0/12 dp, 0/100%, сброс к 200 мс / 6 dp / 65%, живое обновление в превью и
сохранение после повторного открытия. Полный чек-лист и ограничения —
[testing-matrix.md](testing-matrix.md).

Логи производительности пишутся с тегом `betterkb.perf`:
`candidates bg=..ms refresh=..ms ...`, `flick ...`, `swipe trace=...`,
`twoFinger ...`, `EngineHolder open ..ms data=..ms profile=.. profile_ms=.. hints_ms=.. stage_ms=.. engine_ms=..`,
`engine init native=..ms state=..ms refresh=..ms lib=..ms lib_wait=..ms`,
`engine q6 load active=.. ms=.. result=..`, `engine trim active=.. ms=..`,
`engine.tap=... native=..ms act=..ms`.

В debug-сборке structured-логи дополнительно пишутся в приватный файл
`files/logs/betterkb-perf-YYYY-MM-DD.log` (2 МиБ на файл, ротация до 5 файлов,
фоновая запись, заголовок сессии и маркеры start/stop). Выключенный логгер
работает как no-op; release-сборка файлы не создаёт и не платит за форматирование.
Забрать и слить файлы на компьютер:

```bash
python3 tools/pull_debug_logs.py --serial <id> --out betterkb-logs
# один текущий файл без скрипта:
adb exec-out run-as ru.betterkb.mobile cat files/logs/betterkb-perf-$(date +%F).log
```

Формат событий, CLI-опции (`--log LEVEL --log-file PATH`) и карта кода в
[logging.md](logging.md). Старый host-коллектор, читающий logcat
`betterkb.perf`, остаётся совместимым fallback-каналом.

## Обновление и удаление

```powershell
adb install -r build\betterkb-mobile-release.apk   # обновление поверх старой версии
adb uninstall ru.betterkb.mobile                   # удаление
```

## Известные ограничения

- Только `arm64-v8a`; Blood поддерживает цель `android-arm64`, поэтому
  x86/x86_64 библиотек нет.
- Нет встроенной панели эмодзи/настроек Android: эмодзи, темы, буфер,
  редактор, лаунчер, словарь и настройки открываются интерфейсом betterkb.
- Material You (динамические цвета ОС), облачные функции, магазин
  тем/расширений, реклама и аналитика не портированы.
- Синхронизация с полем ввода односторонняя по фрагменту до курсора:
  `onStartInputView`/`onUpdateSelection` пересылают текст до курсора в движок,
  изменения применяются через `deleteSurroundingText` + `commitText`; текст
  после курсора не затрагивается.
- В TinyDroid v0.11.4 нельзя активировать сторонний `InputMethodService`:
  сценарии интерфейса проверяют `DebugActivity`, а активацию IME нужно
  проверять на реальном arm64-устройстве или эмуляторе.
- Release APK не содержит `DebugActivity`; `tools/android_e2e.py` для
  UI-сценариев требует debug-сборку.

## Сборка

См. [build.md](build.md) (раздел «Сборка Android APK») и
[../mobile/README.md](../mobile/README.md). Частые ошибки в
[troubleshooting.md](troubleshooting.md).
