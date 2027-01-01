package ru.betterkb.mobile.settings.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import ru.betterkb.mobile.settings.core.DebugGate
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.CircleIconTile
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.quick.QuickFormat

@Composable
fun SecondaryMenu(
    summary: HomeSummary,
    onNavigate: (SettingsScreen, String?) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            stringResource(R.string.variant_final_home_section_what),
            color = Color(p.muted), size = 11.5.sp, weight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        AppText(
            stringResource(R.string.variant_final_home_section_count),
            color = Color(p.muted), size = 11.5.sp
        )
    }
    val langSeed = if (p.dark) 0xFFDDA0B7.toInt() else 0xFFC96B8E.toInt()
    val dictSeed = if (p.dark) 0xFFC2D28A.toInt() else 0xFF7F9048.toInt()
    val gestureSeed = if (p.dark) 0xFFD9B183.toInt() else 0xFFA97845.toInt()
    val quickSeed = if (p.dark) 0xFF9BB6FF.toInt() else 0xFF4F73C7.toInt()
    val ru = summary.languageCode != "en"
    val first = stringResource(if (ru) R.string.variant_final_home_lang_ru
    else R.string.variant_final_home_lang_en)
    val second = stringResource(if (ru) R.string.variant_final_home_lang_en
    else R.string.variant_final_home_lang_ru)
    val phon = stringResource(if (summary.phonetic) R.string.variant_final_home_phonetic_on
    else R.string.variant_final_home_phonetic_off)
    val langSummary = stringResource(R.string.variant_final_home_lang_summary, first, second, phon)
    val dictSummary = stringResource(R.string.variant_final_home_dict_summary,
        summary.dictUserCount, summary.dictBlockedCount)
    val gestureSummary = stringResource(R.string.variant_final_home_gestures_summary,
        stringResource(if (summary.swipeTyping) R.string.variant_final_pill_on
        else R.string.variant_final_pill_off))
    val quickSummary = QuickFormat.quickSummary(context, summary.quickActiveCount)

    AppCard(radius = 20.dp) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
            MenuRow(
                R.drawable.variant_final_ic_globe, langSeed,
                stringResource(R.string.variant_final_home_lang_title), langSummary
            ) { onNavigate(SettingsScreen.LANGUAGE, null) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_book, dictSeed,
                stringResource(R.string.variant_final_home_dict_title), dictSummary
            ) { onNavigate(SettingsScreen.DICTIONARY, null) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_bolt, gestureSeed,
                stringResource(R.string.variant_final_home_gestures_title), gestureSummary
            ) { onNavigate(SettingsScreen.GESTURES, null) }
            HLine(Modifier.padding(start = 62.dp))
            MenuRow(
                R.drawable.variant_final_ic_bolt, quickSeed,
                stringResource(R.string.variant_final_home_quick_title), quickSummary
            ) { onNavigate(SettingsScreen.QUICK, null) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FooterLink(stringResource(R.string.variant_final_home_help)) {
            onNavigate(SettingsScreen.HELP, null)
        }
        AppText("·", color = Color(p.muted), size = 13.sp,
            modifier = Modifier.padding(horizontal = 3.dp))
        FooterLink(stringResource(R.string.variant_final_home_about)) {
            onNavigate(SettingsScreen.ABOUT, null)
        }
    }

    if (summary.debug && DebugGate.developerAvailable(summary.debug)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(p.cardSoft))
                .border(1.dp, Color(p.lineStrong), RoundedCornerShape(18.dp))
                .clickable { onNavigate(SettingsScreen.DEVELOPER, null) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppImage(R.drawable.variant_final_ic_terminal, null,
                Modifier.size(20.dp), Color(p.muted))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                AppText(stringResource(R.string.variant_final_home_dev),
                    size = 14.sp, weight = FontWeight.SemiBold)
                AppText(stringResource(R.string.variant_final_home_dev_sub),
                    size = 11.5.sp, color = Color(p.muted))
            }
            MutedPill(
                stringResource(R.string.variant_final_home_dev_badge),
                Color(p.amberSoft), Color(p.amber)
            )
            Spacer(Modifier.width(4.dp))
            AppImage(R.drawable.variant_final_ic_chevron, null,
                Modifier.size(18.dp), Color(p.muted))
        }
    }
}

@Composable
private fun MenuRow(
    iconRes: Int,
    seed: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircleIconTile(iconRes, seed)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            AppText(title, size = 15.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            AppText(subtitle, size = 11.5.sp, color = Color(p.muted), lineHeight = 14.sp)
        }
        AppImage(R.drawable.variant_final_ic_chevron, null,
            Modifier.size(18.dp), Color(p.muted))
    }
}

@Composable
private fun FooterLink(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(text, color = Color(p.muted), size = 13.sp, weight = FontWeight.Medium)
    }
}
