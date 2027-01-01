package ru.betterkb.mobile.settings.info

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.LicenseCatalog
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold

@Composable
fun LicensesScreen(
    onOpenLicense: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_licenses_title),
        onBack = onBack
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
                SectionTitle(stringResource(LicenseLabels.sectionTitleRes(section.id)))
                AppCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        section.documents.forEachIndexed { index, doc ->
                            if (index > 0) HLine(Modifier.padding(start = 16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                    .clickable {
                                        onOpenLicense(
                                            doc.assetPath,
                                            LicenseContent.titleKeys[doc.assetPath] ?: ""
                                        )
                                    }
                                    .padding(
                                        start = 14.dp, top = 10.dp, end = 12.dp, bottom = 10.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    AppText(
                                        stringResource(LicenseLabels.titleRes(doc.assetPath)),
                                        size = 14.5.sp, weight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    AppText(
                                        stringResource(LicenseLabels.detailRes(doc.assetPath)),
                                        size = 12.sp, color = Color(p.muted),
                                        lineHeight = 14.sp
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
        }
    }
}

@Composable
fun LicenseTextScreen(
    info: InfoUiState,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val asset = info.licenseAsset
    val title = if (asset.isNotEmpty())
        stringResource(LicenseLabels.titleRes(asset))
    else stringResource(R.string.variant_final_licenses_title)
    val missing = stringResource(R.string.variant_final_licenses_missing)
    val shown = when {
        info.licenseMissing && asset.isNotEmpty() -> "$missing\n$asset"
        info.licenseMissing || info.licenseText.isEmpty() -> missing
        else -> info.licenseText
    }
    SettingsScaffold(
        title = title,
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)
        ) {
            if (asset.isNotEmpty()) {
                AppText(
                    asset, color = Color(p.muted), size = 10.5.sp,
                    weight = FontWeight.SemiBold, letterSpacing = 0.2.sp,
                    modifier = Modifier.padding(
                        start = 2.dp, top = 4.dp, end = 2.dp, bottom = 2.dp)
                )
            }
            AppCard(modifier = Modifier.padding(top = 8.dp)) {
                Column(
                    Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    SelectionContainer {
                        AppText(shown, size = 13.sp, lineHeight = 18.sp, color = Color(p.ink))
                    }
                }
            }
        }
    }
}
