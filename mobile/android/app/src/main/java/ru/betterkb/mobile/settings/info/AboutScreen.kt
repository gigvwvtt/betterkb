package ru.betterkb.mobile.settings.info

import androidx.compose.foundation.background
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
import ru.betterkb.mobile.settings.LicenseCatalog
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold

@Composable
fun AboutScreen(
    info: InfoUiState,
    onNavigate: (SettingsScreen, String?) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_about_title),
        onBack = onBack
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
                            AppText(
                                "bk", color = Color(p.onAccent), size = 17.sp,
                                weight = FontWeight.Bold
                            )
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
                        if (info.engineLang.equals("en", ignoreCase = true))
                            R.string.variant_final_lang_en
                        else R.string.variant_final_lang_ru)
                    FactRow(R.string.variant_final_about_fact_version, info.versionName)
                    HLine(Modifier.padding(start = 16.dp))
                    FactRow(R.string.variant_final_about_fact_language, langLabel)
                    HLine(Modifier.padding(start = 16.dp))
                    FactRow(R.string.variant_final_about_fact_themes,
                        info.themeCount.toString())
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
                onClick = { onNavigate(SettingsScreen.LICENSES, null) }
            )
            SettingsButton(
                text = stringResource(R.string.variant_final_about_open_help),
                style = AppButtonStyle.OUTLINED,
                minHeight = 50.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                onClick = { onNavigate(SettingsScreen.HELP, null) }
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
        AppText(
            stringResource(labelRes), size = 14.sp, color = Color(p.muted),
            modifier = Modifier.weight(1f)
        )
        AppText(value, size = 14.sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun FeatureRow(titleRes: Int, subRes: Int) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        AppText(stringResource(titleRes), size = 14.5.sp, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        AppText(
            stringResource(subRes), size = 12.5.sp, color = Color(p.muted),
            lineHeight = 15.sp
        )
    }
}
