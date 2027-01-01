package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SwitchRow
import java.util.Locale

@Composable
fun TunerCard(
    tuner: TunerStatus,
    incognito: Boolean,
    onAction: (TuningAction) -> Unit
) {
    val p = LocalPalette.current
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            SwitchRow(
                title = stringResource(R.string.variant_final_tuner_enable),
                subtitle = stringResource(R.string.variant_final_tuner_enable_sub),
                checked = tuner.enabled,
                onCheckedChange = { onAction(TuningAction.TunerEnabled(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            Column(Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp)) {
                val delta = String.format(Locale.ROOT, "%+.3f", tuner.lastDeltaMilli / 1000.0)
                AppText(
                    stringResource(R.string.variant_final_tuner_status,
                        stringResource(if (tuner.enabled) R.string.variant_final_tuner_enabled_on
                        else R.string.variant_final_tuner_enabled_off),
                        tuner.windowSignals, tuner.totalSignals),
                    size = 12.5.sp, color = Color(p.ink)
                )
                Spacer(Modifier.height(2.dp))
                AppText(
                    stringResource(R.string.variant_final_tuner_counts,
                        tuner.acceptedCorrections, tuner.manualPicks, tuner.undos,
                        tuner.reverts, tuner.backspacesAfterCommit),
                    size = 11.5.sp, color = Color(p.muted)
                )
                AppText(
                    stringResource(R.string.variant_final_tuner_applies, tuner.applies, delta),
                    size = 11.5.sp, color = Color(p.muted)
                )
                if (incognito) {
                    AppText(
                        stringResource(R.string.variant_final_tuner_incognito),
                        size = 11.5.sp, color = Color(p.warn)
                    )
                }
                AppText(
                    stringResource(R.string.variant_final_tuner_apply_hint),
                    size = 11.5.sp, color = Color(p.muted)
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsButton(
                        text = stringResource(R.string.variant_final_tuner_apply),
                        style = AppButtonStyle.TONAL,
                        minHeight = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(TuningAction.TunerApply) }
                    )
                    SettingsButton(
                        text = stringResource(R.string.variant_final_tuner_reset),
                        style = AppButtonStyle.OUTLINED,
                        minHeight = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(TuningAction.TunerReset) }
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
