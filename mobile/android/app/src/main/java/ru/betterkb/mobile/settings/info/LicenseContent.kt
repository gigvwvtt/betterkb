package ru.betterkb.mobile.settings.info

/** Pure license asset mapping kept free of Android resources for parity tests. */
object LicenseContent {
    fun sectionKey(id: String): String = when (id) {
        "public" -> "variant_final_licenses_section_public"
        "q6" -> "variant_final_licenses_section_q6"
        "morphology" -> "variant_final_licenses_section_morphology"
        "themes" -> "variant_final_licenses_section_themes"
        "fonts" -> "variant_final_licenses_section_fonts"
        "icons" -> "variant_final_licenses_section_icons"
        else -> ""
    }

    val titleKeys: Map<String, String> = mapOf(
        "licenses/public-pack/NOTICE.txt" to "variant_final_license_public_pack_notice_title",
        "licenses/public-pack/manifest.json" to "variant_final_license_public_pack_manifest_title",
        "licenses/public/Apache-2.0.txt" to "variant_final_license_apache_2_title",
        "licenses/public/AOSP-LatinIME-NOTICE.txt" to "variant_final_license_aosp_latinime_notice_title",
        "licenses/public/Unicode-3.0.txt" to "variant_final_license_unicode_3_title",
        "licenses/public/MIT-emojilib.txt" to "variant_final_license_emojilib_mit_title",
        "licenses/public/MIT-betterkb.txt" to "variant_final_license_betterkb_mit_title",
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" to "variant_final_license_tatoeba_cc_by_title",
        "licenses/q6/manifest.json" to "variant_final_license_q6_manifest_title",
        "licenses/q6/attribution-ru.txt" to "variant_final_license_q6_attribution_ru_title",
        "licenses/q6/attribution-en.txt" to "variant_final_license_q6_attribution_en_title",
        "licenses/open_morphology/manifest.json" to "variant_final_license_morph_manifest_title",
        "licenses/open_morphology/README.md" to "variant_final_license_morph_readme_title",
        "licenses/open_morphology/licenses/Apache-2.0.txt" to "variant_final_license_morph_apache_title",
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" to "variant_final_license_morph_aosp_notice_title",
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" to "variant_final_license_hunspell_readme_title",
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" to "variant_final_license_scowl_copyright_title",
        "licenses/themes/MIT-Catppuccin.txt" to "variant_final_license_theme_catppuccin_title",
        "licenses/themes/MIT-Dracula.txt" to "variant_final_license_theme_dracula_title",
        "licenses/themes/MIT-Gruvbox.txt" to "variant_final_license_theme_gruvbox_title",
        "licenses/themes/MIT-Nord.txt" to "variant_final_license_theme_nord_title",
        "licenses/themes/MIT-RosePine.txt" to "variant_final_license_theme_rose_pine_title",
        "licenses/themes/MIT-Solarized.txt" to "variant_final_license_theme_solarized_title",
        "licenses/fonts/Apache-2.0-Roboto.txt" to "variant_final_license_font_roboto_title",
        "licenses/fonts/OFL-FiraSans.txt" to "variant_final_license_font_fira_sans_title",
        "licenses/fonts/OFL-Manrope.txt" to "variant_final_license_font_manrope_title",
        "licenses/fonts/OFL-Montserrat.txt" to "variant_final_license_font_montserrat_title",
        "licenses/fonts/OFL-Oswald.txt" to "variant_final_license_font_oswald_title",
        "licenses/fonts/OFL-TitilliumWeb.txt" to "variant_final_license_font_titillium_web_title",
        "licenses/fonts/OFL-ZillaSlab.txt" to "variant_final_license_font_zilla_slab_title",
        "licenses/icons/Apache-2.0-MaterialIcons.txt" to "variant_final_license_icons_material_title"
    )

    val detailKeys: Map<String, String> = mapOf(
        "licenses/public-pack/NOTICE.txt" to "variant_final_license_public_pack_notice_detail",
        "licenses/public-pack/manifest.json" to "variant_final_license_public_pack_manifest_detail",
        "licenses/public/Apache-2.0.txt" to "variant_final_license_apache_2_detail",
        "licenses/public/AOSP-LatinIME-NOTICE.txt" to "variant_final_license_aosp_latinime_notice_detail",
        "licenses/public/Unicode-3.0.txt" to "variant_final_license_unicode_3_detail",
        "licenses/public/MIT-emojilib.txt" to "variant_final_license_emojilib_mit_detail",
        "licenses/public/MIT-betterkb.txt" to "variant_final_license_betterkb_mit_detail",
        "licenses/Tatoeba-CC-BY-2.0-FR.txt" to "variant_final_license_tatoeba_cc_by_detail",
        "licenses/q6/manifest.json" to "variant_final_license_q6_manifest_detail",
        "licenses/q6/attribution-ru.txt" to "variant_final_license_q6_attribution_ru_detail",
        "licenses/q6/attribution-en.txt" to "variant_final_license_q6_attribution_en_detail",
        "licenses/open_morphology/manifest.json" to "variant_final_license_morph_manifest_detail",
        "licenses/open_morphology/README.md" to "variant_final_license_morph_readme_detail",
        "licenses/open_morphology/licenses/Apache-2.0.txt" to "variant_final_license_morph_apache_detail",
        "licenses/open_morphology/licenses/AOSP-NOTICE.txt" to "variant_final_license_morph_aosp_notice_detail",
        "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt" to "variant_final_license_hunspell_readme_detail",
        "licenses/open_morphology/licenses/SCOWL-Copyright.txt" to "variant_final_license_scowl_copyright_detail",
        "licenses/themes/MIT-Catppuccin.txt" to "variant_final_license_theme_catppuccin_detail",
        "licenses/themes/MIT-Dracula.txt" to "variant_final_license_theme_dracula_detail",
        "licenses/themes/MIT-Gruvbox.txt" to "variant_final_license_theme_gruvbox_detail",
        "licenses/themes/MIT-Nord.txt" to "variant_final_license_theme_nord_detail",
        "licenses/themes/MIT-RosePine.txt" to "variant_final_license_theme_rose_pine_detail",
        "licenses/themes/MIT-Solarized.txt" to "variant_final_license_theme_solarized_detail",
        "licenses/fonts/Apache-2.0-Roboto.txt" to "variant_final_license_font_roboto_detail",
        "licenses/fonts/OFL-FiraSans.txt" to "variant_final_license_font_fira_sans_detail",
        "licenses/fonts/OFL-Manrope.txt" to "variant_final_license_font_manrope_detail",
        "licenses/fonts/OFL-Montserrat.txt" to "variant_final_license_font_montserrat_detail",
        "licenses/fonts/OFL-Oswald.txt" to "variant_final_license_font_oswald_detail",
        "licenses/fonts/OFL-TitilliumWeb.txt" to "variant_final_license_font_titillium_web_detail",
        "licenses/fonts/OFL-ZillaSlab.txt" to "variant_final_license_font_zilla_slab_detail",
        "licenses/icons/Apache-2.0-MaterialIcons.txt" to "variant_final_license_icons_material_detail"
    )
}
