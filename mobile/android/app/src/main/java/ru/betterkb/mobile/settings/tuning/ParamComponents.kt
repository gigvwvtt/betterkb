package ru.betterkb.mobile.settings.tuning

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppSlider
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.MutedPill
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import kotlin.math.abs

@Composable
fun PrimaryParamCard(
    param: TuningParam,
    tuning: TuningUiState,
    titleRes: Int,
    onAction: (TuningAction) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val current = tuning.value(param)
    var previewValue by remember(param.key) { mutableStateOf(current) }
    LaunchedEffect(current) { previewValue = current }
    val modified = TuningModel.differs(current, param.defaultValue, param.step)
    AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    stringResource(titleRes),
                    size = 15.5.sp, weight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                MutedPill(
                    TuningFormat.paramValue(context, param, previewValue),
                    Color(p.accentSoft), Color(p.accentText)
                )
            }
            Spacer(Modifier.height(4.dp))
            AppText(
                stringResource(R.string.variant_final_param_range_default,
                    TuningModel.formatNumber(param.minValue, param.isInt()),
                    TuningModel.formatNumber(param.maxValue, param.isInt()),
                    TuningModel.formatNumber(param.step, param.isInt()),
                    TuningFormat.paramValue(context, param, param.defaultValue)),
                color = Color(p.muted), size = 11.5.sp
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
            val descRes = SettingsLabels.paramGroupDescRes(param.subgroup)
            if (descRes != null) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 4.dp)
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
            if (modified) {
                SettingsButton(
                    text = stringResource(R.string.variant_final_param_reset_action),
                    style = AppButtonStyle.TEXT,
                    minHeight = 38.dp,
                    modifier = Modifier.padding(top = 2.dp),
                    onClick = {
                        onAction(TuningAction.SetValue(param.key, param.defaultValue))
                    }
                )
            }
        }
    }
}

@Composable
fun ParamGroup(
    subgroup: String,
    params: List<TuningParam>,
    tuning: TuningUiState,
    onAction: (TuningAction) -> Unit
) {
    val context = LocalContext.current
    val p = LocalPalette.current
    val open = subgroup in tuning.openGroups
    val modified = params.count {
        TuningModel.differs(tuning.value(it), it.defaultValue, it.step)
    }
    val titleRes = SettingsLabels.paramGroupTitleRes(subgroup)
    val descRes = SettingsLabels.paramGroupDescRes(subgroup)
    AppCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable { onAction(TuningAction.ToggleParamGroup(subgroup)) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    AppText(stringResource(titleRes), size = 15.sp, weight = FontWeight.SemiBold)
                    val sub = (if (descRes != null) stringResource(descRes) + " · " else "") +
                        stringResource(R.string.variant_final_param_group_count, params.size)
                    AppText(sub, size = 11.5.sp, color = Color(p.muted), maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
                if (modified > 0) {
                    Spacer(Modifier.width(6.dp))
                    MutedPill(
                        stringResource(R.string.variant_final_param_changed_count, modified),
                        Color(p.accentSoft), Color(p.accentText)
                    )
                }
                Spacer(Modifier.width(6.dp))
                AppImage(
                    if (open) R.drawable.variant_final_ic_up else R.drawable.variant_final_ic_down,
                    null, Modifier.size(20.dp), Color(p.muted)
                )
            }
            if (open) {
                HLine()
                params.forEach { param ->
                    val current = tuning.value(param)
                    val isModified = TuningModel.differs(current, param.defaultValue, param.step)
                    val subtitle = if (isModified) {
                        stringResource(R.string.variant_final_param_modified) + " · " +
                            TuningFormat.paramSubtitle(context, param)
                    } else TuningFormat.paramSubtitle(context, param)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .clickable { onAction(TuningAction.OpenParamEditor(param.key)) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            AppText(
                                TuningFormat.paramTitle(context, param),
                                size = 13.5.sp, weight = FontWeight.SemiBold
                            )
                            AppText(
                                subtitle, size = 11.sp,
                                color = if (isModified) Color(p.accentText) else Color(p.muted),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        MutedPill(
                            TuningFormat.paramValue(context, param, current),
                            if (isModified) Color(p.accentSoft) else Color(p.cardSoft),
                            if (isModified) Color(p.accentText) else Color(p.ink)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ParamSlider(
    param: TuningParam,
    current: Double,
    onPreview: (Double) -> Unit,
    onCommit: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val seekMax = TuningModel.seekMax(param.minValue, param.maxValue, param.step)
    var progress by remember(param.key) {
        mutableFloatStateOf(TuningModel.progressFor(
            current, param.minValue, param.maxValue, param.step).toFloat())
    }
    LaunchedEffect(current) {
        val target = TuningModel.progressFor(
            current, param.minValue, param.maxValue, param.step).toFloat()
        if (abs(target - progress) > 0.01f) progress = target
    }
    AppSlider(
        value = progress,
        onValueChange = { value ->
            progress = value
            onPreview(TuningModel.valueForProgress(
                value.toInt().coerceIn(0, seekMax), param.minValue, param.maxValue, param.step))
        },
        valueRange = 0f..seekMax.toFloat(),
        modifier = modifier,
        onValueChangeFinished = {
            onCommit(TuningModel.valueForProgress(
                progress.toInt().coerceIn(0, seekMax),
                param.minValue, param.maxValue, param.step))
        }
    )
}
