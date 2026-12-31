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
    public void lazyUserWordSurvivesTrimAndLanguageSwitch() {
        assertTrue(engine.setLanguage("en"));
        assertTrue(engine.addWord("zxqcustom"));
        engine.trimMemory();
        assertTrue(engine.setLanguage("ru"));
        assertTrue(engine.setLanguage("en"));
        assertTrue(engine.exportState().contains("zxqcustom"));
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
    public void missingInactiveModelFailsExplicitlyAndKeepsActiveLanguage() throws IOException {
        File dir = new File(context.getCacheDir(), "bkb-partial-" + System.nanoTime());
        assertTrue(dir.mkdirs());
        File source = new File(dataDir);
        for (String name : EngineData.FILES) {
            if (name.equals("en_nwpv3.idx")) continue;
            copyFile(new File(source, name), new File(dir, name));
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
