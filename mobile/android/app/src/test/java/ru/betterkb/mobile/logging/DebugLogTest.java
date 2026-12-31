package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;

public class DebugLogTest {
    @Test
    public void configDefaultsAndClamps() {
        DebugLogConfig disabled = DebugLogConfig.disabled();
        assertFalse(disabled.enabled);
        assertFalse(DebugLogConfig.debugDefaults(new File("/tmp/x")).directory.getPath().isEmpty());
        DebugLogConfig clamped = new DebugLogConfig(true, null, null, "", 0, 0, 0);
        assertEquals(LogLevel.DEBUG, clamped.minLevel);
        assertEquals(DebugLogConfig.DEFAULT_PREFIX, clamped.filePrefix);
        assertEquals(DebugLogConfig.DEFAULT_MAX_FILE_BYTES, clamped.maxFileBytes);
        assertEquals(DebugLogConfig.DEFAULT_MAX_FILES, clamped.maxFiles);
        assertEquals(DebugLogConfig.DEFAULT_QUEUE_CAPACITY, clamped.queueCapacity);
        DebugLogConfig tuned = clamped.withLimits(4096, 2).withQueueCapacity(8).withMinLevel(LogLevel.WARN);
        assertEquals(4096, tuned.maxFileBytes);
        assertEquals(2, tuned.maxFiles);
        assertEquals(8, tuned.queueCapacity);
        assertEquals(LogLevel.WARN, tuned.minLevel);
        assertTrue(tuned.enabled);
    }

    @Test
    public void disabledFacadeIsNoOpAndSafeBeforeInit() {
        assertFalse(DebugLog.isEnabled());
        DebugLog.d("tag", "message");
        DebugLog.e("tag", "boom", new IllegalStateException("x"));
        DebugLog.session("noop");
        DebugLog.shutdown();
        assertFalse(DebugLog.isEnabled());
    }
}
