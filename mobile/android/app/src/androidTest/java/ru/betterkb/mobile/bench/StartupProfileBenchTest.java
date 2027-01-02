package ru.betterkb.mobile.bench;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineData;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.engine.NativeEngine;
import ru.betterkb.mobile.ui.KeyboardView;

/**
 * Cold-start phase profile on the public RU profile.
 *
 * <p>Uses only APIs present on dev so the same test APK can measure both the
 * current and compare_ref application APKs in one emulator job. Scenarios use
 * BKB_BENCH nanosecond samples consumed by bench_trend.py as android.*
 * microsecond medians. Each phase is sampled repeatedly after an in-process
 * warmup pass; staged data is deleted only for the cold staging and holder
 * scenarios.
 */
@RunWith(AndroidJUnit4.class)
public class StartupProfileBenchTest {
    private static final long READY_TIMEOUT_SECONDS = 30L;
    private static final int COLD_SAMPLES = 3;
    private static final int STAGE_SAMPLES = 3;
    private static final int OPEN_SAMPLES = 5;
    private static final int VIEW_SAMPLES = 3;

    private Context context;
    private String dataDir;

    @After
    public void tearDown() {
        Engine ready = EngineHolder.peek();
        if (ready != null) {
            ready.close();
        }
        if (context == null) return;
        File state = new File(dataDir == null
                ? new File(context.getFilesDir(), "engine-data").getAbsolutePath()
                : dataDir, "state.txt");
        if (state.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            state.delete();
        }
    }

    @Test
    public void startupProfileRu() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dataDir = new File(context.getFilesDir(), "engine-data").getAbsolutePath();
        warmProcess();

