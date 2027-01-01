package ru.betterkb.mobile.settings.language;

/** Immutable display model for one selectable keyboard language. */
final class LanguageOption {
    final String code;
    final String title;
    final String subtitle;

    LanguageOption(String code, String title, String subtitle) {
        this.code = code;
        this.title = title;
        this.subtitle = subtitle;
    }
}
