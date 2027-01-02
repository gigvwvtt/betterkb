# Android instrumentation gestures

Instrumented gesture tests live in
`mobile/android/app/src/androidTest/java/ru/betterkb/mobile/`.

- `MagicQuickActionsTest` holds the magic key, slides to a quick action and
  checks the clipboard panel opens. It also checks that the Themes action opens
  the in-place theme picker without cycling, that Close returns to letters, that
  tapping a theme card applies it and closes back to letters, and that releasing
  the magic key without choosing an action cancels.
- `TwoFingerMotionTest` injects real two-pointer `MotionEvent` sequences for
  the symbols tap, shift and caps flicks, one-handed left/right docking and
  accidental second-finger touches while typing.
- `KeyboardTestHarness` computes key and quick-action points from the laid-out
  `KeyboardView` and `Engine.Layout`, injects touch events on the main thread,
  polls bounded conditions and restores preferences and engine state after each
  test.

The standard CI `android` job compiles the test APK with:

```bash
cd mobile/android
./gradlew --no-daemon :app:assembleDebugAndroidTest
```

It does not run connected tests because the standard job has no emulator.

Run the tests on a connected emulator or device after building the native
libraries:

```bash
bash mobile/build.sh --debug
cd mobile/android
./gradlew connectedDebugAndroidTest
```

Or install both APKs and run the runner directly:

```bash
adb install -r ../../build/betterkb-mobile-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w \
  ru.betterkb.mobile.test/androidx.test.runner.AndroidJUnitRunner
```

`TwoFingerMotionTest.accidentalSecondFingerWhileTypingKeepsLettersMode` asserts
the expected behavior for a quick second finger touching and leaving while the
first finger stays on a letter. It fails on builds where that pattern toggles
symbols mode and passes once the two-finger false-positive fix is present.

`EngineLifecycleTest.newFieldResetsTransientLayoutMode` exercises the native
JNI field-input boundary: `newField=1` resets symbols/numbers layouts to
letters, `newField=0` keeps the current layout on the same field, and numeric
fields still select the number pad.
