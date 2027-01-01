package ru.betterkb.mobile.settings.compose;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

public class SettingsStringsParityTest {
    private static final Pattern FORMAT = Pattern.compile("%(\\d+)\\$[sdfl]");

    @Test
    public void englishAndRussianResourcesShareEveryKey() throws Exception {
        Map<String, String> english = load("values/strings_variant_final.xml");
        Map<String, String> russian = load("values-ru/strings_variant_final.xml");
        assertFalse(english.isEmpty());
        assertFalse(russian.isEmpty());
        assertEquals(english.keySet(), russian.keySet());
        for (Map.Entry<String, String> entry : english.entrySet()) {
            String key = entry.getKey();
            assertFalse("empty English value: " + key, entry.getValue().trim().isEmpty());
            assertFalse("empty Russian value: " + key,
                    russian.get(key).trim().isEmpty());
            assertEquals("format arguments differ for " + key,
                    formatArgs(entry.getValue()), formatArgs(russian.get(key)));
            String value = (entry.getValue() + " " + russian.get(key)).toLowerCase(
                    java.util.Locale.ROOT);
            assertFalse("Telegram mention remains in " + key, value.contains("telegram"));
            assertFalse("betterkb Final launcher wording remains in " + key,
                    value.contains("betterkb final"));
        }
        assertTrue(english.containsKey("variant_final_home_tile_look_title"));
        assertTrue(english.containsKey("variant_final_licenses_title"));
        assertTrue(english.containsKey("variant_final_quick_drop_hide"));
        assertTrue(english.containsKey("variant_final_quick_placement_title"));
        assertTrue(english.containsKey("variant_final_quick_active_empty"));
        assertTrue(english.size() >= 622);
        assertEquals("Theme", english.get("variant_final_home_tile_look_title"));
        assertEquals("Как выглядит", russian.get("variant_final_home_tile_look_title"));
        assertEquals("Typing", english.get("variant_final_home_tile_typing_title"));
        assertEquals("Как печатает", russian.get("variant_final_home_tile_typing_title"));
        assertEquals("Sound", english.get("variant_final_home_tile_sound_title"));
        assertEquals("Звук и вибрация", russian.get("variant_final_home_tile_sound_title"));
    }

    @Test
    public void licenseMappingsResolveToExistingResources() throws Exception {
        Map<String, String> english = load("values/strings_variant_final.xml");
        for (String key : LicenseContent.INSTANCE.getTitleKeys().values()) {
            assertTrue("missing license title resource " + key, english.containsKey(key));
        }
        for (String key : LicenseContent.INSTANCE.getDetailKeys().values()) {
            assertTrue("missing license detail resource " + key, english.containsKey(key));
        }
        for (String id : new String[]{"public", "q6", "morphology", "themes", "fonts", "icons"}) {
            assertTrue(english.containsKey(LicenseContent.INSTANCE.sectionKey(id)));
        }
    }

    @Test
    public void mainResourcesHaveNoTelegramMentions() throws Exception {
        for (String relative : new String[]{"values/strings.xml", "values-ru/strings.xml"}) {
            Map<String, String> values = load(relative);
            assertFalse(relative + " is empty", values.isEmpty());
            for (Map.Entry<String, String> entry : values.entrySet()) {
                String lower = entry.getValue().toLowerCase(java.util.Locale.ROOT);
                assertFalse("Telegram mention remains in " + relative + ":" + entry.getKey(),
                        lower.contains("telegram") || lower.contains("телеграм"));
            }
        }
    }

    private static Map<String, String> load(String relative) throws Exception {
        File file = find(relative);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        Document doc = factory.newDocumentBuilder().parse(file);
        NodeList nodes = doc.getElementsByTagName("string");
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            String key = element.getAttribute("name");
            assertFalse("duplicate key " + key + " in " + relative, out.containsKey(key));
            out.put(key, element.getTextContent());
        }
        return out;
    }

    private static File find(String relative) {
        File dir = new File(System.getProperty("user.dir", ".")).getAbsoluteFile();
        for (int i = 0; i < 8 && dir != null; i++, dir = dir.getParentFile()) {
            File module = new File(dir, "src/main/res/" + relative);
            if (module.isFile()) return module;
            File direct = new File(dir, "mobile/android/app/src/main/res/" + relative);
            if (direct.isFile()) return direct;
            File app = new File(dir, "app/src/main/res/" + relative);
            if (app.isFile()) return app;
        }
        throw new AssertionError("string resource not found: " + relative);
    }

    private static List<String> formatArgs(String value) {
        List<String> args = new ArrayList<>();
        Matcher matcher = FORMAT.matcher(value);
        while (matcher.find()) {
            String token = matcher.group(1);
            if (!args.contains(token)) args.add(token);
        }
        java.util.Collections.sort(args);
        return args;
    }
}
