package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.settings.core.ui.SwitchRow

@Composable
fun GesturesScreen(
    tuning: TuningUiState,
    onAction: (TuningAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_gestures_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppCard(
                modifier = Modifier.padding(top = 6.dp),
                background = Color(p.cardSoft), radius = 18.dp
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    listOf(
                        R.string.variant_final_gesture_diagram_swipe,
                        R.string.variant_final_gesture_diagram_space,
                        R.string.variant_final_gesture_diagram_swipe_typing,
                        R.string.variant_final_gesture_diagram_hold
                    ).forEachIndexed { index, res ->
                        if (index > 0) Spacer(Modifier.height(4.dp))
                        AppText(
                            stringResource(res),
                            size = 13.sp,
                            color = if (index == 0) Color(p.accentText) else Color(p.ink)
                        )
                    }
                }
            }
            SectionTitle(stringResource(R.string.variant_final_gesture_section))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    TuningContent.gestureKeys.forEachIndexed { index, key ->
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
            AppText(
                stringResource(R.string.variant_final_gesture_note),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}
