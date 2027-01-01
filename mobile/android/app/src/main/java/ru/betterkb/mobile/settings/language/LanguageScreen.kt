package ru.betterkb.mobile.settings.language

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SegmentedControl
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold
import ru.betterkb.mobile.settings.core.ui.SwitchRow
import java.util.Locale

@Composable
fun LanguageScreen(
    language: LanguageUiState,
    onAction: (LanguageAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_language_title),
        onBack = onBack
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            SectionTitle(stringResource(R.string.variant_final_lang_section))
            AppCard {
                Column(Modifier.padding(vertical = 2.dp)) {
                    val languages = language.languages
                    languages.forEachIndexed { index, code ->
                        val selected = code.equals(language.lang, ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
                                .clickable { onAction(LanguageAction.SelectLanguage(code)) }
                                .padding(start = 16.dp, top = 12.dp, end = 10.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                AppText(
                                    LanguageFormat.languageTitle(context, code),
                                    size = 15.5.sp, weight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(2.dp))
                                AppText(
                                    LanguageFormat.languageSubtitle(context, code),
                                    size = 12.sp, color = Color(p.muted)
                                )
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .border(2.dp, if (selected) Color(p.accent)
                                    else Color(p.lineStrong), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        Modifier.size(12.dp).clip(CircleShape)
                                            .background(Color(p.accent))
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        if (index < languages.size - 1) {
                            HLine(Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }

            AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SwitchRow(
                        title = stringResource(R.string.variant_final_phonetic),
                        subtitle = stringResource(R.string.variant_final_phonetic_sub),
                        checked = language.phonetic,
                        onCheckedChange = { onAction(LanguageAction.SetPhonetic(it)) }
                    )
                }
            }

            SectionTitle(stringResource(R.string.variant_final_layout_section))
            val code = language.lang.lowercase(Locale.ROOT)
            val langLabel = when (code) {
                "en" -> stringResource(R.string.variant_final_lang_en)
                "ru" -> stringResource(R.string.variant_final_lang_ru)
                else -> code.uppercase(Locale.ROOT)
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(p.cardSoft))
                    .border(1.dp, Color(p.line), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AppText(
                    stringResource(R.string.variant_final_layout_current,
                        language.layoutKey, langLabel),
                    size = 14.sp, color = Color(p.ink)
                )
            }
            AppText(
                stringResource(R.string.variant_final_layout_hint),
                color = Color(p.muted), size = 12.sp, modifier = Modifier.padding(top = 6.dp)
            )

            AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 14.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_one_handed),
                        size = 15.5.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    AppText(
                        stringResource(R.string.variant_final_one_handed_sub),
                        size = 12.5.sp, color = Color(p.muted)
                    )
                    Spacer(Modifier.height(10.dp))
                    val sideIndex = when (language.oneHandedSide) {
                        "left" -> 1
                        "right" -> 2
                        else -> 0
                    }
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.variant_final_one_handed_full),
                            stringResource(R.string.variant_final_one_handed_left),
                            stringResource(R.string.variant_final_one_handed_right)
                        ),
                        selectedIndex = sideIndex,
                        onSelect = { index ->
                            val value = when (index) {
                                1 -> "left"
                                2 -> "right"
                                else -> "off"
                            }
                            onAction(LanguageAction.SetOneHandedSide(value))
                        }
                    )
                }
            }
        }
    }
}
