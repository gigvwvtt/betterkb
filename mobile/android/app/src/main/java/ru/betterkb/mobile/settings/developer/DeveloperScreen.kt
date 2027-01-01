package ru.betterkb.mobile.settings.developer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SectionTitle
import ru.betterkb.mobile.settings.core.ui.SegmentedControl
import ru.betterkb.mobile.settings.core.ui.SettingsScaffold

@Composable
fun DeveloperScreen(
    developer: DeveloperUiState,
    onAction: (DeveloperAction) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val profile = developer.profile
    SettingsScaffold(
        title = stringResource(R.string.variant_final_dev_title_long),
        onBack = onBack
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
                    onAction(DeveloperAction.ProfileSelected(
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
                        DeveloperFormat.profileSummary(context, profile),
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
                            DeveloperFormat.profileSwitchSummary(context, last),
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
                onClick = { onAction(DeveloperAction.ShareOpen) }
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
                        AppImage(
                            R.drawable.variant_final_ic_upload, null,
                            Modifier.size(21.dp), Color(p.inverseBg)
                        )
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
                    AppImage(
                        R.drawable.variant_final_ic_chevron, null,
                        Modifier.size(20.dp), Color(p.inverseInk)
                    )
                }
            }
        }
    }

    if (developer.share.visible) {
        ShareSheet(developer.share, onAction)
    }
    val warning = developer.share.warning
    if (warning != null) {
        ShareWarningDialog(warning, onAction)
    }
}
