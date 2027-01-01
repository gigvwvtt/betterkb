package ru.betterkb.mobile.assets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ru.betterkb.mobile.settings.LicenseCatalog;

public class StagedAssetsTest {
    private static File repoRoot() {
        File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "data/public/manifest.json").isFile()) return dir;
            dir = dir.getParentFile();
        }
        throw new AssertionError("repository root not found from " + System.getProperty("user.dir"));
    }

    private static Set<String> relativeFiles(File root) throws IOException {
        Path base = root.toPath();
        if (!Files.isDirectory(base)) return new HashSet<>();
        try (Stream<Path> walk = Files.walk(base)) {
            return walk.filter(Files::isRegularFile)
                    .map(p -> base.relativize(p).toString().replace(File.separatorChar, '/'))
                    .collect(Collectors.toSet());
        }
    }

    @Test
    public void stagedEngineAssetsContainPublicPackOnly() throws IOException {
        File staged = new File(repoRoot(), "mobile/android/app/src/main/assets/data");
        Set<String> files = relativeFiles(staged);
        for (String required : new String[]{
                "ru_frequency.txt", "en_frequency.txt",
                "ru_frequency.bkdict", "en_frequency.bkdict", "emojis.json",
                "emoji_keywords.tsv", "emoji_rules.tsv", "accents.tsv",
                "extensions.tsv", "languages.tsv", "lang_packs.txt",
                "ru_engine_junk.txt", "themes.tsv", "chameleon.tsv",
                "q6_ru.bin", "q6_en.bin",
                "open_morphology/ru_rules.tsv", "open_morphology/ru_lexicon.bin",
                "open_morphology/en_rules.tsv", "open_morphology/en_lexicon.bin",
                "open_morphology/en_irregular.tsv", "open_morphology/en_contractions.tsv",
                "fonts/Manrope-Medium.ttf"}) {
            assertTrue("missing staged public asset " + required, files.contains(required));
        }
        for (String file : files) {
            for (String forbidden : new String[]{
                    "ru_swipe_frequency", "en_50k", "ru_next_words", "en_nwpv3",
                    "fleksy-emojis", "jet/", "ml/", "extensions.json", "chameleon.json"}) {
                assertFalse("non-public asset staged: " + file, file.contains(forbidden));
            }
        }
        String q6Ru = new String(Files.readAllBytes(
                new File(staged, "q6_ru.bin").toPath()), StandardCharsets.ISO_8859_1);
        assertTrue("q6_ru.bin must be a BKLM model", q6Ru.startsWith("BKLM"));
    }

    @Test
    public void generatedEngineManifestCoversStagedEngineAssets() throws IOException {
        File manifest = new File(repoRoot(),
                "mobile/android/app/build/generated/engineManifest/data/engine_manifest.tsv");
        assertTrue("missing generated engine data manifest", manifest.isFile());
        String text = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.startsWith("betterkb-engine-manifest\t1\n"));
        for (String required : new String[]{
                "ru_frequency.txt", "en_frequency.txt",
                "ru_frequency.bkdict", "en_frequency.bkdict", "emoji_keywords.tsv",
                "emoji_rules.tsv", "themes.tsv", "chameleon.tsv", "extensions.tsv",
                "languages.tsv", "lang_packs.txt", "ru_engine_junk.txt",
                "q6_ru.bin", "q6_en.bin",
                "open_morphology/ru_rules.tsv", "open_morphology/ru_lexicon.bin",
                "open_morphology/en_rules.tsv", "open_morphology/en_lexicon.bin",
                "open_morphology/en_irregular.tsv", "open_morphology/en_contractions.tsv"}) {
            assertTrue("manifest missing " + required, text.contains("\t" + required + "\t"));
        }
        assertFalse("manifest must not list Java-only assets",
                text.contains("\temojis.json\t") || text.contains("\taccents.tsv\t")
                        || text.contains("\tfonts/"));
    }

    @Test
    public void licenseCatalogCoversEveryBundledSourceAndAsset() throws IOException {
        File repo = repoRoot();
        File staged = new File(repo, "mobile/android/app/src/main/assets");
        List<LicenseCatalog.Document> docs = LicenseCatalog.allDocuments();
        Set<String> paths = new HashSet<>();
        for (LicenseCatalog.Document doc : docs) {
            assertTrue("duplicate catalog path " + doc.assetPath, paths.add(doc.assetPath));
            File asset = new File(staged, doc.assetPath);
            assertTrue("missing staged license asset " + doc.assetPath, asset.isFile());
            assertTrue("empty staged license asset " + doc.assetPath, asset.length() > 0);
        }

        Set<String> expected = new HashSet<>();
        for (String rel : relativeFiles(new File(repo, "data/licenses"))) {
            expected.add(LicenseCatalog.ASSET_ROOT + "/" + rel);
        }
        expected.add(LicenseCatalog.ASSET_ROOT + "/public-pack/manifest.json");
        expected.add(LicenseCatalog.ASSET_ROOT + "/public-pack/NOTICE.txt");
        expected.add(LicenseCatalog.ASSET_ROOT + "/q6/manifest.json");
        expected.add(LicenseCatalog.ASSET_ROOT + "/q6/attribution-ru.txt");
        expected.add(LicenseCatalog.ASSET_ROOT + "/q6/attribution-en.txt");
        expected.add(LicenseCatalog.ASSET_ROOT + "/open_morphology/manifest.json");
        expected.add(LicenseCatalog.ASSET_ROOT + "/open_morphology/README.md");
        for (String rel : relativeFiles(new File(repo, "data/open_morphology/licenses"))) {
            expected.add(LicenseCatalog.ASSET_ROOT + "/open_morphology/licenses/" + rel);
        }
        for (String path : expected) {
            assertTrue("catalog does not list " + path, paths.contains(path));
        }
    }
}
