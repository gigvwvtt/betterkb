package ru.betterkb.mobile.settings.info

/** Static catalog of bundled data and license texts shown in the Licenses screen. */
object LicenseCatalog {
    const val ASSET_ROOT = "licenses"

    data class Document(
        @JvmField val title: String,
        @JvmField val assetPath: String,
        @JvmField val detail: String
    )

    data class Section(
        @JvmField val id: String,
        @JvmField val documents: List<Document>
    )

    private fun doc(title: String, path: String, detail: String): Document =
        Document(title, "$ASSET_ROOT/$path", detail)

    @JvmStatic
    fun sections(): List<Section> = listOf(
        Section("public", listOf(
            doc("Public data pack notice", "public-pack/NOTICE.txt",
                "Attribution summary for the bundled public data pack"),
            doc("Public data pack manifest", "public-pack/manifest.json",
                "Sources, hashes, licenses and generation commands"),
            doc("Apache License 2.0", "public/Apache-2.0.txt",
                "AOSP LatinIME wordlists, icons and Roboto"),
            doc("AOSP LatinIME NOTICE", "public/AOSP-LatinIME-NOTICE.txt",
                "AOSP LatinIME attribution notice"),
            doc("Unicode License 3.0", "public/Unicode-3.0.txt",
                "Unicode character database and emoji data"),
            doc("emojilib MIT License", "public/MIT-emojilib.txt",
                "Emoji keyword data"),
            doc("betterkb MIT License", "public/MIT-betterkb.txt",
                "betterkb engine and authored tables")
        )),
        Section("q6", listOf(
            doc("Tatoeba CC BY 2.0 FR", "Tatoeba-CC-BY-2.0-FR.txt",
                "Q6 context model source text license"),
            doc("Q6 model manifest", "q6/manifest.json",
                "Pinned Tatoeba snapshot, model hashes and configuration"),
            doc("Tatoeba attribution (RU)", "q6/attribution-ru.txt",
                "Russian sentence authors credited for the Q6 model"),
            doc("Tatoeba attribution (EN)", "q6/attribution-en.txt",
                "English sentence authors credited for the Q6 model")
        )),
        Section("morphology", listOf(
            doc("Open morphology manifest", "open_morphology/manifest.json",
                "AOSP LatinIME, Hunspell ru_RU and SCOWL provenance"),
            doc("Open morphology readme", "open_morphology/README.md",
                "Morphology pack overview"),
            doc("Apache License 2.0 (morphology)",
                "open_morphology/licenses/Apache-2.0.txt",
                "AOSP LatinIME wordlist source"),
            doc("AOSP LatinIME NOTICE (morphology)",
                "open_morphology/licenses/AOSP-NOTICE.txt",
                "AOSP LatinIME attribution notice"),
            doc("Hunspell ru_RU README",
                "open_morphology/licenses/Hunspell-ru_RU-README.txt",
                "LibreOffice ru_RU dictionary license"),
            doc("SCOWL Copyright", "open_morphology/licenses/SCOWL-Copyright.txt",
                "SCOWL word list license")
        )),
        Section("themes", listOf(
            doc("Catppuccin MIT License", "themes/MIT-Catppuccin.txt", "Theme palette"),
            doc("Dracula MIT License", "themes/MIT-Dracula.txt", "Theme palette"),
            doc("Gruvbox MIT License", "themes/MIT-Gruvbox.txt", "Theme palette"),
            doc("Nord MIT License", "themes/MIT-Nord.txt", "Theme palette"),
            doc("Rose Pine MIT License", "themes/MIT-RosePine.txt", "Theme palette"),
            doc("Solarized MIT License", "themes/MIT-Solarized.txt", "Theme palette")
        )),
        Section("fonts", listOf(
            doc("Roboto Apache License 2.0", "fonts/Apache-2.0-Roboto.txt", "Font"),
            doc("Fira Sans OFL", "fonts/OFL-FiraSans.txt", "Font"),
            doc("Manrope OFL", "fonts/OFL-Manrope.txt", "Default keyboard font"),
            doc("Montserrat OFL", "fonts/OFL-Montserrat.txt", "Font"),
            doc("Oswald OFL", "fonts/OFL-Oswald.txt", "Font"),
            doc("Titillium Web OFL", "fonts/OFL-TitilliumWeb.txt", "Font"),
            doc("Zilla Slab OFL", "fonts/OFL-ZillaSlab.txt", "Font")
        )),
        Section("icons", listOf(
            doc("Material Icons Apache License 2.0",
                "icons/Apache-2.0-MaterialIcons.txt", "Keyboard vector icons")
        ))
    )

    @JvmStatic
    fun allDocuments(): List<Document> = sections().flatMap { it.documents }
}
