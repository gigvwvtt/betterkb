package ru.betterkb.mobile.settings.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SettingsTelemetryTest {
    private static final class RecordingSink implements SettingsTelemetry.Sink {
        boolean enabled = true;
        final List<String> lines = new ArrayList<>();
        final Map<String, Long> counts = new LinkedHashMap<>();
        final Map<String, Long> lastObserved = new LinkedHashMap<>();

        @Override
        public boolean isEnabled() {
            return enabled;
        }

        @Override
        public void log(String tag, String line) {
            assertEquals(SettingsTelemetry.TAG, tag);
            lines.add(line);
        }

        @Override
        public void count(String metric) {
            counts.merge(metric, 1L, Long::sum);
        }

        @Override
        public void observe(String metric, long value) {
            lastObserved.put(metric, value);
        }
    }

    @Test
    public void eventUsesStablePrefixLineAndMetric() {
        RecordingSink sink = new RecordingSink();
        SettingsTelemetry telemetry = new SettingsTelemetry(sink);
        telemetry.event("home.search", "query_len=3 results=2");
        assertEquals(1, sink.lines.size());
        assertEquals("ev=variant.final.home.search query_len=3 results=2",
                sink.lines.get(0));
        assertEquals(Long.valueOf(1), sink.counts.get("variant.final.home.search"));
    }

    @Test
    public void timedAddsDurationFieldAndMsHistogramMetric() {
        RecordingSink sink = new RecordingSink();
        SettingsTelemetry telemetry = new SettingsTelemetry(sink);
        long start = System.nanoTime() - 5_000_000L;
        telemetry.timed("render", "screen=HOME reason=navigation", start);
        assertEquals(1, sink.lines.size());
        String line = sink.lines.get(0);
        assertTrue(line, line.startsWith("ev=variant.final.render screen=HOME reason=navigation"));
        assertTrue(line, line.contains("duration_ms="));
        assertEquals(Long.valueOf(1), sink.counts.get("variant.final.render"));
        assertTrue("timed event records duration histogram",
                sink.lastObserved.containsKey("variant.final.render.ms"));
        assertTrue(sink.lastObserved.get("variant.final.render.ms") >= 0L);
    }

    @Test
    public void fieldsAreBoundedAndNewlinesAreRemoved() {
        StringBuilder fields = new StringBuilder("a=1\nb=2\r\nc=");
        for (int i = 0; i < 400; i++) fields.append('x');
        String line = SettingsTelemetry.formatLine("theme.change", fields.toString());
        assertFalse(line.contains("\n"));
        assertFalse(line.contains("\r"));
        assertTrue("line fields are truncated", line.length() < 320);
        assertTrue(line, line.contains("a=1 b=2 c="));
        assertTrue(line, line.endsWith("..."));
    }

    @Test
    public void disabledSinkEmitsNothingAndReleaseStyleGateStaysSilent() {
        RecordingSink sink = new RecordingSink();
        sink.enabled = false;
        SettingsTelemetry telemetry = new SettingsTelemetry(sink);
        assertFalse(telemetry.isEnabled());
        telemetry.event("theme.change", "stored=system");
        telemetry.timed("render", "screen=HOME", System.nanoTime());
        telemetry.count("palette.cache.hit");
        telemetry.observe("palette.cache.miss", 4L);
        assertTrue(sink.lines.isEmpty());
        assertTrue(sink.counts.isEmpty());
        assertTrue(sink.lastObserved.isEmpty());
    }

    @Test
    public void counterAndObserverHelpersUseVariantPrefix() {
        RecordingSink sink = new RecordingSink();
        SettingsTelemetry telemetry = new SettingsTelemetry(sink);
        telemetry.count("palette.ui.reuse");
        telemetry.observe("dictionary.filter.ms", 7L);
        assertEquals(Long.valueOf(1), sink.counts.get("variant.final.palette.ui.reuse"));
        assertEquals(Long.valueOf(7L), sink.lastObserved.get("variant.final.dictionary.filter.ms"));
        telemetry.event(null, "ignored=1");
        telemetry.event("", "ignored=1");
        assertTrue(sink.lines.isEmpty());
    }
}
