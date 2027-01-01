package ru.betterkb.mobile.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Static catalog of bundled data and license texts shown in the Licenses screen. */
public final class LicenseCatalog {
    public static final String ASSET_ROOT = "licenses";

    public static final class Document {
        public final String title;
        public final String assetPath;
        public final String detail;

        public Document(String title, String assetPath, String detail) {
            this.title = title;
            this.assetPath = assetPath;
            this.detail = detail;
        }
    }

    public static final class Section {
        public final String id;
        public final List<Document> documents;

        Section(String id, List<Document> documents) {
            this.id = id;
            this.documents = Collections.unmodifiableList(documents);
        }
    }

    private LicenseCatalog() {
    }

    private static Document doc(String title, String path, String detail) {
        return new Document(title, ASSET_ROOT + "/" + path, detail);
    }

    public static List<Section> sections() {
        List<Section> sections = new ArrayList<>();

        List<Document> pack = new ArrayList<>();
        pack.add(doc("Public data pack notice", "public-pack/NOTICE.txt",
                "Attribution summary for the bundled public data pack"));
        pack.add(doc("Public data pack manifest", "public-pack/manifest.json",
                "Sources, hashes, licenses and generation commands"));
        pack.add(doc("Apache License 2.0", "public/Apache-2.0.txt",
                "AOSP LatinIME wordlists, icons and Roboto"));
        pack.add(doc("AOSP LatinIME NOTICE", "public/AOSP-LatinIME-NOTICE.txt",
                "AOSP LatinIME attribution notice"));
        pack.add(doc("Unicode License 3.0", "public/Unicode-3.0.txt",
                "Unicode character database and emoji data"));
        pack.add(doc("emojilib MIT License", "public/MIT-emojilib.txt",
                "Emoji keyword data"));
        pack.add(doc("betterkb MIT License", "public/MIT-betterkb.txt",
                "betterkb engine and authored tables"));
        sections.add(new Section("public", pack));

        List<Document> q6 = new ArrayList<>();
        q6.add(doc("Tatoeba CC BY 2.0 FR", "Tatoeba-CC-BY-2.0-FR.txt",
                "Q6 context model source text license"));
        q6.add(doc("Q6 model manifest", "q6/manifest.json",
                "Pinned Tatoeba snapshot, model hashes and configuration"));
        q6.add(doc("Tatoeba attribution (RU)", "q6/attribution-ru.txt",
                "Russian sentence authors credited for the Q6 model"));
        q6.add(doc("Tatoeba attribution (EN)", "q6/attribution-en.txt",
                "English sentence authors credited for the Q6 model"));
        sections.add(new Section("q6", q6));

        List<Document> morphology = new ArrayList<>();
        morphology.add(doc("Open morphology manifest", "open_morphology/manifest.json",
                "AOSP LatinIME, Hunspell ru_RU and SCOWL provenance"));
        morphology.add(doc("Open morphology readme", "open_morphology/README.md",
                "Morphology pack overview"));
        morphology.add(doc("Apache License 2.0 (morphology)", "open_morphology/licenses/Apache-2.0.txt",
                "AOSP LatinIME wordlist source"));
        morphology.add(doc("AOSP LatinIME NOTICE (morphology)", "open_morphology/licenses/AOSP-NOTICE.txt",
                "AOSP LatinIME attribution notice"));
        morphology.add(doc("Hunspell ru_RU README", "open_morphology/licenses/Hunspell-ru_RU-README.txt",
                "LibreOffice ru_RU dictionary license"));
        morphology.add(doc("SCOWL Copyright", "open_morphology/licenses/SCOWL-Copyright.txt",
                "SCOWL word list license"));
        sections.add(new Section("morphology", morphology));

        List<Document> themes = new ArrayList<>();
        themes.add(doc("Catppuccin MIT License", "themes/MIT-Catppuccin.txt", "Theme palette"));
        themes.add(doc("Dracula MIT License", "themes/MIT-Dracula.txt", "Theme palette"));
        themes.add(doc("Gruvbox MIT License", "themes/MIT-Gruvbox.txt", "Theme palette"));
        themes.add(doc("Nord MIT License", "themes/MIT-Nord.txt", "Theme palette"));
        themes.add(doc("Rose Pine MIT License", "themes/MIT-RosePine.txt", "Theme palette"));
        themes.add(doc("Solarized MIT License", "themes/MIT-Solarized.txt", "Theme palette"));
        sections.add(new Section("themes", themes));

        List<Document> fonts = new ArrayList<>();
        fonts.add(doc("Roboto Apache License 2.0", "fonts/Apache-2.0-Roboto.txt", "Font"));
        fonts.add(doc("Fira Sans OFL", "fonts/OFL-FiraSans.txt", "Font"));
        fonts.add(doc("Manrope OFL", "fonts/OFL-Manrope.txt", "Default keyboard font"));
        fonts.add(doc("Montserrat OFL", "fonts/OFL-Montserrat.txt", "Font"));
        fonts.add(doc("Oswald OFL", "fonts/OFL-Oswald.txt", "Font"));
        fonts.add(doc("Titillium Web OFL", "fonts/OFL-TitilliumWeb.txt", "Font"));
        fonts.add(doc("Zilla Slab OFL", "fonts/OFL-ZillaSlab.txt", "Font"));
        sections.add(new Section("fonts", fonts));

        List<Document> icons = new ArrayList<>();
        icons.add(doc("Material Icons Apache License 2.0", "icons/Apache-2.0-MaterialIcons.txt",
                "Keyboard vector icons"));
        sections.add(new Section("icons", icons));

        return sections;
    }

    public static List<Document> allDocuments() {
        List<Document> out = new ArrayList<>();
        for (Section section : sections()) out.addAll(section.documents);
        return out;
    }
}
