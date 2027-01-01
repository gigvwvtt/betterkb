package ru.betterkb.mobile.settings.compose

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.LicenseCatalog

@Composable
fun HelpScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    var open by remember { mutableStateOf(setOf<Int>()) }
    val questions = listOf(
        R.string.variant_final_help_q1,
        R.string.variant_final_help_q2,
        R.string.variant_final_help_q3,
        R.string.variant_final_help_q4,
        R.string.variant_final_help_q5,
        R.string.variant_final_help_q6,
        R.string.variant_final_help_q7
    )
    val answers = listOf(
        R.string.variant_final_help_a1,
        R.string.variant_final_help_a2,
        R.string.variant_final_help_a3,
        R.string.variant_final_help_a4,
        R.string.variant_final_help_a5,
        R.string.variant_final_help_a6,
        R.string.variant_final_help_a7
    )
    SettingsScaffold(
        title = stringResource(R.string.variant_final_help_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            questions.forEachIndexed { index, questionRes ->
                val isOpen = index in open
                AppCard(
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = if (index == 0) 6.dp else 8.dp),
                    onClick = {
                        open = if (isOpen) open - index else open + index
                    }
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
                        onIntent(SettingsIntent.Navigate(SettingsScreen.TEXT))
                    }
                    HLine(Modifier.padding(start = 16.dp))
                    InfoLinkRow(R.string.variant_final_help_link_appearance,
                        R.string.variant_final_task_appearance_sub) {
                        onIntent(SettingsIntent.Navigate(SettingsScreen.APPEARANCE))
                    }
                    HLine(Modifier.padding(start = 16.dp))
                    InfoLinkRow(R.string.variant_final_help_link_about,
                        R.string.variant_final_task_about_sub) {
                        onIntent(SettingsIntent.Navigate(SettingsScreen.ABOUT))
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
            AppText(stringResource(subRes), size = 12.sp, color = Color(p.muted),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppImage(R.drawable.variant_final_ic_chevron, null,
            Modifier.size(20.dp), Color(p.muted))
    }
}

@Composable
fun AboutScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_about_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            AppCard(modifier = Modifier.padding(top = 6.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                .background(Color(p.accent)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppText("bk", color = Color(p.onAccent), size = 17.sp,
                                weight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        AppText("betterkb", size = 21.sp, weight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    AppText(
                        stringResource(R.string.variant_final_about_intro),
                        size = 13.5.sp, color = Color(p.muted), lineHeight = 16.sp
                    )
                }
            }
            SectionTitle(stringResource(R.string.variant_final_about_title))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    val langLabel = stringResource(
                        if (state.engineLang.equals("en", ignoreCase = true))
                            R.string.variant_final_lang_en
                        else R.string.variant_final_lang_ru)
                    FactRow(R.string.variant_final_about_fact_version, state.versionName)
                    HLine(Modifier.padding(start = 16.dp))
                    FactRow(R.string.variant_final_about_fact_language, langLabel)
                    HLine(Modifier.padding(start = 16.dp))
                    FactRow(R.string.variant_final_about_fact_themes,
                        state.themeCount.toString())
                    HLine(Modifier.padding(start = 16.dp))
                    FactRow(R.string.variant_final_about_fact_licenses,
                        LicenseCatalog.allDocuments().size.toString())
                }
            }
            SectionTitle(stringResource(R.string.variant_final_about_section_features))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    FeatureRow(R.string.variant_final_about_feature_local,
                        R.string.variant_final_about_feature_local_sub)
                    HLine(Modifier.padding(start = 16.dp))
                    FeatureRow(R.string.variant_final_about_feature_open,
                        R.string.variant_final_about_feature_open_sub)
                    HLine(Modifier.padding(start = 16.dp))
                    FeatureRow(R.string.variant_final_about_feature_offline,
                        R.string.variant_final_about_feature_offline_sub)
                }
            }
            SettingsButton(
                text = stringResource(R.string.variant_final_about_open_licenses),
                style = AppButtonStyle.PRIMARY,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                onClick = { onIntent(SettingsIntent.Navigate(SettingsScreen.LICENSES)) }
            )
            SettingsButton(
                text = stringResource(R.string.variant_final_about_open_help),
                style = AppButtonStyle.OUTLINED,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                onClick = { onIntent(SettingsIntent.Navigate(SettingsScreen.HELP)) }
            )
        }
    }
}

@Composable
private fun FactRow(labelRes: Int, value: String) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(stringResource(labelRes), size = 14.sp, color = Color(p.muted),
            modifier = Modifier.weight(1f))
        AppText(value, size = 14.sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun FeatureRow(titleRes: Int, subRes: Int) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        AppText(stringResource(titleRes), size = 14.5.sp, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        AppText(stringResource(subRes), size = 12.5.sp, color = Color(p.muted),
            lineHeight = 15.sp)
    }
}

