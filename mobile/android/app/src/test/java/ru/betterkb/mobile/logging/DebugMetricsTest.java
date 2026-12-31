package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import ru.betterkb.mobile.BuildConfig;

public class DebugMetricsTest {
    @Before
    public void setUp() {
        assumeTrue(BuildConfig.DEBUG);
        DebugMetrics.resetForTests();
    }

    @After
    public void tearDown() {
        DebugMetrics.resetForTests();
    }

    @Test
    public void disabledMetricsAreNoOp() {
        DebugMetrics.configure(false, 8);
        DebugMetrics.increment("tap");
        DebugMetrics.observe("save_ms", 12);
        assertFalse(DebugMetrics.isEnabled());
        assertEquals(0, DebugMetrics.size());
        assertEquals(0L, DebugMetrics.count("tap"));
        assertEquals("", DebugMetrics.snapshotText());
    }

    @Test
    public void countersAndHistogramsProduceSnapshot() {
        DebugMetrics.configure(true, 8);
        assertTrue(DebugMetrics.isEnabled());
        DebugMetrics.increment("tap");
        DebugMetrics.increment("tap");
        DebugMetrics.observe("save_ms", 4);
        DebugMetrics.observe("save_ms", 9);
        DebugMetrics.observe("save_ms", 7);
        assertEquals(2, DebugMetrics.size());
        assertEquals(2L, DebugMetrics.count("tap"));
        assertEquals(20L, DebugMetrics.sum("save_ms"));
        String text = DebugMetrics.snapshotText();
        assertTrue(text.contains("metric name=tap count=2 min=1 max=1 sum=2 avg=1"));
        assertTrue(text.contains("metric name=save_ms count=3 min=4 max=9 sum=20 avg=6"));
    }

    @Test
    public void capacityBoundsEntriesAndCountsDrops() {
        DebugMetrics.configure(true, 2);
        DebugMetrics.increment("a");
        DebugMetrics.increment("b");
        DebugMetrics.increment("c");
        DebugMetrics.increment("a");
        assertEquals(2, DebugMetrics.size());
        assertEquals(1L, DebugMetrics.dropped());
        assertEquals(2L, DebugMetrics.count("a"));
        assertEquals(0L, DebugMetrics.count("c"));
        assertTrue(DebugMetrics.snapshotText()
                .contains("metric name=metrics.dropped count=1 min=1 max=1 sum=1 avg=1"));
        DebugMetrics.clear();
        assertEquals(0, DebugMetrics.size());
        assertEquals("", DebugMetrics.snapshotText());
    }
}
