package ru.betterkb.mobile.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineData;
import ru.betterkb.mobile.engine.EngineDelta;
import ru.betterkb.mobile.engine.NativeEngine;

@RunWith(AndroidJUnit4.class)
public class EngineBridgeBenchTest {
    private Context context;
    private String dataDir;
    private Engine engine;
    private NativeEngine nativeEngine;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dataDir = EngineData.ensure(context);
        File stateFile = new File(dataDir, "state.txt");
        if (stateFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            stateFile.delete();
        }
        final Engine[] holder = new Engine[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Engine created = new Engine(dataDir, "ru");
            created.setSetting("autoCapsBox", false);
            created.setLanguage("ru");
            created.setIncognito(false);
            created.setMode("letters");
            created.setShift("off");
            created.setText("");
            created.refresh();
            created.flushState();
            holder[0] = created;
        });
        engine = holder[0];
        assertNotNull(engine);
        assertTrue(engine.isOpen());
        settle();
        nativeEngine = new NativeEngine(dataDir, "ru");
        assertTrue(nativeEngine.isOpen());
        nativeEngine.setSetting("autoCapsBox", false);
    }

    @After
    public void tearDown() {
        if (nativeEngine != null) {
            nativeEngine.close();
        }
        if (engine != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> engine.close());
        }
        File stateFile = new File(dataDir, "state.txt");
        if (stateFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            stateFile.delete();
        }
    }

    @Test
    public void nativeColdOpenLazy() {
        final int warmups = 2;
        final int measured = 15;
        final long[] samples = new long[measured];
        for (int i = 0; i < warmups; i++) {
            NativeEngine warm = new NativeEngine(dataDir, "ru");
            assertTrue(warm.isOpen());
            warm.close();
        }
        for (int i = 0; i < measured; i++) {
            long t0 = System.nanoTime();
            NativeEngine cold = new NativeEngine(dataDir, "ru");
            long dt = System.nanoTime() - t0;
            assertTrue(cold.isOpen());
            cold.close();
            samples[i] = dt;
        }
        recordSamples("engine_cold_open_ru", 1, samples);
        settle();
    }

    private void settle() {
        SystemClock.sleep(450L);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        SystemClock.sleep(50L);
    }

    private static String repeat(String s, int count) {
        StringBuilder sb = new StringBuilder(s.length() * count);
        for (int i = 0; i < count; i++) sb.append(s);
        return sb.toString();
    }

    private static void recordSamples(String scenario, int iterationsPerSample, long[] samples) {
        for (long sample : samples) {
            BenchReport.record(scenario, iterationsPerSample, sample);
        }
    }

    @Test
    public void engineTapDeferredPath() {
        final String label = "а";
        final int batch = 50;
        final int warmupBatches = 10;
        final int measuredSamples = 25;
        final String expected = repeat(label, batch);
        final long[] samples = new long[measuredSamples];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int b = 0; b < warmupBatches; b++) {
                runEngineTapBatch(label, batch, expected, null);
            }
            for (int s = 0; s < measuredSamples; s++) {
                long[] sample = new long[1];
                runEngineTapBatch(label, batch, expected, sample);
                samples[s] = sample[0];
            }
        });
        recordSamples("engine_tap_deferred_ru", batch, samples);
        settle();
    }

    private void runEngineTapBatch(String label, int batch, String expected, long[] sample) {
        engine.setText("");
        engine.refresh();
        long t0 = sample == null ? 0L : System.nanoTime();
        int ok = 0;
        for (int i = 0; i < batch; i++) {
            if (engine.tap(label)) ok++;
        }
        long dt = sample == null ? 0L : System.nanoTime() - t0;
        assertEquals("label taps accepted", batch, ok);
        assertEquals("text after batch", expected, engine.text());
        if (sample != null) sample[0] = dt;
    }

    @Test
    public void nativeTapDeferredBridge() {
        final String label = "а";
        final int batch = 50;
        final int warmupBatches = 10;
        final int measuredSamples = 25;
        final long[] samples = new long[measuredSamples];
        for (int b = 0; b < warmupBatches; b++) {
            runNativeTapBatch(label, batch, null);
        }
        for (int s = 0; s < measuredSamples; s++) {
            long[] sample = new long[1];
            runNativeTapBatch(label, batch, sample);
            samples[s] = sample[0];
        }
        String snapshot = nativeEngine.stateJson();
        assertTrue(snapshot.contains("\"text\":\"" + repeat(label, batch) + "\""));
        recordSamples("native_tap_deferred_ru", batch, samples);
    }

    private void runNativeTapBatch(String label, int batch, long[] sample) {
        nativeEngine.setText("");
        long t0 = sample == null ? 0L : System.nanoTime();
        int ok = 0;
        for (int i = 0; i < batch; i++) {
            if (nativeEngine.tapDeferred(label, 0.0, 0.0)) ok++;
        }
        long dt = sample == null ? 0L : System.nanoTime() - t0;
        assertEquals("native deferred taps accepted", batch, ok);
        if (sample != null) sample[0] = dt;
    }

    @Test
    public void nativeFastDeltaJson() {
        nativeEngine.setText("привет");
        nativeEngine.stateJson();
        for (int i = 0; i < 100; i++) {
            String warm = nativeEngine.fastStateDeltaJson();
            assertNotNull(warm);
            assertTrue(warm.contains("\"old_len\":6"));
        }
        final int batch = 50;
        final int measuredSamples = 25;
        final long[] samples = new long[measuredSamples];
        for (int s = 0; s < measuredSamples; s++) {
            long t0 = System.nanoTime();
            String last = null;
            for (int i = 0; i < batch; i++) {
                last = nativeEngine.fastStateDeltaJson();
            }
            samples[s] = System.nanoTime() - t0;
            assertNotNull(last);
            assertTrue(last.contains("\"p\":6"));
            assertTrue(last.contains("\"s\":\"\""));
        }
        recordSamples("native_fast_delta_json", batch, samples);
    }

    @Test
    public void nativeStateJson() {
        assertTrue(nativeEngine.setText("привет мир"));
        for (int i = 0; i < 100; i++) {
            String snapshot = nativeEngine.stateJson();
            assertTrue(snapshot.contains("\"text\":\"привет мир\""));
        }
        final int batch = 50;
        final int measuredSamples = 25;
        final long[] samples = new long[measuredSamples];
        for (int s = 0; s < measuredSamples; s++) {
            long t0 = System.nanoTime();
            String last = null;
            for (int i = 0; i < batch; i++) {
                last = nativeEngine.stateJson();
            }
            samples[s] = System.nanoTime() - t0;
            assertNotNull(last);
            assertTrue(last.contains("\"settings\""));
            assertTrue(last.contains("\"text\":\"привет мир\""));
        }
        recordSamples("native_state_json", batch, samples);
    }

    @Test
    public void engineRefreshFull() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            engine.setText("привет мир");
            engine.refresh();
        });
        settle();
        final int batch = 50;
        final int measuredSamples = 25;
        final long[] samples = new long[measuredSamples];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int w = 0; w < 20; w++) {
                for (int i = 0; i < batch; i++) engine.refresh();
            }
            for (int s = 0; s < measuredSamples; s++) {
                long t0 = System.nanoTime();
                for (int i = 0; i < batch; i++) engine.refresh();
                samples[s] = System.nanoTime() - t0;
                assertEquals("привет мир", engine.text());
                assertEquals("ru", engine.lang());
            }
        });
        recordSamples("engine_refresh_full", batch, samples);
        settle();
    }

    @Test
    public void utf8EmojiAndLongTextRoundTrip() throws Exception {
        String mixed = "Привет, мир! 😀Ё \"кавычки\" \\ слэш\nстрока";
        assertTrue(nativeEngine.setText(mixed));
        assertEquals(mixed, new JSONObject(nativeEngine.stateJson()).getString("text"));
        assertEquals(mixed, new JSONObject(nativeEngine.fastStateJson()).getString("text"));

        StringBuilder longBuilder = new StringBuilder();
        for (int i = 0; i < 80; i++) longBuilder.append("Привет😀 ");
        String longText = longBuilder.toString();
        assertTrue(nativeEngine.setText(longText));
        assertEquals(longText, new JSONObject(nativeEngine.stateJson()).getString("text"));
        assertEquals(longText, new JSONObject(nativeEngine.fastStateJson()).getString("text"));

        String base = "старт";
        assertTrue(nativeEngine.setText(base));
        nativeEngine.stateJson();
        String next = "старт 😀 \"x\"\n" + longText;
        assertTrue(nativeEngine.setText(next));
        JSONObject delta = new JSONObject(nativeEngine.fastStateDeltaJson());
        assertEquals(next, EngineDelta.applyTextDelta(base, delta.getInt("p"),
                delta.getInt("old_len"), delta.getString("s")));
        assertEquals(next, new JSONObject(nativeEngine.stateJson()).getString("text"));

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            assertTrue(engine.setText(base));
            engine.refresh();
            assertTrue(engine.setText(next));
            assertEquals(next, engine.text());
        });
    }
}
