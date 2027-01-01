package ru.betterkb.mobile.settings.tuning

import android.content.Context
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.core.ui.SettingsLabels

object TuningFormat {
    fun paramValue(context: Context, param: TuningParam, value: Double): String {
        val number = TuningModel.formatNumber(value, param.isInt())
        return if (param.isInt() || param.unit == "chars") {
            number + " " + context.getString(R.string.variant_final_param_unit_chars)
        } else number
    }

    fun paramTitle(context: Context, param: TuningParam): String {
        if (param.subgroup == "lengths") {
            return when {
                param.key.endsWith(".short_max_len") ->
                    context.getString(R.string.variant_final_param_label_length_short)
                param.key.endsWith(".medium_max_len") ->
                    context.getString(R.string.variant_final_param_label_length_medium)
                else -> context.getString(R.string.variant_final_param_label_length_long)
            }
        }
        if (param.subgroup == "reliefs") {
            return when {
                param.key.endsWith("elongation_confidence_relief") ->
                    context.getString(R.string.variant_final_tuning_primary_relief_elongation)
                param.key.endsWith("user_confidence_relief") ->
                    context.getString(R.string.variant_final_tuning_primary_relief_user)
                else -> context.getString(R.string.variant_final_param_label_elongation_margin_relief)
            }
        }
        val res = SettingsLabels.paramGroupTitleRes(param.subgroup)
        return context.getString(res)
    }

    fun paramSubtitle(context: Context, param: TuningParam): String {
        if (param.subgroup == "lengths" || param.subgroup == "reliefs") return param.key
        val lang = if ("en".equals(param.lang, ignoreCase = true))
            context.getString(R.string.variant_final_param_lang_en)
        else context.getString(R.string.variant_final_param_lang_ru)
        val bucket = when (param.bucket) {
            "short" -> context.getString(R.string.variant_final_param_bucket_short)
            "medium" -> context.getString(R.string.variant_final_param_bucket_medium)
            "long" -> context.getString(R.string.variant_final_param_bucket_long)
            else -> context.getString(R.string.variant_final_param_bucket_extra_long)
        }
        return "$lang · $bucket"
    }
}
