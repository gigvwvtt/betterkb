package ru.betterkb.mobile.settings.tuning

import androidx.compose.runtime.Immutable
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.TuningSettings
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure numeric helpers shared by the precision tuning UI. */
object TuningModel {
    fun clamp(value: Double, min: Double, max: Double): Double {
        if (value.isNaN()) return min
        return max(min, min(max, value))
    }

    fun snapToStep(value: Double, min: Double, max: Double, step: Double): Double {
        if (!(step > 0.0) || step.isNaN()) return clamp(value, min, max)
        var snapped = min + Math.rint((value - min) / step) * step
        if (snapped < min) snapped = min
        if (snapped > max) snapped = max
        return snapped
    }

    fun differs(current: Double, reference: Double, step: Double): Boolean {
        val tolerance = max(1e-9, abs(step) * 0.25)
        return abs(current - reference) > tolerance
    }

    fun seekMax(minValue: Double, maxValue: Double, step: Double): Int {
        val span = maxValue - minValue
        val safeStep = if (step > 0) step else 1.0
        return max(1, (span / safeStep).roundToInt())
    }

    fun progressFor(value: Double, minValue: Double, maxValue: Double, step: Double): Int {
        val safeStep = if (step > 0) step else 1.0
        val progress = ((value - minValue) / safeStep).roundToInt()
        return max(0, min(seekMax(minValue, maxValue, safeStep), progress))
    }

    fun valueForProgress(
        progress: Int,
        minValue: Double,
        maxValue: Double,
        step: Double
    ): Double {
        val safeStep = if (step > 0) step else 1.0
        val value = minValue + progress * safeStep
        return snapToStep(value, minValue, maxValue, safeStep)
    }

    fun formatNumber(value: Double, integer: Boolean): String {
        if (integer) return Math.round(value).toString()
        return String.format(Locale.ROOT, "%.3f", value)
    }

    fun formatLogValue(value: Double): String {
        if (abs(value - Math.rint(value)) < 1e-9) {
            return Math.rint(value).toLong().toString()
        }
        return String.format(Locale.ROOT, "%.3f", value)
    }
}

/** Ordered tuning switches shown in the typing, gesture and precision screens. */
object TuningContent {
    val textGroupCorrections: List<String> = listOf(
        "auto_correct", "autocorrect_after_punctuation", "typo_guard",
        "backspace_undo_autocorrection"
    )
    val textGroupSpaces: List<String> = listOf(
        "smart_space", "doubleSpaceTapAddsPunctuation",
        "multipleSpaceTapAddsPunctuation", "autoCapsBox"
    )
    val textGroupHints: List<String> = listOf(
        "next_word_predictions", "context_model", "emoji_suggestions",
        "auto_learn", "auto_yo"
    )
    val textGroupPrivacy: List<String> = listOf("incognito")
    val gestureKeys: List<String> = listOf(
        "swipe_typing", "swipeLeft", "swipeRightToAddSpace", "holdSwipeDelete",
        "slide_modifiers"
    )
    val rareKeys: List<String> = listOf("record_gestures")

    val tuningToggleKeys: Set<String> = (
        textGroupCorrections + textGroupSpaces + textGroupHints +
            gestureKeys + rareKeys
        ).toSet()

    val precisionParamGroups: List<String> = listOf(
        "lengths", "confidence_oov", "confidence_known", "evidence_oov",
        "evidence_known", "margin_oov", "margin_known", "reliefs"
    )

    val primaryParamKeys: List<String> = listOf(
        "confidence_known", "confidence_oov", "evidence_known", "margin_known",
        "elongation_confidence_relief", "user_confidence_relief"
    )
}

@Immutable
data class ParamEditorUi(val key: String)

@Immutable
data class TuningUiState(
    val flags: Map<String, Boolean> = emptyMap(),
    val incognito: Boolean = false,
    val catalog: List<TuningParam> = emptyList(),
    val values: Map<String, Double> = emptyMap(),
    val calibrationPreset: String = "",
    val tuner: TunerStatus = TunerStatus.defaults(),
    val openGroups: Set<String> = setOf("lengths", "reliefs"),
    val paramEditor: ParamEditorUi? = null,
    val showResetConfirm: Boolean = false
) {
    fun flag(key: String): Boolean = flags[key] == true

    fun boolPreset(): String? = TuningSettings.detectPreset(flags)

    fun combinedPreset(): String? {
        val bool = boolPreset() ?: return null
        return if (bool == calibrationPreset) bool else null
    }

    fun param(key: String): TuningParam? = catalog.firstOrNull { it.key == key }

    fun value(param: TuningParam): Double =
        values[param.key]?.takeIf { !it.isNaN() } ?: param.defaultValue

    fun value(key: String): Double? {
        val param = param(key) ?: return null
        return value(param)
    }
}

sealed interface TuningAction {
    data class ToggleSetting(val key: String, val value: Boolean) : TuningAction
    data class ApplyPreset(val id: String) : TuningAction
    data object RequestReset : TuningAction
    data object DismissReset : TuningAction
    data object ConfirmReset : TuningAction
    data class SetValue(val key: String, val value: Double) : TuningAction
    data class OpenParamEditor(val key: String) : TuningAction
    data object CloseParamEditor : TuningAction
    data class TunerEnabled(val enabled: Boolean) : TuningAction
    data object TunerApply : TuningAction
    data object TunerReset : TuningAction
    data class ToggleParamGroup(val subgroup: String) : TuningAction
}
