package ru.betterkb.mobile.settings.info

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold

@Composable
fun HelpScreen(
    info: InfoUiState,
    onAction: (InfoAction) -> Unit,
    onNavigate: (SettingsScreen, String?) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val questions = listOf(
        R.string.variant_final_help_q1, R.string.variant_final_help_q2,
        R.string.variant_final_help_q3, R.string.variant_final_help_q4,
        R.string.variant_final_help_q5, R.string.variant_final_help_q6,
        R.string.variant_final_help_q7
    )
    val answers = listOf(
        R.string.variant_final_help_a1, R.string.variant_final_help_a2,
        R.string.variant_final_help_a3, R.string.variant_final_help_a4,
        R.string.variant_final_help_a5, R.string.variant_final_help_a6,
        R.string.variant_final_help_a7
    )
    SettingsScaffold(
        title = stringResource(R.string.variant_final_help_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            questions.forEachIndexed { index, questionRes ->
                val isOpen = index in info.expandedHelp
                AppCard(
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = if (index == 0) 6.dp else 8.dp),
                    onClick = { onAction(InfoAction.ToggleHelp(index)) }
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppText(
                                stringResource(questionRes),
                                size = 14.5.sp, weight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            AppImage(
                                R.drawable.variant_final_ic_chevron, null,
                                Modifier.size(20.dp).graphicsLayer {
                                    rotationZ = if (isOpen) 90f else 0f
                                },
                                Color(p.muted)
                            )
                        }
                        AnimatedVisibility(
                            visible = isOpen,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            AppText(
                                stringResource(answers[index]),
                                size = 13.sp, color = Color(p.muted), lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
            SectionTitle(stringResource(R.string.variant_final_help_links_title))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    InfoLinkRow(R.string.variant_final_help_link_typing,
                        R.string.variant_final_task_typing_sub) {
                        onNavigate(SettingsScreen.TEXT, null)
                    }
                    HLine(Modifier.padding(start = 16.dp))
                    InfoLinkRow(R.string.variant_final_help_link_appearance,
                        R.string.variant_final_task_appearance_sub) {
                        onNavigate(SettingsScreen.APPEARANCE, null)
                    }
                    HLine(Modifier.padding(start = 16.dp))
                    InfoLinkRow(R.string.variant_final_help_link_about,
                        R.string.variant_final_task_about_sub) {
                        onNavigate(SettingsScreen.ABOUT, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLinkRow(titleRes: Int, subRes: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            AppText(stringResource(titleRes), size = 15.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            AppText(
                stringResource(subRes), size = 12.sp, color = Color(p.muted),
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        AppImage(
            R.drawable.variant_final_ic_chevron, null,
            Modifier.size(20.dp), Color(p.muted)
        )
    }
}
