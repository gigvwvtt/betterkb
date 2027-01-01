package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.ConfirmDialog
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.settings.core.ui.SwitchRow

@Composable
fun PrecisionScreen(
    tuning: TuningUiState,
    langCode: String,
    onAction: (TuningAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val lang = if ("en".equals(langCode, ignoreCase = true)) "en" else "ru"
    SettingsScaffold(
        title = stringResource(R.string.variant_final_precision_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppText(
                stringResource(R.string.variant_final_precision_note),
                color = Color(p.muted), size = 12.5.sp, lineHeight = 15.sp
            )
            SectionTitle(stringResource(R.string.variant_final_tuning_primary_title))
            AppText(
                stringResource(R.string.variant_final_tuning_primary_sub,
                    stringResource(if (lang == "en") R.string.variant_final_lang_en
                    else R.string.variant_final_lang_ru)),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            val primary = listOf(
                "calibration.confidence_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_confidence_known,
                "calibration.confidence_oov.$lang.medium" to
                    R.string.variant_final_tuning_primary_confidence_oov,
                "calibration.evidence_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_evidence_known,
                "calibration.margin_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_margin_known,
                "calibration.elongation_confidence_relief" to
                    R.string.variant_final_tuning_primary_relief_elongation,
                "calibration.user_confidence_relief" to
                    R.string.variant_final_tuning_primary_relief_user
            )
            primary.forEach { (key, titleRes) ->
                val param = tuning.param(key) ?: return@forEach
                PrimaryParamCard(param, tuning, titleRes, onAction)
            }

            SectionTitle(stringResource(R.string.variant_final_tuning_all_params_title))
            val catalog = tuning.catalog
            val modifiedAll = catalog.count {
                TuningModel.differs(tuning.value(it), it.defaultValue, it.step)
            }
            AppText(
                stringResource(R.string.variant_final_param_group_count, catalog.size) +
                    " · " +
                    stringResource(R.string.variant_final_param_changed_count, modifiedAll),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            TuningContent.precisionParamGroups.forEach { subgroup ->
                val params = catalog.filter { it.subgroup == subgroup }
                if (params.isNotEmpty()) {
                    ParamGroup(subgroup, params, tuning, onAction)
                }
            }

            SectionTitle(stringResource(R.string.variant_final_precision_rare_title))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    TuningContent.rareKeys.forEachIndexed { index, key ->
                        if (index > 0) HLine(Modifier.padding(start = 16.dp))
                        SwitchRow(
                            title = stringResource(SettingsLabels.toggleTitleRes(key)),
                            subtitle = stringResource(SettingsLabels.toggleSubRes(key)),
                            checked = tuning.flag(key),
                            onCheckedChange = { onAction(TuningAction.ToggleSetting(key, it)) }
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.variant_final_tuner_title))
            TunerCard(tuning.tuner, tuning.incognito, onAction)

            AppCard(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                onClick = { onAction(TuningAction.RequestReset) }
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_reset_tuning),
                        color = Color(p.warn), size = 14.5.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    AppText(
                        stringResource(R.string.variant_final_reset_tuning_sub),
                        color = Color(p.muted), size = 12.sp
                    )
                }
            }
        }
    }

    val editor = tuning.paramEditor
    if (editor != null) {
        val param = tuning.param(editor.key)
        if (param != null) {
            ParamEditorSheet(param, tuning, onAction)
        }
    }
    if (tuning.showResetConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.variant_final_reset_confirm_title),
            message = stringResource(R.string.variant_final_reset_confirm_message),
            positive = stringResource(R.string.variant_final_reset_confirm_ok),
            onAccept = { onAction(TuningAction.ConfirmReset) },
            onDismiss = { onAction(TuningAction.DismissReset) }
        )
    }
}
