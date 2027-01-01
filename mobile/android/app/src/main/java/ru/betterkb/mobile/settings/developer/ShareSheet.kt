package ru.betterkb.mobile.settings.developer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.betterkb.mobile.R
import ru.betterkb.mobile.logging.DebugLogSharePolicy
import ru.betterkb.mobile.settings.appearance.SettingsPalette
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.BottomSheet
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SwitchRow
import ru.betterkb.mobile.settings.core.ui.TextFieldInput

@Composable
fun ShareSheet(
    share: ShareUiState,
    onAction: (DeveloperAction) -> Unit
) {
    val p = LocalPalette.current
    var password by remember { mutableStateOf("") }
    BottomSheet(onDismiss = { onAction(DeveloperAction.ShareDismiss) }) {
        AppText(
            stringResource(R.string.variant_final_share_title),
            size = 24.sp, weight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        AppText(
            stringResource(R.string.variant_final_share_intro),
            size = 14.sp, color = Color(p.muted), lineHeight = 17.sp
        )
        Spacer(Modifier.height(14.dp))
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            background = Color(p.cardSoft), radius = 18.dp
        ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                SwitchRow(
                    title = stringResource(R.string.variant_final_share_redact_title),
                    subtitle = stringResource(R.string.variant_final_share_redact_sub),
                    checked = share.redact,
                    onCheckedChange = { onAction(DeveloperAction.ShareRedactChanged(it)) }
                )
                HLine(Modifier.padding(start = 16.dp))
                SwitchRow(
                    title = stringResource(R.string.variant_final_share_encrypt_title),
                    subtitle = stringResource(R.string.variant_final_share_encrypt_sub),
                    checked = share.encrypt,
                    onCheckedChange = { onAction(DeveloperAction.ShareEncryptChanged(it)) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        TextFieldInput(
            value = password,
            onValueChange = { password = it },
            placeholder = stringResource(R.string.variant_final_share_pass_hint),
            enabled = share.encrypt,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().then(
                if (share.encrypt) Modifier else Modifier.alpha(0.5f))
        )
        val summaryRes: Int
        val summaryFg: Color
        val summaryBg: Color
        when {
            share.redact && share.encrypt -> {
                summaryRes = R.string.variant_final_share_summary_safe
                summaryFg = Color(p.teal)
                summaryBg = Color(p.tealSoft)
            }
            !share.redact && !share.encrypt -> {
                summaryRes = R.string.variant_final_share_summary_risk
                summaryFg = Color(p.warn)
                summaryBg = Color(p.warnSoft)
            }
            !share.encrypt -> {
                summaryRes = R.string.variant_final_share_summary_no_encrypt
                summaryFg = Color(p.warn)
                summaryBg = Color(p.warnSoft)
            }
            else -> {
                summaryRes = R.string.variant_final_share_summary_no_redact
                summaryFg = Color(p.warn)
                summaryBg = Color(p.warnSoft)
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(summaryBg)
                .padding(horizontal = 13.dp, vertical = 11.dp)
        ) {
            AppText(
                stringResource(summaryRes),
                color = summaryFg, size = 13.sp, weight = FontWeight.SemiBold
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsButton(
                text = stringResource(R.string.variant_final_share_cancel),
                style = AppButtonStyle.OUTLINED,
                minHeight = 50.dp,
                modifier = Modifier.weight(0.85f),
                onClick = { onAction(DeveloperAction.ShareDismiss) }
            )
            SettingsButton(
                text = stringResource(R.string.variant_final_share_send),
                style = AppButtonStyle.PRIMARY,
                minHeight = 50.dp,
                modifier = Modifier.weight(1.35f),
                onClick = {
                    onAction(DeveloperAction.ShareSend(password))
                    password = ""
                }
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun ShareWarningDialog(
    warning: DebugLogSharePolicy.Warning,
    onAction: (DeveloperAction) -> Unit
) {
    val p = LocalPalette.current
    val warnCard = SettingsPalette.readableColor(p.card, p.warn, p.ink, 4.5)
    Dialog(
        onDismissRequest = { onAction(DeveloperAction.ShareWarningCancel) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x88000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onAction(DeveloperAction.ShareWarningCancel) }
                )
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
                background = Color(p.card),
                borderColor = Color(warnCard),
                borderWidth = 2.dp,
                radius = 24.dp
            ) {
                Column(Modifier.padding(22.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_warn_kicker),
                        color = Color(warnCard), size = 11.5.sp, weight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        stringResource(R.string.variant_final_warn_title),
                        color = Color(warnCard), size = 34.sp, weight = FontWeight.Bold,
                        lineHeight = 36.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    AppText(
                        stringResource(DeveloperFormat.warnBodyRes(warning)),
                        color = Color(warnCard), size = 17.sp, weight = FontWeight.Bold,
                        lineHeight = 20.sp
                    )
                    DeveloperFormat.warnShortRes(warning).forEach { lineRes ->
                        Box(
                            Modifier.fillMaxWidth().padding(top = 7.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(p.warnSoft))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            AppText(
                                "•  " + stringResource(lineRes),
                                color = Color(warnCard), size = 13.5.sp,
                                weight = FontWeight.SemiBold
                            )
                        }
                    }
                    SettingsButton(
                        text = stringResource(R.string.variant_final_warn_back),
                        style = AppButtonStyle.OUTLINED,
                        minHeight = 50.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                        onClick = { onAction(DeveloperAction.ShareWarningCancel) }
                    )
                    SettingsButton(
                        text = stringResource(DeveloperFormat.warnConfirmRes(warning)),
                        style = AppButtonStyle.DANGER,
                        minHeight = 50.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        onClick = { onAction(DeveloperAction.ShareWarningConfirm) }
                    )
                }
            }
        }
    }
}
