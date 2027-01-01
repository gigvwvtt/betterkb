package ru.betterkb.mobile.settings.quick

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsLabels

@Composable
fun QuickPlacementPreview(active: List<String>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    AppCard(modifier = modifier, background = Color(p.cardSoft), radius = 18.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.variant_final_quick_placement_title),
                    color = Color(p.accentText), size = 11.5.sp, weight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(3.dp))
                AppText(
                    stringResource(R.string.variant_final_quick_placement_sub),
                    size = 11.5.sp, color = Color(p.ink), lineHeight = 13.sp, maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.width(104.dp).height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(p.card))
                    .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        QuickActionsModel.ACTIONS.forEach { action ->
                            val isActive = action in active
                            Box(
                                Modifier.weight(1f).height(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isActive) Color(p.accentSoft) else Color(p.card))
                                    .border(1.dp,
                                        if (isActive) Color(p.accent) else Color(p.line),
                                        RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                AppImage(
                                    SettingsLabels.quickIconRes(action),
                                    stringResource(SettingsLabels.quickLabelRes(action)),
                                    Modifier.size(11.dp),
                                    if (isActive) Color(p.accentText) else Color(p.faint)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(8) {
                            Box(
                                Modifier.weight(1f).height(9.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(p.cardSoft))
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(7) { index ->
                            Box(
                                Modifier.weight(if (index == 3) 2.4f else 1f).height(11.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(p.cardSoft))
                            )
                        }
                    }
                }
            }
        }
    }
}
