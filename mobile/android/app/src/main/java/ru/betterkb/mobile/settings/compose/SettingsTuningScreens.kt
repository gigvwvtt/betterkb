package ru.betterkb.mobile.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.TuningSettings
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun TextScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val tuning = state.tuning
    val currentPreset = tuning.combinedPreset()
    SettingsScaffold(
        title = stringResource(R.string.variant_final_text_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            SectionTitle(stringResource(R.string.variant_final_tuning_presets))
            listOf(
                TuningSettings.PRESET_STRICT,
                TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED
            ).forEach { id ->
                val selected = id == currentPreset
                AppCard(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    background = if (selected) Color(p.accentSoft) else Color(p.card),
                    borderColor = if (selected) Color(p.accent) else Color(p.line),
                    borderWidth = if (selected) 2.dp else 1.dp,
                    radius = 20.dp,
                    onClick = { onIntent(SettingsIntent.ApplyPreset(id)) }
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppText(
                                stringResource(SettingsLabels.presetNameRes(id)),
                                size = 18.sp, weight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                MutedPill(
                                    stringResource(R.string.variant_final_preset_selected),
                                    Color(p.accent), Color(p.onAccent)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        AppText(
                            stringResource(SettingsLabels.presetDescRes(id)),
                            size = 13.5.sp, color = Color(p.muted), lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SettingsLabels.presetTagRes(id).forEach { tagRes ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) Color(p.card) else Color(p.cardSoft))
                                        .border(1.dp, Color(p.line), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    AppText(
                                        stringResource(tagRes),
                                        size = 11.5.sp, color = Color(p.muted),
                                        weight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (currentPreset == null) {
                AppText(
                    stringResource(R.string.variant_final_preset_custom_note),
                    color = Color(p.accentText), size = 12.5.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
            }

            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_corrections),
                keys = SettingsContent.textGroupCorrections,
                tuning = tuning,
                onIntent = onIntent
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_spaces),
                keys = SettingsContent.textGroupSpaces,
                tuning = tuning,
                onIntent = onIntent
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_hints),
                keys = SettingsContent.textGroupHints,
                tuning = tuning,
                onIntent = onIntent
            )
            ToggleGroup(
                title = stringResource(R.string.variant_final_text_group_privacy),
                keys = SettingsContent.textGroupPrivacy,
                tuning = tuning,
                onIntent = onIntent
            )

            AppCard(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                onClick = { onIntent(SettingsIntent.Navigate(SettingsScreen.PRECISION)) }
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 68.dp)
                        .padding(start = 16.dp, top = 14.dp, end = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        AppText(
                            stringResource(R.string.variant_final_precision_entry),
                            size = 15.5.sp, weight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        AppText(
                            stringResource(R.string.variant_final_precision_entry_sub),
                            size = 12.5.sp, color = Color(p.muted)
                        )
                    }
                    AppImage(R.drawable.variant_final_ic_chevron, null,
                        Modifier.size(20.dp), Color(p.muted))
                }
            }
        }
    }
}

@Composable
private fun ToggleGroup(
    title: String,
    keys: List<String>,
    tuning: TuningUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    SectionTitle(title)
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            keys.forEachIndexed { index, key ->
                if (index > 0) HLine(Modifier.padding(start = 16.dp))
                val checked = if (key == "incognito") tuning.incognito else tuning.flag(key)
                SwitchRow(
                    title = stringResource(SettingsLabels.toggleTitleRes(key)),
                    subtitle = stringResource(SettingsLabels.toggleSubRes(key)),
                    checked = checked,
                    onCheckedChange = { onIntent(SettingsIntent.ToggleSetting(key, it)) }
                )
            }
        }
    }
}

