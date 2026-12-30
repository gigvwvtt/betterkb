# Android-слой: карта кода

## Поток данных

```text
data/ + assets/data
        │
        ▼
EngineData.ensure() ──► filesDir/engine-data
        │
        ▼
Engine (Java JSON-мост) ──► NativeEngine (JNI) ──► libbetterkb_jni.so
                                                      │
                                                      ▼
                                            libbetterkb_core.so
                                            (app/betterkb-mobile/mobile.blood)
                                                      │
                                                      ▼
                                              pkg/kb (движок)
```

- **`app/betterkb-mobile/mobile.blood`** — экспортирует C ABI `bkb_*`:
  состояние, раскладка, тапы, свайпы, темы, настройки, буфер, словарь.
- **`mobile/android/app/src/main/jni/betterkb_jni.c`** — тонкий JNI-мост:
  превращает `jstring` в UTF-8 буферы и вызывает `bkb_*`.
- **`NativeEngine.java`** — Java-объявления `native*` методов и handle.
- **`Engine.java`** — разбирает JSON состояния/раскладки, держит `Theme`,
  `Layout`, `Key`, кэш настроек и отложенное сохранение `state.txt`.
- **`KeyboardView.java`** — отрисовка клавиатуры и обработка касаний:
  раскладка, темы, акценты, свайпы, размеры, подсказки.
- **`BetterKbService.java`** — `InputMethodService`: окно IME, insets,
  системные бары, синхронизация текста с `InputConnection`.
- **`MainActivity.java`** — демо-экран и встроенное поле ввода.
- **`UiDialogs.java`** — настройки, темы, эмодзи, буфер, редактор,
  лаунчер и словарь.
- **`KeyboardSize.java`** — 8 пресетов размера `XXS..XXL` по мотивам
  `KeyboardSize`/`KeyboardDimensions` из Fleksy.
- **`PunctuationCycle.java`** — перебор знаков на клавише `.` вертикальным фликом.
- **`Accents.java`** — долгое нажатие: `data/accents.tsv` + фолбэк `ь→ъ`, `е→ё`.

## Где что менять

| Задача | Файлы |
|---|---|
| Новая логика ввода/предиктов | `pkg/kb/*.blood`, при необходимости `app/betterkb-mobile/mobile.blood` |
| Новый JNI-метод | `mobile.blood` → `betterkb_jni.c` → `NativeEngine.java` → `Engine.java` |
| Внешний вид клавиш/подсказок | `KeyboardView.java` |
| Размеры клавиатуры | `KeyboardSize.java`, `KeyboardView.java` |
| Жесты и свайпы | `KeyboardView.java` (`onTouchEvent`), `pkg/kb/keyboard.blood` (`swipe_points`) |
| Настройки | `UiDialogs.java`, `pkg/kb/settings.blood` |
| IME-окно и системные бары | `BetterKbService.java`, `MainActivity.java` |
| Упаковка и сборка | `mobile/build.sh`, `mobile/android/app/build.gradle` |

## Целевая разбивка Java

Сейчас классы крупные и смешивают несколько ответственностей. Дальше
разрезаем без изменения поведения:

```text
ru/betterkb/mobile/
  MainActivity.java
  ime/BetterKbService.java
  engine/NativeEngine.java
  engine/Engine.java
  engine/EngineModels.java       # Theme, Layout, Key
  engine/EngineData.java
  keyboard/KeyboardView.java
  keyboard/KeyboardRenderer.java
  keyboard/KeyboardGeometry.java
  keyboard/KeyboardGestures.java
  keyboard/KeyboardSize.java
  keyboard/PunctuationCycle.java
  keyboard/Accents.java
  prefs/KeyboardPrefs.java
  ui/SettingsDialog.java
  ui/ThemePicker.java
  ui/EmojiPanel.java
  ui/ClipboardPanel.java
  ui/EditorPanel.java
  ui/LauncherPanel.java
  ui/DictionaryPanel.java
```

Правило: чистая логика (раскладка, предикты, словарь, свайпы, автокоррекция)
живёт в `pkg/kb` на Blood, Java остаётся тонким слоем Android UI/JNI.
