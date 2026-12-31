package ru.betterkb.mobile.input;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SwipeTraceTest {
    @Test
    public void exposesLayoutPointsAsParallelArrays() {
        SwipeTrace trace = new SwipeTrace();
        trace.add(10f, 20f);
        trace.add(30f, 40f);
        assertEquals(2, trace.size());
        assertArrayEquals(new double[]{10.0, 30.0}, trace.xs(), 0.0001);
        assertArrayEquals(new double[]{20.0, 40.0}, trace.ys(), 0.0001);
        assertEquals(10f, trace.x(0), 0.0001f);
        assertEquals(40f, trace.y(1), 0.0001f);
    }

    @Test
    public void thinsLongTraceByEverySecondPointThenAppends() {
        SwipeTrace trace = new SwipeTrace();
        for (int i = 0; i < 320; i++) trace.add(i, i * 2f);
        assertEquals(320, trace.size());
        trace.add(320f, 640f);
        assertEquals(161, trace.size());
        assertEquals(0f, trace.x(0), 0.0001f);
        assertEquals(2f, trace.x(1), 0.0001f);
        assertEquals(320f, trace.x(trace.size() - 1), 0.0001f);
        assertEquals(640f, trace.y(trace.size() - 1), 0.0001f);
    }

    @Test
    public void clearResetsPoints() {
        SwipeTrace trace = new SwipeTrace();
        trace.add(1f, 2f);
        trace.clear();
        assertEquals(0, trace.size());
        trace.add(3f, 4f);
        assertEquals(1, trace.size());
        assertEquals(3f, trace.x(0), 0.0001f);
        assertEquals(4f, trace.y(0), 0.0001f);
    }

    @Test
    public void growsStorageAndThinsAgainAfterSecondOverflow() {
        SwipeTrace trace = new SwipeTrace();
        for (int i = 0; i < 320; i++) trace.add(i, i);
        trace.add(320f, 320f);
        assertEquals(161, trace.size());
        for (int i = 161; i < 320; i++) trace.add(i, i);
        trace.add(320f, 320f);
        assertEquals(161, trace.size());
        assertEquals(0f, trace.x(0), 0.0001f);
        assertEquals(2f, trace.x(1), 0.0001f);
        assertEquals(320f, trace.x(trace.size() - 1), 0.0001f);
    }
}
