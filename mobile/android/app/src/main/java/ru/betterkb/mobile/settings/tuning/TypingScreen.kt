package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold

@Composable
fun TypingScreen(
    tuning: TuningUiState,
    onAction: (TuningAction) -> Unit,
    onBack: () -> Unit,
    onOpenPrecision: () -> Unit
) {
    val p = LocalPalette.current
    val currentPreset = tuning.combinedPreset()
    SettingsScaffold(
        title = stringResource(R.string.variant_final_text_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            SectionTitle(stringResource(R.string.variant_final_tuning_presets))
            listOf(
                TuningSettings.PRESET_STRICT,
                TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED
            ).forEach { id ->
                PresetCard(id, id == currentPreset) {
                    onAction(TuningAction.ApplyPreset(id))
                }
            }
            if (currentPreset == null) {
                AppText(
                    stringResource(R.string.variant_final_preset_custom_note),
                    color = Color(p.accentText), size = 12.5.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
            }
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_corrections),
                keys = TuningContent.textGroupCorrections,
                tuning = tuning,
                onAction = onAction
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_spaces),
                keys = TuningContent.textGroupSpaces,
                tuning = tuning,
                onAction = onAction
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_hints),
                keys = TuningContent.textGroupHints,
                tuning = tuning,
                onAction = onAction
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_privacy),
                keys = TuningContent.textGroupPrivacy,
                tuning = tuning,
                onAction = onAction
            )
            AppCard(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                onClick = onOpenPrecision
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 68.dp)
                        .padding(start = 16.dp, top = 14.dp, end = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        AppText(
                            stringResource(R.string.variant_final_precision_entry),
                            size = 15.5.sp, weight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        AppText(
                            stringResource(R.string.variant_final_precision_entry_sub),
                            size = 12.5.sp, color = Color(p.muted)
                        )
                    }
                    AppImage(
                        R.drawable.variant_final_ic_chevron, null,
                        Modifier.size(20.dp), Color(p.muted)
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetCard(id: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        background = if (selected) Color(p.accentSoft) else Color(p.card),
        borderColor = if (selected) Color(p.accent) else Color(p.line),
        borderWidth = if (selected) 2.dp else 1.dp,
        radius = 20.dp,
        onClick = onClick
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(SettingsLabels.presetNameRes(id)),
                    size = 18.sp, weight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    MutedPill(
                        stringResource(R.string.variant_final_preset_selected),
                        Color(p.accent), Color(p.onAccent)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            AppText(
                stringResource(SettingsLabels.presetDescRes(id)),
                size = 13.5.sp, color = Color(p.muted), lineHeight = 17.sp
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingsLabels.presetTagRes(id).forEach { tagRes ->
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color(p.card) else Color(p.cardSoft))
                            .border(1.dp, Color(p.line), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        AppText(
                            stringResource(tagRes),
                            size = 11.5.sp, color = Color(p.muted),
                            weight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
