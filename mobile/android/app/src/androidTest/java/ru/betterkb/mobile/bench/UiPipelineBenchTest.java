package ru.betterkb.mobile.bench;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import ru.betterkb.mobile.DebugActivity;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.input.SwipeTrace;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.ui.KeyboardView;

/**
 * Instrumentation timings for the keyboard UI pipeline: touch routing, key hit
 * testing, candidate strip, key drawing, swipe traces and panels. Uses only
 * public APIs that exist on the baseline dev APK so the same test APK can run
 * against both current and baseline application builds.
 */
@RunWith(AndroidJUnit4.class)
public class UiPipelineBenchTest {
    private static final String[] FLAGS = {
            "flag_emoji_search_split",
            "flag_emoji_search_row",
    };
    private static final int DRAW_WARMUP = 10;
    private static final int DRAW_ITERS = 200;
    private static final int DRAW_TRIALS = 5;
    private static final int TOUCH_WARMUP = 50;
    private static final int TOUCH_ITERS = 20000;
    private static final int TOUCH_TRIALS = 5;
    private static final int MOVE_COUNT = 8;
    private static volatile double cpuSink;

    private ActivityScenario<DebugActivity> scenario;
    private KeyboardView view;
    private boolean recording = true;

    @Before
    public void setUp() {
        scenario = ActivityScenario.launch(DebugActivity.class);
        final boolean[] ready = {false};
        waitUntil("debug keyboard ready", 10_000L, () -> {
            scenario.onActivity(activity -> {
                KeyboardView v = activity.findViewById(R.id.debug_keyboard_view);
                ready[0] = v != null && v.isReady() && v.getWidth() > 0 && v.getHeight() > 0;
            });
            return ready[0];
        });
        scenario.onActivity(activity -> view = activity.findViewById(R.id.debug_keyboard_view));
        onMain(() -> {
            view.setFeedback(false, false);
            view.setOneHandedSide("off");
            view.setKeyboardSize("M");
            Engine engine = view.engine();
            for (String flag : FLAGS) engine.setSetting(flag, false);
            engine.setLanguage("ru");
            engine.setMode("letters");
            engine.setShift("off");
            engine.setIncognito(false);
            engine.setText("");
            engine.flushState();
            view.setPanelMode(PanelMode.LETTERS);
            view.resetText("");
            view.syncFromEngine();
            view.invalidate();
        });
    }

    @After
    public void tearDown() {
        if (scenario != null) scenario.close();
    }

    @Test
    public void uiPipeline() {
        recording = false;
        runAllScenarios();
        SystemClock.sleep(2000L);
        recording = true;
        runAllScenarios();
    }

    private void runAllScenarios() {
        onMain(() -> view.resetText(""));
        runCpuCalibration();
        runTouchScenarios();
        runPlainDrawScenario();
        seedCandidates();
        runCandidateTouchAndDrawScenarios();
        runSwipeTraceDrawScenario();
        runOneHandedDrawScenario();
        runEmojiDrawScenario();
        runEmojiRibbonDrawScenario();
        runSwipeTraceScenario();
        runViewStateScenarios();
    }

    private void runCpuCalibration() {
        measure("cpu_calibration", 5, 1000, 5, () -> {
            double x = 1.0;
            for (int i = 1; i <= 4000; i++) {
                x += (i & 7) * 0.25 + x * 0.0001;
            }
            cpuSink = x;
        });
    }

