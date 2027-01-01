package ru.betterkb.mobile.settings.language

import android.content.Context
import ru.betterkb.mobile.R
import java.util.Locale

object LanguageFormat {
    fun languageTitle(context: Context, code: String): String =
        when (code.lowercase(Locale.ROOT)) {
            "ru" -> context.getString(R.string.variant_final_lang_ru)
            "en" -> context.getString(R.string.variant_final_lang_en)
            else -> code.uppercase(Locale.ROOT)
        }

    fun languageSubtitle(context: Context, code: String): String =
        when (code.lowercase(Locale.ROOT)) {
            "ru" -> context.getString(R.string.variant_final_lang_ru_sub)
            "en" -> context.getString(R.string.variant_final_lang_en_sub)
            else -> context.getString(R.string.variant_final_lang_current_sub)
        }

    fun pluralWord(context: Context, count: Int): String {
        val mod10 = count % 10
        val mod100 = count % 100
        return when {
            mod10 == 1 && mod100 != 11 -> context.getString(R.string.variant_final_word_one)
            mod10 in 2..4 && (mod100 < 12 || mod100 > 14) ->
                context.getString(R.string.variant_final_word_few)
            else -> context.getString(R.string.variant_final_word_many)
        }
    }

    fun wordsCount(context: Context, count: Int): String =
        context.getString(R.string.variant_final_words_count, count, pluralWord(context, count))
}