@Composable
fun LicensesScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_licenses_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            AppText(
                stringResource(R.string.variant_final_licenses_intro),
                size = 13.sp, color = Color(p.muted), lineHeight = 16.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
            )
            LicenseCatalog.sections().forEach { section ->
                SectionTitle(stringResource(SettingsLabels.licenseSectionTitleRes(section.id)))
                AppCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        section.documents.forEachIndexed { index, doc ->
                            if (index > 0) HLine(Modifier.padding(start = 16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                    .clickable {
                                        onIntent(SettingsIntent.OpenLicense(
                                            doc.assetPath,
                                            LicenseContent.titleKeys[doc.assetPath] ?: ""
                                        ))
                                    }
                                    .padding(start = 14.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    AppText(
                                        stringResource(SettingsLabels.licenseTitleRes(doc.assetPath)),
                                        size = 14.5.sp, weight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    AppText(
                                        stringResource(SettingsLabels.licenseDetailRes(doc.assetPath)),
                                        size = 12.sp, color = Color(p.muted),
                                        lineHeight = 14.sp
                                    )
                                }
                                AppImage(R.drawable.variant_final_ic_chevron, null,
                                    Modifier.size(20.dp), Color(p.muted))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LicenseTextScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val asset = state.licenseAsset
    val title = if (asset.isNotEmpty())
        stringResource(SettingsLabels.licenseTitleRes(asset))
    else stringResource(R.string.variant_final_licenses_title)
    val text = remember(asset) { readLicenseAsset(context, asset) }
    val missing = stringResource(R.string.variant_final_licenses_missing)
    val shown = when {
        text == null && asset.isNotEmpty() -> "$missing\n$asset"
        text == null || text.isEmpty() -> missing
        else -> text
    }
    SettingsScaffold(
        title = title,
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            if (asset.isNotEmpty()) {
                AppText(
                    asset, color = Color(p.muted), size = 10.5.sp,
                    weight = FontWeight.SemiBold, letterSpacing = 0.2.sp,
                    modifier = Modifier.padding(start = 2.dp, top = 4.dp, end = 2.dp, bottom = 2.dp)
                )
            }
            AppCard(modifier = Modifier.padding(top = 8.dp)) {
                Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp)) {
                    SelectionContainer {
                        AppText(shown, size = 13.sp, lineHeight = 18.sp,
                            color = Color(p.ink))
                    }
                }
            }
        }
    }
}

private fun readLicenseAsset(context: Context, asset: String): String? {
    if (asset.isEmpty()) return null
    return try {
        context.assets.open(asset).bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (ex: Exception) {
        null
    }
}

@Composable
fun DeveloperScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val developer = state.developer
    val profile = developer.profile
    SettingsScaffold(
        title = stringResource(R.string.variant_final_dev_title_long),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            Column(
                Modifier.padding(top = 6.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(p.cardSoft))
                    .border(1.dp, Color(p.lineStrong), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                AppText(
                    stringResource(R.string.variant_final_dev_intro),
                    size = 13.sp, color = Color(p.muted), lineHeight = 17.sp
                )
            }
            SectionTitle(stringResource(R.string.variant_final_dev_profile_section))
            val requestedPrivate = profile.requested == "private"
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.variant_final_dev_profile_public),
                    stringResource(R.string.variant_final_dev_profile_private)
                ),
                selectedIndex = if (requestedPrivate) 1 else 0,
                onSelect = { index ->
                    onIntent(SettingsIntent.ProfileSelected(
                        if (index == 1) "private" else "public"))
                }
            )
            AppCard(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                background = Color(p.cardSoft), radius = 18.dp
            ) {
                Column(Modifier.padding(16.dp)) {
                    AppText(
                        stringResource(if (profile.active == "private")
                            R.string.variant_final_dev_profile_private_desc
                        else R.string.variant_final_dev_profile_public_desc),
                        size = 13.sp, color = Color(p.ink), lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    AppText(
                        SettingsFormat.profileSummary(context, profile),
                        size = 12.sp, color = Color(p.muted)
                    )
                }
            }
            val last = developer.lastSwitch
            if (last != null) {
                AppCard(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    background = Color(p.tealSoft), radius = 18.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        AppText(
                            stringResource(R.string.variant_final_profile_switch_title),
                            color = Color(p.teal), size = 11.5.sp,
                            weight = FontWeight.SemiBold, letterSpacing = 0.3.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        AppText(
                            SettingsFormat.profileSwitchSummary(context, last),
                            size = 13.sp, color = Color(p.ink), lineHeight = 17.sp
                        )
                    }
                }
            }
            SectionTitle(stringResource(R.string.variant_final_dev_diagnostics_section))
            AppCard(
                background = Color(p.inverseBg),
                borderColor = Color(p.line),
                radius = 20.dp,
                onClick = { onIntent(SettingsIntent.ShareOpen) }
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp)
                        .padding(start = 14.dp, top = 14.dp, end = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .background(Color(p.inverseAccent)),
                        contentAlignment = Alignment.Center
                    ) {
                        AppImage(R.drawable.variant_final_ic_upload, null,
                            Modifier.size(21.dp), Color(p.inverseBg))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        AppText(
                            stringResource(R.string.variant_final_dev_share_title),
                            color = Color(p.inverseInk), size = 15.5.sp,
                            weight = FontWeight.SemiBold
                        )
                        AppText(
                            stringResource(R.string.variant_final_dev_share_sub),
                            color = Color(p.inverseMuted), size = 12.sp
                        )
                    }
                    AppImage(R.drawable.variant_final_ic_chevron, null,
                        Modifier.size(20.dp), Color(p.inverseInk))
                }
            }
        }
    }
}
