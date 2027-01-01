package ru.betterkb.mobile.settings.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.SettingsPalette

@Composable
fun LoadingScreen(palette: SettingsPalette) {
    Box(Modifier.fillMaxSize().background(Color(palette.bg)), contentAlignment = Alignment.Center) {
        AppCard(background = Color(palette.card), radius = 20.dp) {
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    color = Color(palette.accent),
                    trackColor = Color(palette.line)
                )
                Spacer(Modifier.height(12.dp))
                AppText(
                    stringResource(R.string.variant_final_loading),
                    size = 14.sp,
                    color = Color(palette.ink),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ProfileSwitchOverlay(palette: SettingsPalette) {
    Box(
        Modifier.fillMaxSize().background(Color(palette.bg).copy(alpha = 0.91f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        AppCard(
            modifier = Modifier.padding(horizontal = 28.dp),
            background = Color(palette.card),
            radius = 20.dp
        ) {
            Column(
                Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    color = Color(palette.accent),
                    trackColor = Color(palette.line)
                )
                Spacer(Modifier.height(10.dp))
                AppText(
                    stringResource(R.string.variant_final_profile_switching),
                    size = 14.sp,
                    color = Color(palette.ink),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