    private void runTouchScenarios() {
        final float[] keyPoint = new float[2];
        onMain(() -> {
            Engine.Layout layout = view.engine().layout();
            Engine.Key letter = null;
            for (Engine.Key key : layout.keys) {
                if (key.kind == 1) {
                    letter = key;
                    break;
                }
            }
            if (letter == null) throw new AssertionError("no letter key in layout");
            keyPoint[0] = view.contentLeft() + letter.x * view.xScale();
            keyPoint[1] = view.stripHeight() + letter.y * view.yScale();
        });
        final MotionEvent down = touchEvent(0L, 0L, MotionEvent.ACTION_DOWN, keyPoint[0], keyPoint[1]);
        final MotionEvent cancel = touchEvent(0L, 1L, MotionEvent.ACTION_CANCEL, keyPoint[0], keyPoint[1]);
        final MotionEvent[] moves = new MotionEvent[MOVE_COUNT];
        float step = 7f * density();
        for (int i = 0; i < MOVE_COUNT; i++) {
            moves[i] = touchEvent(0L, i + 2L, MotionEvent.ACTION_MOVE,
                    keyPoint[0] + step * (i + 1), keyPoint[1]);
        }
        final MotionEvent cancelMoved = touchEvent(0L, 20L, MotionEvent.ACTION_CANCEL,
                keyPoint[0] + step * MOVE_COUNT, keyPoint[1]);
        try {
            onMain(() -> {
                measure("touch_down_cancel_letter", TOUCH_WARMUP, TOUCH_ITERS, TOUCH_TRIALS, () -> {
                    view.dispatchTouchEvent(down);
                    view.dispatchTouchEvent(cancel);
                });
                measure("touch_move_swipe_trace", TOUCH_WARMUP / 2, TOUCH_ITERS, TOUCH_TRIALS, () -> {
                    view.dispatchTouchEvent(down);
                    for (MotionEvent move : moves) view.dispatchTouchEvent(move);
                    view.dispatchTouchEvent(cancelMoved);
                });
            });
        } finally {
            down.recycle();
            cancel.recycle();
            cancelMoved.recycle();
            for (MotionEvent move : moves) move.recycle();
        }
    }

    private void runPlainDrawScenario() {
        onMain(() -> {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            measure("view_draw_letters", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                    () -> view.draw(canvas));
            bitmap.recycle();
        });
    }

    private void seedCandidates() {
        onMain(() -> {
            Engine engine = view.engine();
            engine.setText("");
            String word = "привет";
            for (int i = 0; i < word.length(); i++) {
                engine.tap(word.substring(i, i + 1));
            }
            engine.expandCandidates();
            view.syncFromEngine();
            view.invalidate();
        });
        SystemClock.sleep(250L);
    }

    private void runCandidateTouchAndDrawScenarios() {
        final float[] candidatePoint = new float[2];
        onMain(() -> {
            candidatePoint[0] = view.contentLeft() + view.contentWidth() / 2f;
            candidatePoint[1] = view.stripHeight() / 2f;
        });
        final MotionEvent down = touchEvent(0L, 0L, MotionEvent.ACTION_DOWN,
                candidatePoint[0], candidatePoint[1]);
        final MotionEvent cancel = touchEvent(0L, 1L, MotionEvent.ACTION_CANCEL,
                candidatePoint[0], candidatePoint[1]);
        try {
            onMain(() -> {
                Bitmap warm = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                view.draw(new Canvas(warm));
                warm.recycle();
                measure("touch_candidate_down_cancel", TOUCH_WARMUP, TOUCH_ITERS, TOUCH_TRIALS, () -> {
                    view.dispatchTouchEvent(down);
                    view.dispatchTouchEvent(cancel);
                });
                Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                measure("view_draw_letters_candidates", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                        () -> view.draw(canvas));
                bitmap.recycle();
            });
        } finally {
            down.recycle();
            cancel.recycle();
        }
    }

    private void runSwipeTraceDrawScenario() {
        final float[] point = new float[2];
        onMain(() -> {
            Engine.Key letter = firstLetter();
            point[0] = view.contentLeft() + letter.x * view.xScale();
            point[1] = view.stripHeight() + letter.y * view.yScale();
        });
        final MotionEvent down = touchEvent(0L, 0L, MotionEvent.ACTION_DOWN, point[0], point[1]);
        final MotionEvent move = touchEvent(0L, 1L, MotionEvent.ACTION_MOVE, point[0] + 120f, point[1]);
        final MotionEvent cancel = touchEvent(0L, 2L, MotionEvent.ACTION_CANCEL, point[0] + 120f, point[1]);
        try {
            onMain(() -> {
                view.dispatchTouchEvent(down);
                view.dispatchTouchEvent(move);
                Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                measure("view_draw_swipe_trace", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                        () -> view.draw(canvas));
                bitmap.recycle();
                view.dispatchTouchEvent(cancel);
            });
        } finally {
            down.recycle();
            move.recycle();
            cancel.recycle();
        }
    }

