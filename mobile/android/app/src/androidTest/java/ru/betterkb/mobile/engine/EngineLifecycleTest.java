package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;

@RunWith(AndroidJUnit4.class)
public class EngineLifecycleTest {
    private Context context;
    private String dataDir;
    private NativeEngine engine;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dataDir = EngineData.ensure(context);
        engine = new NativeEngine(dataDir, "ru");
        assertTrue(engine.isOpen());
    }

    @After
    public void tearDown() {
        if (engine != null) engine.close();
    }

    @Test
    public void lazyLanguageSwitchAutocorrectAndEmojiReloadAfterTrim() {
        assertTrue(engine.setSetting("autoCapsBox", false));
        assertTrue(engine.setText("веером"));
        assertTrue(engine.tap("space"));
        assertTrue(engine.stateJson().contains("\"text\":\"вечером \""));
        assertTrue(engine.setLanguage("en"));
        assertTrue(engine.stateJson().contains("\"lang\":\"en\""));
        assertTrue(engine.setLanguage("ru"));
        engine.trimMemory();
        assertTrue(engine.setText("веером"));
        assertTrue(engine.tap("space"));
        assertTrue(engine.stateJson().contains("\"text\":\"вечером \""));

        String emoji = engine.emojiSearch("heart", 20);
        assertNotNull(emoji);
        assertTrue(emoji.startsWith("[") && emoji.length() > 4);
        engine.trimMemory();
        String emoji2 = engine.emojiSearch("heart", 20);
        assertNotNull(emoji2);
        assertTrue(emoji2.startsWith("[") && emoji2.length() > 4);
    }

    @Test
    public void lazyCandidatesCapFastRowAndExpandOnDemand() throws Exception {
        assertTrue(engine.setSetting("autoCapsBox", false));
        assertTrue(engine.setSetting("emoji_suggestions", false));
        assertTrue(engine.insertText("прив"));
        JSONObject fast = new JSONObject(engine.stateJson());
        assertFalse(fast.optBoolean("candidates_expanded", true));
        JSONArray fastCandidates = fast.optJSONArray("candidates");
        assertNotNull(fastCandidates);
        assertTrue(fastCandidates.length() >= 1 && fastCandidates.length() <= 6);

        assertTrue(engine.expandCandidates());
        JSONObject full = new JSONObject(engine.stateJson());
        assertTrue(full.optBoolean("candidates_expanded", false));
        JSONArray fullCandidates = full.optJSONArray("candidates");
        assertNotNull(fullCandidates);
        assertTrue(fullCandidates.length() > 6 && fullCandidates.length() <= 20);
        assertEquals(fastCandidates.optString(0), fullCandidates.optString(0));
        assertFalse(engine.expandCandidates());

        assertTrue(engine.tap("е"));
        JSONObject fresh = new JSONObject(engine.stateJson());
        assertTrue(fresh.optString("text").equals("приве"));
        assertFalse(fresh.optBoolean("candidates_expanded", true));
        assertTrue(fresh.optJSONArray("candidates").length() <= 6);
    }

    @Test
    public void newFieldResetsTransientLayoutMode() {
        assertTrue(engine.setMode("symbols"));
        assertEquals("symbols", mode());
        assertTrue(engine.setInputForField(1, 0, 0, 0));
        assertEquals("symbols", mode());
        assertTrue(engine.setInputForField(1, 0, 0, 1));
        assertEquals("letters", mode());
        assertTrue(engine.setMode("numbers"));
        assertTrue(engine.setInputForField(1, 0, 0, 0));
        assertEquals("numbers", mode());
        assertTrue(engine.setInputForField(1, 0, 0, 1));
        assertEquals("letters", mode());
        assertTrue(engine.setInputForField(2, 0, 0, 1));
        assertEquals("numberpad", mode());
    }

    @Test
    public void lazyUserWordSurvivesTrimAndLanguageSwitch() {
        assertTrue(engine.setLanguage("en"));
        assertTrue(engine.addWord("zxqcustom"));
        engine.trimMemory();
        assertTrue(engine.setLanguage("ru"));
        assertTrue(engine.setLanguage("en"));
        assertTrue(engine.exportState().contains("zxqcustom"));
    }

    private String mode() {
        try {
            return new JSONObject(engine.stateJson()).optString("mode");
        } catch (Exception ex) {
            throw new AssertionError("bad engine state JSON", ex);
        }
    }

    private static void copyFile(File src, File dst) throws IOException {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    @Test
    public void openDefersQ6UntilExplicitEnsure() {
        NativeEngine lazy = new NativeEngine(dataDir, "ru");
        try {
            assertTrue(lazy.isOpen());
            assertTrue(lazy.setLog("debug", 256));
            String before = lazy.drainLog();
            assertFalse("open must not load Q6", before.contains("ev=q6.load"));
            assertTrue(lazy.ensureQ6());
            String after = lazy.drainLog();
            assertTrue("explicit ensure loads Q6", after.contains("ev=q6.load"));
            assertTrue("Q6 load is cached", lazy.ensureQ6());
        } finally {
            lazy.close();
        }
    }

    @Test
    public void publicDataDirContainsStagedPublicPackOnly() {
        File source = new File(dataDir);
        for (String name : new String[]{
                "ru_frequency.txt", "en_frequency.txt", "q6_ru.bin", "q6_en.bin",
                "open_morphology/ru_rules.tsv", "open_morphology/en_lexicon.bin",
                "languages.tsv", "lang_packs.txt"}) {
            File f = new File(source, name);
            assertTrue("missing staged public file " + name, f.isFile() && f.length() > 0);
        }
        for (String forbidden : new String[]{
                "ru_swipe_frequency.txt", "en_50k.txt", "ru_next_words.bin",
                "en_nwpv3.idx", "fleksy-emojis.json", "extensions.json", "chameleon.json",
                "jet", "ml"}) {
            assertFalse("non-public file must not be staged: " + forbidden,
                    new File(source, forbidden).exists());
        }
    }

    @Test
    public void missingInactiveDictionaryFailsExplicitlyAndKeepsActiveLanguage() throws IOException {
        File dir = new File(context.getCacheDir(), "bkb-partial-" + System.nanoTime());
        assertTrue(dir.mkdirs());
        File source = new File(dataDir);
        for (String name : EngineData.FILES) {
            if (name.equals("en_frequency.txt")) continue;
            File dst = new File(dir, name);
            File parent = dst.getParentFile();
            if (parent != null) parent.mkdirs();
            copyFile(new File(source, name), dst);
        }
        NativeEngine partial = new NativeEngine(dir.getAbsolutePath(), "ru");
        try {
            assertTrue(partial.isOpen());
            assertFalse(partial.setLanguage("en"));
            assertTrue(partial.stateJson().contains("\"lang\":\"ru\""));
            assertTrue(partial.setSetting("autoCapsBox", false));
            assertTrue(partial.setText("веером"));
            assertTrue(partial.tap("space"));
            assertTrue(partial.stateJson().contains("\"text\":\"вечером \""));
        } finally {
            partial.close();
            try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(dir.toPath())) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                    }
                });
            }
        }
    }
}
