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
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineData;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.engine.NativeEngine;
import ru.betterkb.mobile.logging.DebugMetrics;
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

        measureAssetReadOnce();
        measureAssetRead("startup_asset_read_bkdict_ru", "data/ru_frequency.bkdict");
        measureAssetRead("startup_asset_read_txt_ru", "data/ru_frequency.txt");
        measureAssetRead("startup_asset_read_font_ru", "data/fonts/Manrope-Medium.ttf");
        measureAssetRead("startup_asset_read_q6_ru", "data/q6_ru.bin");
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

    private void measureAssetReadOnce() {
        readAsset("data/ru_frequency.bkdict");
        readAsset("data/ru_frequency.txt");
        readAsset("data/fonts/Manrope-Medium.ttf");
        readAsset("data/q6_ru.bin");
    }

    private void measureAssetRead(String scenario, String path) {
        for (int i = 0; i < STAGE_SAMPLES; i++) {
            long start = System.nanoTime();
            long bytes = readAsset(path);
            BenchReport.record(scenario, 1, System.nanoTime() - start);
            assertTrue("asset bytes " + path, bytes > 0L);
        }
    }

    private long readAsset(String path) {
        byte[] buffer = new byte[64 * 1024];
        long total = 0L;
        try (InputStream in = context.getAssets().open(path)) {
            int n;
            while ((n = in.read(buffer)) > 0) total += n;
        } catch (Exception ex) {
            throw new AssertionError("asset read failed: " + path, ex);
        }
        return total;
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
        DebugMetrics.clear();
        long start = System.nanoTime();
        Engine first = resetAndAwaitReady();
        long elapsed = System.nanoTime() - start;
        BenchReport.record("startup_holder_first_launch_ru", 1, elapsed);
        recordHolderMetrics("startup_holder_first_launch", elapsed);
        assertNotNull("first launch engine", first);
        assertTrue("first launch engine open", first.isOpen());
        SystemClock.sleep(250L);
    }

    private void measureHolderCold() throws Exception {
        for (int i = 0; i < COLD_SAMPLES; i++) {
            closeHeldEngine();
            deleteTree(new File(dataDir));
            DebugMetrics.clear();
            long start = System.nanoTime();
            Engine engine = resetAndAwaitReady();
            long elapsed = System.nanoTime() - start;
            BenchReport.record("startup_holder_cold_ru", 1, elapsed);
            recordHolderMetrics("startup_holder_cold", elapsed);
            assertNotNull("cold engine holder", engine);
            assertTrue("cold engine open", engine.isOpen());
            SystemClock.sleep(250L);
        }
    }

    private void measureHolderWarm() throws Exception {
        for (int i = 0; i < COLD_SAMPLES; i++) {
            closeHeldEngine();
            DebugMetrics.clear();
            long start = System.nanoTime();
            Engine engine = resetAndAwaitReady();
            long elapsed = System.nanoTime() - start;
            BenchReport.record("startup_holder_warm_ru", 1, elapsed);
            recordHolderMetrics("startup_holder_warm", elapsed);
            assertNotNull("warm engine holder", engine);
            assertTrue("warm engine open", engine.isOpen());
            SystemClock.sleep(250L);
        }
    }

    private static void recordHolderMetrics(String prefix, long elapsedNs) {
        if (!DebugMetrics.isEnabled()) return;
        long elapsedMs = elapsedNs / 1_000_000L;
        BenchReport.record(prefix + "_elapsed_ms", 1, elapsedMs * 1_000_000L);
        String[] names = {"engine.cold_open_ms", "engine.cold_profile_ms",
                "engine.cold_hints_ms", "engine.cold_stage_ms", "engine.cold_engine_ms",
                "engine.cold_data_ms", "engine.init_total_ms", "data.stage_ms",
                "data.stage.manifest_ms", "data.stage.state_ms", "data.stage.copy_ms",
                "data.stage.marker_ms"};
        for (String name : names) {
            long ms = DebugMetrics.sum(name);
            if (ms > 0L) {
                String suffix = name.replace("engine.cold_", "").replace("engine.", "")
                        .replace("data.stage.", "stage_").replace("_ms", "");
                BenchReport.record(prefix + "_" + suffix + "_ms", 1, ms * 1_000_000L);
            }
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
