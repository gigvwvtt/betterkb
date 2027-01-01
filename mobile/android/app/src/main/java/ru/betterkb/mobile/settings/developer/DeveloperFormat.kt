package ru.betterkb.mobile.settings.developer

import android.content.Context
import ru.betterkb.mobile.R

object DeveloperFormat {
    fun profileLabel(context: Context, profile: String): String = when (profile) {
        "private" -> context.getString(R.string.variant_final_dev_profile_private_label)
        else -> context.getString(R.string.variant_final_dev_profile_public_label)
    }

    fun sourceLabel(context: Context, source: String): String = when (source) {
        "pref" -> context.getString(R.string.variant_final_dev_source_pref)
        "default" -> context.getString(R.string.variant_final_dev_source_default)
        "intent" -> context.getString(R.string.variant_final_dev_source_intent)
        "env" -> context.getString(R.string.variant_final_dev_source_env)
        "release_forced" -> context.getString(R.string.variant_final_dev_source_release)
        else -> source
    }

    fun profileSummary(context: Context, profile: ProfileUi): String {
        if (profile.fallback) {
            val reason = if (profile.detail.isEmpty()) profile.reason
            else "${profile.reason} ${profile.detail}"
            return context.getString(R.string.variant_final_dev_profile_fallback,
                profileLabel(context, profile.active),
                profileLabel(context, profile.requested), reason)
        }
        return context.getString(R.string.variant_final_dev_profile_status,
            profileLabel(context, profile.active),
            sourceLabel(context, profile.source))
    }

    fun profileSwitchSummary(context: Context, last: ProfileSwitchUi): String {
        var base = context.getString(R.string.variant_final_profile_switch_summary,
            profileLabel(context, last.active), last.userWords)
        if (last.fallback) {
            val reason = if (last.detail.isEmpty()) last.reason else "${last.reason} ${last.detail}"
            base += "\n" + context.getString(R.string.variant_final_dev_profile_fallback,
                profileLabel(context, last.active),
                profileLabel(context, last.requested), reason)
        }
        return base
    }

    fun warnShortRes(warning: ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning): List<Int> =
        when (warning) {
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNREDACTED ->
                listOf(R.string.variant_final_warn_unredacted_short)
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED ->
                listOf(R.string.variant_final_warn_unencrypted_short)
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> listOf(
                R.string.variant_final_warn_unencrypted_short,
                R.string.variant_final_warn_unredacted_short,
                R.string.variant_final_warn_both_short
            )
            else -> emptyList()
        }

    fun warnBodyRes(warning: ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning): Int =
        when (warning) {
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNREDACTED ->
                R.string.variant_final_warn_unredacted
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED ->
                R.string.variant_final_warn_unencrypted
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED ->
                R.string.variant_final_warn_both
            else -> R.string.variant_final_warn_both
        }

    fun warnConfirmRes(warning: ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning): Int =
        when (warning) {
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNREDACTED ->
                R.string.variant_final_warn_confirm_unredacted
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED ->
                R.string.variant_final_warn_confirm_unencrypted
            ru.betterkb.mobile.logging.DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED ->
                R.string.variant_final_warn_confirm_both
            else -> R.string.variant_final_warn_confirm_both
        }
}
