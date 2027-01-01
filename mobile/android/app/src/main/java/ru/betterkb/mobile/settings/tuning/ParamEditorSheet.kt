package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.BottomSheet
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton

@Composable
fun ParamEditorSheet(
    param: TuningParam,
    tuning: TuningUiState,
    onAction: (TuningAction) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val current = tuning.value(param)
    var previewValue by remember(param.key) { mutableStateOf(current) }
    LaunchedEffect(current) { previewValue = current }
    BottomSheet(onDismiss = { onAction(TuningAction.CloseParamEditor) }) {
        AppText(
            stringResource(R.string.variant_final_param_sheet_title),
            color = Color(p.accentText), size = 11.5.sp, weight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
        Spacer(Modifier.height(2.dp))
        AppText(TuningFormat.paramTitle(context, param), size = 21.sp, weight = FontWeight.Bold)
        AppText(
            TuningFormat.paramSubtitle(context, param), size = 12.sp,
            color = Color(p.muted), modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(Modifier.height(14.dp))
        AppText(
            TuningFormat.paramValue(context, param, previewValue),
            size = 30.sp, weight = FontWeight.Bold
        )
        ParamSlider(
            param = param,
            current = current,
            onPreview = { previewValue = it },
            onCommit = { value ->
                if (TuningModel.differs(value, current, param.step)) {
                    onAction(TuningAction.SetValue(param.key, value))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        AppText(
            stringResource(R.string.variant_final_param_sheet_range,
                TuningModel.formatNumber(param.minValue, param.isInt()),
                TuningModel.formatNumber(param.maxValue, param.isInt()),
                TuningModel.formatNumber(param.step, param.isInt())) + "\n" +
                stringResource(R.string.variant_final_param_sheet_default,
                    TuningFormat.paramValue(context, param, param.defaultValue)) + "\n" +
                stringResource(R.string.variant_final_param_sheet_key, param.key),
            size = 12.sp, color = Color(p.muted), lineHeight = 16.sp
        )
        val descRes = ru.betterkb.mobile.settings.core.ui.SettingsLabels.paramGroupDescRes(param.subgroup)
        if (descRes != null) {
            Box(
                Modifier.fillMaxWidth().padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(p.cardSoft))
                    .padding(horizontal = 11.dp, vertical = 9.dp)
            ) {
                AppText(
                    stringResource(R.string.variant_final_param_what) + " " +
                        stringResource(descRes),
                    size = 12.sp, color = Color(p.ink), lineHeight = 15.sp
                )
            }
        }
        SettingsButton(
            text = stringResource(R.string.variant_final_param_sheet_reset),
            style = AppButtonStyle.OUTLINED,
            minHeight = 48.dp,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            onClick = {
                onAction(TuningAction.SetValue(param.key, param.defaultValue))
            }
        )
        SettingsButton(
            text = stringResource(R.string.variant_final_param_sheet_done),
            style = AppButtonStyle.PRIMARY,
            minHeight = 48.dp,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            onClick = { onAction(TuningAction.CloseParamEditor) }
        )
        Spacer(Modifier.height(14.dp))
    }
}