@Composable
fun GesturesScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    SettingsScaffold(
        title = stringResource(R.string.variant_final_gestures_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppCard(
                modifier = Modifier.padding(top = 6.dp),
                background = Color(p.cardSoft), radius = 18.dp
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    listOf(
                        R.string.variant_final_gesture_diagram_swipe,
                        R.string.variant_final_gesture_diagram_space,
                        R.string.variant_final_gesture_diagram_swipe_typing,
                        R.string.variant_final_gesture_diagram_hold
                    ).forEachIndexed { index, res ->
                        if (index > 0) Spacer(Modifier.height(4.dp))
                        AppText(
                            stringResource(res),
                            size = 13.sp,
                            color = if (index == 0) Color(p.accentText) else Color(p.ink)
                        )
                    }
                }
            }
            SectionTitle(stringResource(R.string.variant_final_gesture_section))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingsContent.gestureKeys.forEachIndexed { index, key ->
                        if (index > 0) HLine(Modifier.padding(start = 16.dp))
                        SwitchRow(
                            title = stringResource(SettingsLabels.toggleTitleRes(key)),
                            subtitle = stringResource(SettingsLabels.toggleSubRes(key)),
                            checked = state.tuning.flag(key),
                            onCheckedChange = { onIntent(SettingsIntent.ToggleSetting(key, it)) }
                        )
                    }
                }
            }
            AppText(
                stringResource(R.string.variant_final_gesture_note),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
fun PrecisionScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val tuning = state.tuning
    val lang = if ("en".equals(state.engineLang, ignoreCase = true)) "en" else "ru"
    SettingsScaffold(
        title = stringResource(R.string.variant_final_precision_title),
        onBack = { onIntent(SettingsIntent.Back) }
    ) {
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 28.dp)
        ) {
            AppText(
                stringResource(R.string.variant_final_precision_note),
                color = Color(p.muted), size = 12.5.sp, lineHeight = 15.sp
            )
            SectionTitle(stringResource(R.string.variant_final_tuning_primary_title))
            AppText(
                stringResource(R.string.variant_final_tuning_primary_sub,
                    stringResource(if (lang == "en") R.string.variant_final_lang_en
                    else R.string.variant_final_lang_ru)),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            val primary = listOf(
                "calibration.confidence_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_confidence_known,
                "calibration.confidence_oov.$lang.medium" to
                    R.string.variant_final_tuning_primary_confidence_oov,
                "calibration.evidence_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_evidence_known,
                "calibration.margin_known.$lang.medium" to
                    R.string.variant_final_tuning_primary_margin_known,
                "calibration.elongation_confidence_relief" to
                    R.string.variant_final_tuning_primary_relief_elongation,
                "calibration.user_confidence_relief" to
                    R.string.variant_final_tuning_primary_relief_user
            )
            primary.forEach { (key, titleRes) ->
                val param = tuning.param(key) ?: return@forEach
                PrimaryParamCard(param, tuning, titleRes, onIntent)
            }

            SectionTitle(stringResource(R.string.variant_final_tuning_all_params_title))
            val catalog = tuning.catalog
            val modifiedAll = catalog.count {
                TuningModel.differs(tuning.value(it), it.defaultValue, it.step)
            }
            AppText(
                stringResource(R.string.variant_final_param_group_count, catalog.size) +
                    " · " +
                    stringResource(R.string.variant_final_param_changed_count, modifiedAll),
                color = Color(p.muted), size = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            SettingsContent.precisionParamGroups.forEach { subgroup ->
                val params = catalog.filter { it.subgroup == subgroup }
                if (params.isNotEmpty()) {
                    ParamGroup(subgroup, params, tuning, onIntent)
                }
            }

            SectionTitle(stringResource(R.string.variant_final_precision_rare_title))
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingsContent.rareKeys.forEachIndexed { index, key ->
                        if (index > 0) HLine(Modifier.padding(start = 16.dp))
                        SwitchRow(
                            title = stringResource(SettingsLabels.toggleTitleRes(key)),
                            subtitle = stringResource(SettingsLabels.toggleSubRes(key)),
                            checked = tuning.flag(key),
                            onCheckedChange = { onIntent(SettingsIntent.ToggleSetting(key, it)) }
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.variant_final_tuner_title))
            TunerCard(tuning.tuner, tuning.incognito, onIntent)

            AppCard(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                onClick = { onIntent(SettingsIntent.RequestResetTuning) }
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_reset_tuning),
                        color = Color(p.warn), size = 14.5.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    AppText(
                        stringResource(R.string.variant_final_reset_tuning_sub),
                        color = Color(p.muted), size = 12.sp
                    )
                }
            }
        }
    }

    val editor = tuning.paramEditor
    if (editor != null) {
        val param = tuning.param(editor.key)
        if (param != null) {
            ParamEditorSheet(param, tuning, onIntent)
        }
    }
}

@Composable
private fun PrimaryParamCard(
    param: TuningParam,
    tuning: TuningUiState,
    titleRes: Int,
    onIntent: (SettingsIntent) -> Unit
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
                    SettingsFormat.paramValue(context, param, previewValue),
                    Color(p.accentSoft), Color(p.accentText)
                )
            }
            Spacer(Modifier.height(4.dp))
            AppText(
                stringResource(R.string.variant_final_param_range_default,
                    TuningModel.formatNumber(param.minValue, param.isInt()),
                    TuningModel.formatNumber(param.maxValue, param.isInt()),
                    TuningModel.formatNumber(param.step, param.isInt()),
                    SettingsFormat.paramValue(context, param, param.defaultValue)),
                color = Color(p.muted), size = 11.5.sp
            )
            ParamSlider(
                param = param,
                current = current,
                onPreview = { previewValue = it },
                onCommit = { value ->
                    if (TuningModel.differs(value, current, param.step)) {
                        onIntent(SettingsIntent.SetTuningValue(param.key, value))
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
                        onIntent(SettingsIntent.SetTuningValue(param.key, param.defaultValue))
                    }
                )
            }
        }
    }
}

