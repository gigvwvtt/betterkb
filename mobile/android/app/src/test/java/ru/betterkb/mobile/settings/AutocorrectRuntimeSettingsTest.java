package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class AutocorrectRuntimeSettingsTest {
    private static File repoRoot() {
        File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "pkg/kb/keyboard/autocorrect_runtime.blood").isFile()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("repository root not found from "
                + System.getProperty("user.dir"));
    }

    private static String read(String relative) throws IOException {
        return new String(Files.readAllBytes(
                new File(repoRoot(), relative).toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void idsMatchEngineSourcesAndDefaultsStayLegacy() throws IOException {
        String scoring = read("pkg/kb/keyboard/autocorrect_scoring.blood");
        for (String mode : AutocorrectRuntimeSettings.MODES) {
            assertTrue("mode missing from Blood: " + mode,
                    scoring.contains("\"" + mode + "\""));
            assertTrue(AutocorrectRuntimeSettings.isMode(mode));
        }
        String guard = read("pkg/kb/keyboard/autocorrect_safety_guard.blood");
        assertEquals(5, AutocorrectRuntimeSettings.GUARDS.size());
        for (String id : AutocorrectRuntimeSettings.GUARDS) {
            assertTrue("guard missing from Blood: " + id,
                    guard.contains("\"" + id + "\""));
            assertTrue(AutocorrectRuntimeSettings.isGuard(id));
        }
        assertEquals(26, AutocorrectRuntimeSettings.VALID_VARIANTS.size());
        for (String id : AutocorrectRuntimeSettings.VALID_VARIANTS) {
            assertTrue("variant missing from Blood: " + id,
                    scoring.contains("\"" + id + "\""));
            assertTrue(AutocorrectRuntimeSettings.isVariant(id));
        }
        assertTrue(AutocorrectRuntimeSettings.RUNTIME_VARIANTS
                .contains(AutocorrectRuntimeSettings.VARIANT_EVSHORT2));
        assertTrue(AutocorrectRuntimeSettings.isMode(
                AutocorrectRuntimeSettings.MODE_LEGACY));
        assertTrue(AutocorrectRuntimeSettings.isMode(
                AutocorrectRuntimeSettings.MODE_UNIFIED));
        assertFalse(AutocorrectRuntimeSettings.isMode("nope"));
        assertFalse(AutocorrectRuntimeSettings.isVariant("nope"));
        assertFalse(AutocorrectRuntimeSettings.isGuard("nope"));
    }

    @Test
    public void unknownValuesFallBackToSafeDefaults() {
        assertEquals(AutocorrectRuntimeSettings.MODE_LEGACY,
                AutocorrectRuntimeSettings.normalizeMode(null));
        assertEquals(AutocorrectRuntimeSettings.MODE_LEGACY,
                AutocorrectRuntimeSettings.normalizeMode("nope"));
        assertEquals(AutocorrectRuntimeSettings.MODE_UNIFIED,
                AutocorrectRuntimeSettings.normalizeMode(" UNIFIED "));
        assertEquals(AutocorrectRuntimeSettings.VARIANT_DEFAULT,
                AutocorrectRuntimeSettings.normalizeVariant(null));
        assertEquals(AutocorrectRuntimeSettings.VARIANT_DEFAULT,
                AutocorrectRuntimeSettings.normalizeVariant("nope"));
        assertEquals(AutocorrectRuntimeSettings.VARIANT_EVSHORT2,
                AutocorrectRuntimeSettings.normalizeVariant(" EVSHORT2 "));
        assertEquals(AutocorrectRuntimeSettings.GUARD_OFF,
                AutocorrectRuntimeSettings.normalizeGuard(null));
        assertEquals(AutocorrectRuntimeSettings.GUARD_OFF,
                AutocorrectRuntimeSettings.normalizeGuard("nope"));
        assertEquals("oov_ratio_1_25",
                AutocorrectRuntimeSettings.normalizeGuard(" OOV_RATIO_1_25 "));
    }
}
