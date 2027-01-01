package ru.betterkb.mobile.settings.appearance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.HorizontalScrollRow
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SegmentedControl
import ru.betterkb.mobile.settings.core.ui.SwitchRow
import ru.betterkb.mobile.settings.core.ui.rememberAssetFontFamily
import ru.betterkb.mobile.ui.IconStyle
import ru.betterkb.mobile.ui.KeyboardFonts

@Composable
fun AppearanceKeyOptions(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit
) {
    val p = LocalPalette.current
    SectionTitle(stringResource(R.string.variant_final_font_title))
    AppCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            HorizontalScrollRow(Modifier.fillMaxWidth()) {
                KeyboardFonts.selectable().forEach { entry ->
                    val selected = entry.file == state.font
                    val family = rememberAssetFontFamily(entry.file)
                    AppCard(
                        modifier = Modifier.width(104.dp).padding(end = 8.dp),
                        background = Color(p.card),
                        borderColor = if (selected) Color(p.accent) else Color(p.line),
                        borderWidth = if (selected) 2.dp else 1.dp,
                        radius = 15.dp,
                        onClick = { onAction(AppearanceAction.SetKeyboardFont(entry.file)) }
                    ) {
                        Column(
                            Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 8.dp)
                        ) {
                            AppText(
                                stringResource(R.string.variant_final_font_sample),
                                color = Color(p.ink), size = 17.sp, fontFamily = family
                            )
                            Spacer(Modifier.height(2.dp))
                            AppText(
                                entry.name, color = Color(p.muted), size = 9.5.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    SectionTitle(stringResource(R.string.variant_final_keys_title))
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            SwitchRow(
                stringResource(R.string.variant_final_keys_transparent),
                stringResource(R.string.variant_final_keys_transparent_sub),
                state.transparent,
                { onAction(AppearanceAction.SetTransparentKeys(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            SwitchRow(
                stringResource(R.string.variant_final_keys_boxed),
                stringResource(R.string.variant_final_keys_boxed_sub),
                state.boxed,
                { onAction(AppearanceAction.SetBoxedKeys(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            SwitchRow(
                stringResource(R.string.variant_final_keys_hints),
                stringResource(R.string.variant_final_keys_hints_sub),
                state.keyHints,
                { onAction(AppearanceAction.SetKeyHints(it)) }
            )
        }
    }

    SectionTitle(stringResource(R.string.variant_final_space_label))
    AppText(
        stringResource(R.string.variant_final_space_label_sub),
        color = Color(p.muted), size = 12.sp, modifier = Modifier.padding(bottom = 6.dp)
    )
    val spaceIndex = when (state.spaceLabel) {
        "app" -> 1
        "off" -> 2
        else -> 0
    }
    val spaceOptions = listOf(
        stringResource(R.string.variant_final_space_label_layout),
        stringResource(R.string.variant_final_space_label_app),
        stringResource(R.string.variant_final_space_label_off)
    )
    SegmentedControl(
        options = spaceOptions,
        selectedIndex = spaceIndex,
        onSelect = { index ->
            val value = when (index) {
                1 -> "app"
                2 -> "off"
                else -> "layout"
            }
            onAction(AppearanceAction.SetSpaceLabel(value))
        }
    )

    SectionTitle(stringResource(R.string.variant_final_keys_icon_style))
    SegmentedControl(
        options = listOf(
            stringResource(R.string.variant_final_keys_icon_outline),
            stringResource(R.string.variant_final_keys_icon_filled)
        ),
        selectedIndex = if (state.iconStyle == IconStyle.FILLED) 1 else 0,
        onSelect = { index ->
            onAction(AppearanceAction.SetIconStyle(
                if (index == 1) IconStyle.FILLED else IconStyle.OUTLINE))
        }
    )
}
