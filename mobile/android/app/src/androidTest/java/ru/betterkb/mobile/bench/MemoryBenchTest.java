package ru.betterkb.mobile.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineData;

/**
 * Process memory profiles for the public RU engine with default Q6 state.
 *
 * <p>Runs against the current test APK and either the current or compare_ref
 * application APK, so it uses only long-standing public Engine/NativeEngine and
 * EngineData APIs. Values are logged as {@code BKB_BENCH} memory lines and
 * aggregated by {@code tools/ci/bench_trend.py}.
 */
@RunWith(AndroidJUnit4.class)
public class MemoryBenchTest {
    private static final int SAMPLES = 5;
    private static final long SAMPLE_SETTLE_MS = 500L;

    private Context context;
    private String dataDir;
    private Engine engine;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dataDir = EngineData.ensure(context);
        File stateFile = new File(dataDir, "state.txt");
        if (stateFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            stateFile.delete();
        }
    }

    @After
    public void tearDown() {
        if (engine != null) {
            final Engine toClose = engine;
            engine = null;
            InstrumentationRegistry.getInstrumentation().runOnMainSync(toClose::close);
        }
        File stateFile = new File(dataDir, "state.txt");
        if (stateFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            stateFile.delete();
        }
    }

    @Test
    public void processMemoryRuPublicQ6() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Engine created = new Engine(dataDir, "ru");
            created.setSetting("autoCapsBox", false);
            created.setMode("letters");
            created.setShift("off");
            created.setIncognito(false);
            created.setText("");
            created.refresh();
            engine = created;
        });
        assertNotNull(engine);
        assertTrue("engine open", engine.isOpen());
        assertEquals("ru", engine.lang());

        settle();
        sampleProcess("memory_open");

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            assertTrue("switch to en", engine.setLanguage("en"));
            assertTrue("switch back to ru", engine.setLanguage("ru"));
            engine.trimMemory();
        });
        assertTrue("engine open after language cycle", engine.isOpen());
        assertEquals("ru", engine.lang());

        settle();
        sampleProcess("memory_trimmed");
    }

    private void sampleProcess(String phase) {
        ActivityManager activityManager = (ActivityManager) context.getSystemService(
                Context.ACTIVITY_SERVICE);
        assertNotNull("ActivityManager", activityManager);
        int pid = Process.myPid();
        for (int sample = 0; sample < SAMPLES; sample++) {
            SystemClock.sleep(SAMPLE_SETTLE_MS);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();

            Debug.MemoryInfo[] infos = activityManager.getProcessMemoryInfo(new int[]{pid});
            assertTrue("process memory info", infos != null && infos.length > 0);
            Debug.MemoryInfo info = infos[0];
            long nativeAlloc = Debug.getNativeHeapAllocatedSize();
            long nativeSize = Debug.getNativeHeapSize();
            long nativeFree = Debug.getNativeHeapFreeSize();

            int totalPss = info.getTotalPss();
            int totalPrivateDirty = info.getTotalPrivateDirty();
            int totalSharedDirty = info.getTotalSharedDirty();
            assertTrue("totalPss > 0", totalPss > 0);
            assertTrue("native heap alloc > 0", nativeAlloc > 0);
            assertTrue("native heap size > 0", nativeSize > 0);

            BenchReport.recordMemory(phase + "_total_pss", totalPss, "kB");
            recordPositive(phase + "_native_pss", info.nativePss, "kB");
            recordPositive(phase + "_dalvik_pss", info.dalvikPss, "kB");
            recordPositive(phase + "_other_pss", info.otherPss, "kB");
            recordPositive(phase + "_total_private_dirty", totalPrivateDirty, "kB");
            recordPositive(phase + "_total_shared_dirty", totalSharedDirty, "kB");
            recordPositive(phase + "_native_heap_alloc", nativeAlloc, "bytes");
            recordPositive(phase + "_native_heap_size", nativeSize, "bytes");
            recordPositive(phase + "_native_heap_free", nativeFree, "bytes");
        }
    }

    private static void recordPositive(String metric, long value, String unit) {
        if (value > 0) {
            BenchReport.recordMemory(metric, value, unit);
        }
    }

    private void settle() {
        SystemClock.sleep(1000L);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        SystemClock.sleep(200L);
    }
}