        measureColdDataStage();
        measureWarmDataStage();
        measureColdQ6Stage();
        measureNativeOpen();
        measureEngineOpen();
        measureKeyboardView();
        measureHolderFirstLaunch();
        measureHolderCold();
        measureHolderWarm();
    }

    private void warmProcess() {
        EngineData.ensure(context);
        for (int i = 0; i < 2; i++) {
            NativeEngine nativeOpen = new NativeEngine(dataDir, "ru");
            assertTrue("warm native open", nativeOpen.isOpen());
            nativeOpen.close();
            Engine engine = new Engine(dataDir, "ru");
            assertTrue("warm engine open", engine.isOpen());
            engine.close();
        }
        measureViewOnce();
        SystemClock.sleep(300L);
    }

    private void measureColdDataStage() {
        for (int i = 0; i < STAGE_SAMPLES; i++) {
            deleteTree(new File(dataDir));
            long start = System.nanoTime();
            dataDir = EngineData.ensureForStartup(context, "ru", true);
            BenchReport.record("startup_data_stage_cold_ru", 1, System.nanoTime() - start);
        }
    }

    private void measureWarmDataStage() {
        for (int i = 0; i < STAGE_SAMPLES; i++) {
            long start = System.nanoTime();
            dataDir = EngineData.ensureForStartup(context, "ru", true);
            BenchReport.record("startup_data_stage_warm_ru", 1, System.nanoTime() - start);
        }
    }

    private void measureColdQ6Stage() {
        for (int i = 0; i < STAGE_SAMPLES; i++) {
            File q6 = new File(dataDir, "q6_ru.bin");
            //noinspection ResultOfMethodCallIgnored
            q6.delete();
            long start = System.nanoTime();
            EngineData.ensureForStartupQ6(context, "ru");
            BenchReport.record("startup_q6_stage_cold_ru", 1, System.nanoTime() - start);
        }
    }

    private void measureNativeOpen() {
        for (int i = 0; i < 2; i++) {
            NativeEngine warm = new NativeEngine(dataDir, "ru");
            warm.close();
        }
        NativeEngine logged = null;
        for (int i = 0; i < OPEN_SAMPLES; i++) {
            long start = System.nanoTime();
            NativeEngine nativeOpen = new NativeEngine(dataDir, "ru");
            long elapsed = System.nanoTime() - start;
            assertTrue("native engine open", nativeOpen.isOpen());
            BenchReport.record("startup_native_open_ru", 1, elapsed);
            if (logged == null) logged = nativeOpen;
            else nativeOpen.close();
        }
        logged.setLog("debug", 1024);
        recordInitPhases("startup_native_phase", logged.drainLog());
        logged.close();
    }

    private void measureEngineOpen() {
        for (int i = 0; i < COLD_SAMPLES; i++) {
            deleteState();
            long start = System.nanoTime();
            Engine engine = new Engine(dataDir, "ru");
            long elapsed = System.nanoTime() - start;
            assertTrue("engine open", engine.isOpen());
            BenchReport.record("startup_engine_open_ru", 1, elapsed);
            engine.close();
        }
    }

    private void measureKeyboardView() {
        for (int i = 0; i < VIEW_SAMPLES; i++) {
            long start = System.nanoTime();
            measureViewOnce();
            BenchReport.record("startup_keyboard_view_ru", 1, System.nanoTime() - start);
        }
    }

    private void measureViewOnce() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            KeyboardView view = new KeyboardView(context);
            view.release();
        });
    }

    private void measureHolderFirstLaunch() throws Exception {
        closeHeldEngine();
        context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE).edit().clear().commit();
        deleteTree(new File(dataDir));
        long start = System.nanoTime();
        Engine first = resetAndAwaitReady();
        BenchReport.record("startup_holder_first_launch_ru", 1, System.nanoTime() - start);
        assertNotNull("first launch engine", first);
        assertTrue("first launch engine open", first.isOpen());
        SystemClock.sleep(250L);
    }

    private void measureHolderCold() throws Exception {
        for (int i = 0; i < COLD_SAMPLES; i++) {
            closeHeldEngine();
            deleteTree(new File(dataDir));
            long start = System.nanoTime();
            Engine engine = resetAndAwaitReady();
            BenchReport.record("startup_holder_cold_ru", 1, System.nanoTime() - start);
            assertNotNull("cold engine holder", engine);
            assertTrue("cold engine open", engine.isOpen());
            SystemClock.sleep(250L);
        }
    }

    private void measureHolderWarm() throws Exception {
        for (int i = 0; i < COLD_SAMPLES; i++) {
            closeHeldEngine();
            long start = System.nanoTime();
            Engine engine = resetAndAwaitReady();
            BenchReport.record("startup_holder_warm_ru", 1, System.nanoTime() - start);
            assertNotNull("warm engine holder", engine);
            assertTrue("warm engine open", engine.isOpen());
            SystemClock.sleep(250L);
        }
    }

    private void closeHeldEngine() {
        Engine ready = EngineHolder.peek();
        if (ready != null) ready.close();
    }

    private Engine resetAndAwaitReady() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Engine> result = new AtomicReference<>();
        EngineHolder.switchProfile(context, "public");
        EngineHolder.whenReady(context, engine -> {
            result.set(engine);
            done.countDown();
        });
        assertTrue("engine ready timeout", done.await(READY_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return result.get();
    }

    private void deleteState() {
        File state = new File(dataDir, "state.txt");
        if (state.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            state.delete();
        }
    }

    private static void recordInitPhases(String prefix, String log) {
        if (log == null || log.isEmpty()) return;
        String[] fields = {"total_us", "load_us", "dict_us", "next_us",
                "config_us", "layout_us", "morph_us", "switch_us"};
        for (String field : fields) {
            Matcher m = Pattern.compile("(?:^|\\s)" + field + "=(\\d+)").matcher(log);
            if (!m.find()) continue;
            long micros = Long.parseLong(m.group(1));
            if (micros > 0L) {
                BenchReport.record(prefix + "_" + field, 1, micros * 1000L);
            }
        }
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteTree(child);
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