    private void runOneHandedDrawScenario() {
        onMain(() -> {
            view.setOneHandedSide("left");
            view.syncFromEngine();
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            measure("view_draw_one_handed", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                    () -> view.draw(canvas));
            bitmap.recycle();
            view.setOneHandedSide("off");
            view.syncFromEngine();
        });
    }

    private void runEmojiDrawScenario() {
        onMain(() -> {
            view.setPanelMode(PanelMode.EMOJI);
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            measure("view_draw_emoji", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                    () -> view.draw(canvas));
            bitmap.recycle();
            view.setPanelMode(PanelMode.LETTERS);
        });
    }

    private void runEmojiRibbonDrawScenario() {
        onMain(() -> {
            Engine engine = view.engine();
            engine.setSetting("flag_emoji_search_row", true);
            view.setPanelMode(PanelMode.EMOJI);
            view.emojiPanel().toggleSearch();
            view.syncFromEngine();
            int width = view.getWidth();
            int originalHeight = view.getHeight();
            int height = originalHeight + (int) Math.ceil(view.emojiRibbonHeight());
            view.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY));
            view.layout(0, 0, width, height);
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            measure("view_draw_emoji_ribbon", DRAW_WARMUP, DRAW_ITERS, DRAW_TRIALS,
                    () -> view.draw(canvas));
            bitmap.recycle();
            view.emojiPanel().toggleSearch();
            view.setPanelMode(PanelMode.LETTERS);
            engine.setSetting("flag_emoji_search_row", false);
            view.syncFromEngine();
            view.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(originalHeight,
                            android.view.View.MeasureSpec.EXACTLY));
            view.layout(0, 0, width, originalHeight);
        });
    }

    private void runViewStateScenarios() {
        onMain(() -> {
            measure("view_reload_from_state", DRAW_WARMUP, 50, DRAW_TRIALS,
                    () -> view.reloadFromState());
            measure("view_attach_existing", DRAW_WARMUP, 50, DRAW_TRIALS, () -> {
                view.release();
                view.start();
            });
        });
    }

    private void runSwipeTraceScenario() {
        final SwipeTrace trace = new SwipeTrace();
        measure("swipe_trace_add_clear", 20, 50000, 5, () -> {
            trace.clear();
            for (int i = 0; i < 100; i++) {
                trace.add(i * 3f, i * 2f);
            }
        });
    }

    private Engine.Key firstLetter() {
        for (Engine.Key key : view.engine().layout().keys) {
            if (key.kind == 1) return key;
        }
        throw new AssertionError("no letter key in layout");
    }

    private float density() {
        return view.getResources().getDisplayMetrics().density;
    }

    private void measure(String scenarioName, int warmup, int iterations, int trials,
                         Runnable body) {
        if (iterations <= 0 || trials <= 0) {
            throw new IllegalArgumentException("iterations and trials must be > 0");
        }
        for (int i = 0; i < warmup; i++) body.run();
        for (int trial = 0; trial < trials; trial++) {
            long start = System.nanoTime();
            long cpuStart = SystemClock.currentThreadTimeMillis();
            for (int i = 0; i < iterations; i++) body.run();
            long total = System.nanoTime() - start;
            long cpuMs = SystemClock.currentThreadTimeMillis() - cpuStart;
            if (recording) {
                BenchReport.record(scenarioName, iterations, total);
                if (cpuMs > 0) {
                    BenchReport.record(scenarioName + "_cpu", iterations, cpuMs * 1_000_000L);
                }
            }
        }
    }

    private void onMain(Runnable action) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
    }

    private void waitUntil(String what, long timeoutMs, Condition condition) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            if (condition.ok()) return;
            SystemClock.sleep(25L);
        }
        throw new AssertionError("Timed out after " + timeoutMs + "ms waiting for " + what);
    }

    private interface Condition {
        boolean ok();
    }

    private static MotionEvent touchEvent(long downTime, long eventTime, int action, float x, float y) {
        MotionEvent.PointerProperties[] props = {new MotionEvent.PointerProperties()};
        props[0].id = 0;
        props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
        coords[0].x = x;
        coords[0].y = y;
        coords[0].pressure = 1f;
        coords[0].size = 1f;
        return MotionEvent.obtain(downTime, eventTime, action, 1, props, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    }
}