@Composable
private fun ParamGroup(
    subgroup: String,
    params: List<TuningParam>,
    tuning: TuningUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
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
                    .clickable { onIntent(SettingsIntent.ToggleParamGroup(subgroup)) }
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
                            SettingsFormat.paramSubtitle(context, param)
                    } else SettingsFormat.paramSubtitle(context, param)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .clickable {
                                onIntent(SettingsIntent.OpenParamEditor(param.key))
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            AppText(
                                SettingsFormat.paramTitle(context, param),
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
                            SettingsFormat.paramValue(context, param, current),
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
private fun ParamSlider(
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

@Composable
private fun TunerCard(
    tuner: TunerStatus,
    incognito: Boolean,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            SwitchRow(
                title = stringResource(R.string.variant_final_tuner_enable),
                subtitle = stringResource(R.string.variant_final_tuner_enable_sub),
                checked = tuner.enabled,
                onCheckedChange = { onIntent(SettingsIntent.TunerEnabled(it)) }
            )
            HLine(Modifier.padding(start = 16.dp))
            Column(Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp)) {
                val delta = String.format(Locale.ROOT, "%+.3f", tuner.lastDeltaMilli / 1000.0)
                AppText(
                    stringResource(R.string.variant_final_tuner_status,
                        stringResource(if (tuner.enabled) R.string.variant_final_tuner_enabled_on
                        else R.string.variant_final_tuner_enabled_off),
                        tuner.windowSignals, tuner.totalSignals),
                    size = 12.5.sp, color = Color(p.ink)
                )
                Spacer(Modifier.height(2.dp))
                AppText(
                    stringResource(R.string.variant_final_tuner_counts,
                        tuner.acceptedCorrections, tuner.manualPicks, tuner.undos,
                        tuner.reverts, tuner.backspacesAfterCommit),
                    size = 11.5.sp, color = Color(p.muted)
                )
                AppText(
                    stringResource(R.string.variant_final_tuner_applies, tuner.applies, delta),
                    size = 11.5.sp, color = Color(p.muted)
                )
                if (incognito) {
                    AppText(
                        stringResource(R.string.variant_final_tuner_incognito),
                        size = 11.5.sp, color = Color(p.warn)
                    )
                }
                AppText(
                    stringResource(R.string.variant_final_tuner_apply_hint),
                    size = 11.5.sp, color = Color(p.muted)
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsButton(
                        text = stringResource(R.string.variant_final_tuner_apply),
                        style = AppButtonStyle.TONAL,
                        minHeight = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { onIntent(SettingsIntent.TunerApply) }
                    )
                    SettingsButton(
                        text = stringResource(R.string.variant_final_tuner_reset),
                        style = AppButtonStyle.OUTLINED,
                        minHeight = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { onIntent(SettingsIntent.TunerReset) }
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ParamEditorSheet(
    param: TuningParam,
    tuning: TuningUiState,
    onIntent: (SettingsIntent) -> Unit
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val current = tuning.value(param)
    var previewValue by remember(param.key) { mutableStateOf(current) }
    LaunchedEffect(current) { previewValue = current }
    BottomSheet(onDismiss = { onIntent(SettingsIntent.CloseParamEditor) }) {
        AppText(
            stringResource(R.string.variant_final_param_sheet_title),
            color = Color(p.accentText), size = 11.5.sp, weight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
        Spacer(Modifier.height(2.dp))
        AppText(SettingsFormat.paramTitle(context, param), size = 21.sp, weight = FontWeight.Bold)
        AppText(SettingsFormat.paramSubtitle(context, param), size = 12.sp,
            color = Color(p.muted), modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(14.dp))
        AppText(SettingsFormat.paramValue(context, param, previewValue),
            size = 30.sp, weight = FontWeight.Bold)
        ParamSlider(
            param = param,
            current = current,
            onPreview = { previewValue = it },
            onCommit = { value ->
                if (TuningModel.differs(value, current, param.step)) {
                    onIntent(SettingsIntent.SetTuningValue(param.key, value))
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
                    SettingsFormat.paramValue(context, param, param.defaultValue)) + "\n" +
                stringResource(R.string.variant_final_param_sheet_key, param.key),
            size = 12.sp, color = Color(p.muted), lineHeight = 16.sp
        )
        val descRes = SettingsLabels.paramGroupDescRes(param.subgroup)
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
                onIntent(SettingsIntent.SetTuningValue(param.key, param.defaultValue))
            }
        )
        SettingsButton(
            text = stringResource(R.string.variant_final_param_sheet_done),
            style = AppButtonStyle.PRIMARY,
            minHeight = 48.dp,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            onClick = { onIntent(SettingsIntent.CloseParamEditor) }
        )
        Spacer(Modifier.height(14.dp))
    }
}
