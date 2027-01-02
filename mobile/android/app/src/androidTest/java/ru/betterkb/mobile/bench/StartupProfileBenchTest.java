package ru.betterkb.mobile.bench;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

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
 * microsecond medians. The test deletes staged public data before its own
 * cold measurements; warm_bench already warmed the process and assets.
 */
@RunWith(AndroidJUnit4.class)
public class StartupProfileBenchTest {
    private static final long READY_TIMEOUT_SECONDS = 30L;

    private Context context;
    private String dataDir;

    @After
    public void tearDown() {
        Engine ready = EngineHolder.peek();
        if (ready != null) {
            ready.close();
        }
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
        context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE).edit().clear().commit();
        dataDir = new File(context.getFilesDir(), "engine-data").getAbsolutePath();
        deleteTree(new File(dataDir));
        File state = new File(dataDir, "state.txt");
        if (state.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            state.delete();
        }

        long coldStart = System.nanoTime();
        Engine cold = awaitReady();
        BenchReport.record("startup_holder_cold_ru", 1, System.nanoTime() - coldStart);
        assertNotNull("cold engine holder", cold);
        assertTrue("cold engine open", cold.isOpen());

        long viewStart = System.nanoTime();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            KeyboardView view = new KeyboardView(context);
            view.release();
        });
        BenchReport.record("startup_keyboard_view_ru", 1, System.nanoTime() - viewStart);

        long warmStart = System.nanoTime();
        EngineHolder.switchProfile(context, "public");
        Engine warm = awaitReady();
        BenchReport.record("startup_holder_warm_ru", 1, System.nanoTime() - warmStart);
        assertNotNull("warm engine holder", warm);
        assertTrue("warm engine open", warm.isOpen());
        warm.close();

        deleteTree(new File(dataDir));
        long stageStart = System.nanoTime();
        dataDir = EngineData.ensureForStartup(context, "ru", true);
        BenchReport.record("startup_data_stage_cold_ru", 1, System.nanoTime() - stageStart);

        long q6StageStart = System.nanoTime();
        EngineData.ensureForStartupQ6(context, "ru");
        BenchReport.record("startup_q6_stage_cold_ru", 1, System.nanoTime() - q6StageStart);

        long nativeStart = System.nanoTime();
        NativeEngine nativeOpen = new NativeEngine(dataDir, "ru");
        BenchReport.record("startup_native_open_ru", 1, System.nanoTime() - nativeStart);
        assertTrue("native engine open", nativeOpen.isOpen());
        nativeOpen.close();

        File freshState = new File(dataDir, "state.txt");
        if (freshState.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            freshState.delete();
        }
        long engineStart = System.nanoTime();
        Engine engine = new Engine(dataDir, "ru");
        BenchReport.record("startup_engine_open_ru", 1, System.nanoTime() - engineStart);
        assertTrue("engine open", engine.isOpen());
        engine.close();

        NativeEngine q6Open = new NativeEngine(dataDir, "ru");
        long q6LoadStart = System.nanoTime();
        assertTrue("q6 load", q6Open.ensureQ6());
        BenchReport.record("startup_q6_load_ru", 1, System.nanoTime() - q6LoadStart);
        q6Open.close();
        assertTrue("staged data present", new File(dataDir, "ru_frequency.bkdict").isFile());
    }

    private Engine awaitReady() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Engine> result = new AtomicReference<>();
        EngineHolder.whenReady(context, engine -> {
            result.set(engine);
            done.countDown();
        });
        assertTrue("engine ready timeout", done.await(READY_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return result.get();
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
