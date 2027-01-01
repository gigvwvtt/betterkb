package ru.betterkb.mobile.settings.info;

import android.content.Context;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.LicenseCatalog;

/** Localized presentation labels for bundled license documents. */
final class LicensePresentation {
    private LicensePresentation() {
    }

    static String title(Context ctx, LicenseCatalog.Document doc) {
        if (doc == null) return "";
        int res = titleRes(doc.assetPath);
        return res == 0 ? doc.title : ctx.getString(res);
    }

    static String detail(Context ctx, LicenseCatalog.Document doc) {
        if (doc == null) return "";
        int res = detailRes(doc.assetPath);
        return res == 0 ? doc.detail : ctx.getString(res);
    }

    static int sectionTitleRes(String id) {
        if ("public".equals(id)) return R.string.variant_final_licenses_section_public;
        if ("q6".equals(id)) return R.string.variant_final_licenses_section_q6;
        if ("morphology".equals(id)) return R.string.variant_final_licenses_section_morphology;
        if ("themes".equals(id)) return R.string.variant_final_licenses_section_themes;
        if ("fonts".equals(id)) return R.string.variant_final_licenses_section_fonts;
        if ("icons".equals(id)) return R.string.variant_final_licenses_section_icons;
        return 0;
    }

    static int titleRes(String asset) {
        if (asset == null) return 0;
        switch (asset) {
            case "licenses/public-pack/NOTICE.txt":
                return R.string.variant_final_license_public_pack_notice_title;
            case "licenses/public-pack/manifest.json":
                return R.string.variant_final_license_public_pack_manifest_title;
            case "licenses/public/Apache-2.0.txt":
                return R.string.variant_final_license_apache_2_title;
            case "licenses/public/AOSP-LatinIME-NOTICE.txt":
                return R.string.variant_final_license_aosp_latinime_notice_title;
            case "licenses/public/Unicode-3.0.txt":
                return R.string.variant_final_license_unicode_3_title;
            case "licenses/public/MIT-emojilib.txt":
                return R.string.variant_final_license_emojilib_mit_title;
            case "licenses/public/MIT-betterkb.txt":
                return R.string.variant_final_license_betterkb_mit_title;
            case "licenses/Tatoeba-CC-BY-2.0-FR.txt":
                return R.string.variant_final_license_tatoeba_cc_by_title;
            case "licenses/q6/manifest.json":
                return R.string.variant_final_license_q6_manifest_title;
            case "licenses/q6/attribution-ru.txt":
                return R.string.variant_final_license_q6_attribution_ru_title;
            case "licenses/q6/attribution-en.txt":
                return R.string.variant_final_license_q6_attribution_en_title;
            case "licenses/open_morphology/manifest.json":
                return R.string.variant_final_license_morph_manifest_title;
            case "licenses/open_morphology/README.md":
                return R.string.variant_final_license_morph_readme_title;
            case "licenses/open_morphology/licenses/Apache-2.0.txt":
                return R.string.variant_final_license_morph_apache_title;
            case "licenses/open_morphology/licenses/AOSP-NOTICE.txt":
                return R.string.variant_final_license_morph_aosp_notice_title;
            case "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt":
                return R.string.variant_final_license_hunspell_readme_title;
            case "licenses/open_morphology/licenses/SCOWL-Copyright.txt":
                return R.string.variant_final_license_scowl_copyright_title;
            case "licenses/themes/MIT-Catppuccin.txt":
                return R.string.variant_final_license_theme_catppuccin_title;
            case "licenses/themes/MIT-Dracula.txt":
                return R.string.variant_final_license_theme_dracula_title;
            case "licenses/themes/MIT-Gruvbox.txt":
                return R.string.variant_final_license_theme_gruvbox_title;
            case "licenses/themes/MIT-Nord.txt":
                return R.string.variant_final_license_theme_nord_title;
            case "licenses/themes/MIT-RosePine.txt":
                return R.string.variant_final_license_theme_rose_pine_title;
            case "licenses/themes/MIT-Solarized.txt":
                return R.string.variant_final_license_theme_solarized_title;
            case "licenses/fonts/Apache-2.0-Roboto.txt":
                return R.string.variant_final_license_font_roboto_title;
            case "licenses/fonts/OFL-FiraSans.txt":
                return R.string.variant_final_license_font_fira_sans_title;
            case "licenses/fonts/OFL-Manrope.txt":
                return R.string.variant_final_license_font_manrope_title;
            case "licenses/fonts/OFL-Montserrat.txt":
                return R.string.variant_final_license_font_montserrat_title;
            case "licenses/fonts/OFL-Oswald.txt":
                return R.string.variant_final_license_font_oswald_title;
            case "licenses/fonts/OFL-TitilliumWeb.txt":
                return R.string.variant_final_license_font_titillium_web_title;
            case "licenses/fonts/OFL-ZillaSlab.txt":
                return R.string.variant_final_license_font_zilla_slab_title;
            case "licenses/icons/Apache-2.0-MaterialIcons.txt":
                return R.string.variant_final_license_icons_material_title;
            default:
                return 0;
        }
    }

