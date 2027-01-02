package ru.betterkb.mobile.theme;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ru.betterkb.mobile.engine.Engine;

public class ThemeCycleTest {
    private static Engine.Theme theme(String key) {
        Engine.Theme theme = new Engine.Theme();
        theme.key = key;
        return theme;
    }

    @Test
    public void nextAdvancesWrapsAndFallsBackToFirst() {
        Engine.Theme fresh = theme("fresh");
        Engine.Theme system = theme("system");
        Engine.Theme graphite = theme("graphite");
        List<Engine.Theme> themes = Arrays.asList(fresh, system, graphite);

        assertSame(system, ThemeCycle.next(themes, "fresh"));
        assertSame(graphite, ThemeCycle.next(themes, "system"));
        assertSame(fresh, ThemeCycle.next(themes, "graphite"));
        assertSame(fresh, ThemeCycle.next(themes, "missing"));
        assertSame(fresh, ThemeCycle.next(themes, null));
        assertSame(system, ThemeCycle.next(themes, "FRESH"));
    }

    @Test
    public void nextSkipsInvalidEntriesAndHandlesEmptyLists() {
        Engine.Theme fresh = theme("fresh");
        Engine.Theme blank = theme("");
        List<Engine.Theme> themes = Arrays.asList(null, blank, fresh);

        assertSame(fresh, ThemeCycle.next(themes, null));
        assertSame(fresh, ThemeCycle.next(themes, "fresh"));
        assertNull(ThemeCycle.next(Collections.emptyList(), "fresh"));
        assertNull(ThemeCycle.next(null, "fresh"));
        assertNull(ThemeCycle.next(Collections.singletonList(blank), "fresh"));
    }
}
