package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class AutocorrectFeatureSettingsTest {
    private static File repoRoot() {
        File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "pkg/kb/keyboard/autocorrect_features.blood").isFile()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("repository root not found from "
                + System.getProperty("user.dir"));
    }

    @Test
    public void featureAndProfileIdsMatchEngineSource() throws IOException {
        String blood = new String(Files.readAllBytes(
                new File(repoRoot(), "pkg/kb/keyboard/autocorrect_features.blood").toPath()),
                StandardCharsets.UTF_8);
        assertEquals(4, AutocorrectFeatureSettings.FEATURES.size());
        for (String feature : AutocorrectFeatureSettings.FEATURES) {
            assertTrue("feature missing from Blood: " + feature,
                    blood.contains("\"" + feature + "\""));
            assertTrue(AutocorrectFeatureSettings.isFeature(feature));
            assertTrue(AutocorrectFeatureSettings.defaultEnabled(feature));
        }
        assertEquals(3, AutocorrectFeatureSettings.PROFILES.size());
        for (String profile : AutocorrectFeatureSettings.PROFILES) {
            assertTrue("profile missing from Blood: " + profile,
                    blood.contains("\"" + profile + "\""));
            assertTrue(AutocorrectFeatureSettings.isProfile(profile));
        }
        assertFalse(AutocorrectFeatureSettings.isFeature("nope"));
        assertFalse(AutocorrectFeatureSettings.isProfile("nope"));
        assertFalse(AutocorrectFeatureSettings.defaultEnabled("nope"));
        assertFalse(AutocorrectFeatureSettings.isProfile(
                AutocorrectFeatureSettings.PROFILE_CUSTOM));
    }

    @Test
    public void releaseBuildDisablesAutocorrectExperimentOverrides() {
        assertFalse(FeaturePolicy.allowAutocorrectExperiments(false));
        assertTrue(FeaturePolicy.allowAutocorrectExperiments(true));
    }
}