    static int detailRes(String asset) {
        if (asset == null) return 0;
        switch (asset) {
            case "licenses/public-pack/NOTICE.txt":
                return R.string.variant_final_license_public_pack_notice_detail;
            case "licenses/public-pack/manifest.json":
                return R.string.variant_final_license_public_pack_manifest_detail;
            case "licenses/public/Apache-2.0.txt":
                return R.string.variant_final_license_apache_2_detail;
            case "licenses/public/AOSP-LatinIME-NOTICE.txt":
                return R.string.variant_final_license_aosp_latinime_notice_detail;
            case "licenses/public/Unicode-3.0.txt":
                return R.string.variant_final_license_unicode_3_detail;
            case "licenses/public/MIT-emojilib.txt":
                return R.string.variant_final_license_emojilib_mit_detail;
            case "licenses/public/MIT-betterkb.txt":
                return R.string.variant_final_license_betterkb_mit_detail;
            case "licenses/Tatoeba-CC-BY-2.0-FR.txt":
                return R.string.variant_final_license_tatoeba_cc_by_detail;
            case "licenses/q6/manifest.json":
                return R.string.variant_final_license_q6_manifest_detail;
            case "licenses/q6/attribution-ru.txt":
                return R.string.variant_final_license_q6_attribution_ru_detail;
            case "licenses/q6/attribution-en.txt":
                return R.string.variant_final_license_q6_attribution_en_detail;
            case "licenses/open_morphology/manifest.json":
                return R.string.variant_final_license_morph_manifest_detail;
            case "licenses/open_morphology/README.md":
                return R.string.variant_final_license_morph_readme_detail;
            case "licenses/open_morphology/licenses/Apache-2.0.txt":
                return R.string.variant_final_license_morph_apache_detail;
            case "licenses/open_morphology/licenses/AOSP-NOTICE.txt":
                return R.string.variant_final_license_morph_aosp_notice_detail;
            case "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt":
                return R.string.variant_final_license_hunspell_readme_detail;
            case "licenses/open_morphology/licenses/SCOWL-Copyright.txt":
                return R.string.variant_final_license_scowl_copyright_detail;
            case "licenses/themes/MIT-Catppuccin.txt":
                return R.string.variant_final_license_theme_catppuccin_detail;
            case "licenses/themes/MIT-Dracula.txt":
                return R.string.variant_final_license_theme_dracula_detail;
            case "licenses/themes/MIT-Gruvbox.txt":
                return R.string.variant_final_license_theme_gruvbox_detail;
            case "licenses/themes/MIT-Nord.txt":
                return R.string.variant_final_license_theme_nord_detail;
            case "licenses/themes/MIT-RosePine.txt":
                return R.string.variant_final_license_theme_rose_pine_detail;
            case "licenses/themes/MIT-Solarized.txt":
                return R.string.variant_final_license_theme_solarized_detail;
            case "licenses/fonts/Apache-2.0-Roboto.txt":
                return R.string.variant_final_license_font_roboto_detail;
            case "licenses/fonts/OFL-FiraSans.txt":
                return R.string.variant_final_license_font_fira_sans_detail;
            case "licenses/fonts/OFL-Manrope.txt":
                return R.string.variant_final_license_font_manrope_detail;
            case "licenses/fonts/OFL-Montserrat.txt":
                return R.string.variant_final_license_font_montserrat_detail;
            case "licenses/fonts/OFL-Oswald.txt":
                return R.string.variant_final_license_font_oswald_detail;
            case "licenses/fonts/OFL-TitilliumWeb.txt":
                return R.string.variant_final_license_font_titillium_web_detail;
            case "licenses/fonts/OFL-ZillaSlab.txt":
                return R.string.variant_final_license_font_zilla_slab_detail;
            case "licenses/icons/Apache-2.0-MaterialIcons.txt":
                return R.string.variant_final_license_icons_material_detail;
            default:
                return 0;
        }
    }
}
