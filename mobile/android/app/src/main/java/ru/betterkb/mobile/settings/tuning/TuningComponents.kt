package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.SwitchRow

@Composable
fun ToggleGroup(
    title: String,
    keys: List<String>,
    tuning: TuningUiState,
    onAction: (TuningAction) -> Unit
) {
    SectionTitle(title)
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            keys.forEachIndexed { index, key ->
                if (index > 0) HLine(Modifier.padding(start = 16.dp))
                val checked = if (key == "incognito") tuning.incognito else tuning.flag(key)
                SwitchRow(
                    title = stringResource(SettingsLabels.toggleTitleRes(key)),
                    subtitle = stringResource(SettingsLabels.toggleSubRes(key)),
                    checked = checked,
                    onCheckedChange = { onAction(TuningAction.ToggleSetting(key, it)) }
                )
            }
        }
    }
}
