package ru.betterkb.mobile.composepoc

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.ui.KeyboardSize

@Composable
internal fun ComposePocApp(holder: ComposePocStateHolder) {
    val state by holder.state.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        holder.recordFirstFrame()
        holder.syncNightMode(
            ThemeResolver.isNightMode(context.resources.configuration.uiMode),
        )
    }
    ComposePocTheme(colors = state.themeColors) {
        when {
            state.loading -> PocLoading()
            state.error -> PocError()
            else -> ComposePocScreen(holder = holder, state = state)
        }
    }
}

@Composable
private fun PocLoading() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.compose_poc_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun PocError() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.compose_poc_engine_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun ComposePocScreen(holder: ComposePocStateHolder, state: PocUiState) {
    var query by rememberSaveable { mutableStateOf("") }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val filtered by remember(state.categories) {
        derivedStateOf { PocFilter.filter(state.categories, query) }
    }
    val visibleRowCount = filtered.sumOf { it.rows.size }
    val totalRows = state.categories.sumOf { it.rows.size }
    val themeCount = state.themeOptions.count { it.key != "system" }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        holder.recordContentFrame()
    }
    LaunchedEffect(query) {
        delay(250)
        holder.logSearch(query.trim().length, visibleRowCount)
    }
    BackHandler(enabled = query.isNotEmpty() && !showThemeSheet && !showResetDialog) {
        query = ""
        focusManager.clearFocus()
    }

    fun showMessage(message: String?) {
        if (message.isNullOrBlank()) return
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(8.dp))
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .systemBarsPadding()
                .imePadding(),
        ) {
            PocHeader(
                totalRows = totalRows,
                themeCount = themeCount,
                onAllThemes = {
                    holder.logSheet(true)
                    showThemeSheet = true
                },
            )
            PocSearchField(
                query = query,
                onQueryChange = { query = it },
                onClear = { query = "" },
                onSearch = { focusManager.clearFocus() },
            )
            PocPreviewCard(state = state)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (query.isBlank()) {
                    item(key = "themes_header") {
                        PocSectionTitle(stringResource(R.string.compose_poc_themes_title))
                    }
                    item(key = "themes_cards") {
                        PocThemeCards(
                            options = state.themeOptions.take(6),
                            selectedKey = state.requestedTheme,
                            onSelect = { key -> showMessage(holder.setTheme(key)) },
                        )
                    }
                    item(key = "language_presets") {
                        PocLanguageAndPresets(
                            state = state,
                            onLanguage = { code -> holder.setLanguage(code) },
                            onPreset = { id -> showMessage(holder.applyPreset(id)) },
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(
                                R.string.compose_poc_no_results,
                                query.trim(),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                        )
                    }
                } else {
                    filtered.forEach { category ->
                        item(key = "cat_${category.id}") {
                            PocSectionTitle(category.title)
                        }
                        items(
                            items = category.rows,
                            key = { "${category.id}_${it.key}" },
                        ) { row ->
                            when (row.kind) {
                                PocRowKind.SLIDER_SOUND -> PocSoundSlider(
                                    row = row,
                                    value = state.soundVolume,
                                    onChange = holder::updateSoundVolume,
                                    onCommit = holder::commitSoundVolume,
                                )
                                PocRowKind.SLIDER_SIZE -> PocSizeSlider(
                                    row = row,
                                    index = state.keyboardSizeIndex,
                                    onChange = holder::updateKeyboardSizeIndex,
                                    onCommit = holder::commitKeyboardSize,
                                )
                                PocRowKind.RESET -> PocResetRow(
                                    onClick = { showResetDialog = true },
                                )
                                else -> PocSwitchRow(
                                    row = row,
                                    checked = isRowChecked(state, row),
                                    onCheckedChange = { checked ->
                                        showMessage(holder.setSwitch(row, checked))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.compose_poc_reset_title)) },
            text = { Text(stringResource(R.string.compose_poc_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        showMessage(holder.resetTuning())
                    },
                ) {
                    Text(stringResource(R.string.compose_poc_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.compose_poc_cancel))
                }
            },
        )
    }

    if (showThemeSheet) {
        PocThemeSheet(
            options = state.themeOptions,
            selectedKey = state.requestedTheme,
            onDismiss = {
                holder.logSheet(false)
                showThemeSheet = false
            },
            onSelect = { key ->
                showMessage(holder.setTheme(key))
                holder.logSheet(false)
                showThemeSheet = false
            },
        )
    }
}

@Composable
private fun PocHeader(totalRows: Int, themeCount: Int, onAllThemes: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.compose_poc_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(
                    R.string.compose_poc_stats,
                    totalRows,
                    themeCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAllThemes) {
            Text(
                text = stringResource(R.string.compose_poc_theme_all),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PocSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
) {
    val clearLabel = stringResource(R.string.compose_poc_search_clear)
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(text = stringResource(R.string.settings_search_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.semantics { contentDescription = clearLabel },
                ) {
                    Text(
                        text = "×",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

@Composable
private fun PocPreviewCard(state: PocUiState) {
    val colors = state.themeColors
    val textMeasurer = rememberTextMeasurer()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(colors.surface),
            contentColor = Color(colors.inkFg),
        ),
        border = BorderStroke(1.dp, Color(colors.outline).copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.compose_poc_preview_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(colors.inkFg),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = state.themeName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(colors.suggestionFg),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.candidates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.candidates.joinToString("   "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(colors.selectedFg),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
            ) {
                if (state.previewKeys.isEmpty()) {
                    Text(
                        text = stringResource(R.string.compose_poc_preview_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(colors.suggestionFg),
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawPreviewKeys(state, colors, textMeasurer)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPreviewKeys(
    state: PocUiState,
    colors: PocThemeColors,
    textMeasurer: TextMeasurer,
) {
    val layoutW = state.layoutWidth.takeIf { it > 0f } ?: 1000f
    val layoutH = state.layoutHeight.takeIf { it > 0f } ?: 480f
    val scale = minOf(size.width / layoutW, size.height / layoutH)
    val offsetX = (size.width - layoutW * scale) / 2f
    val offsetY = (size.height - layoutH * scale) / 2f
    val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
    val transparent = state.prefsFlags[PocKeys.TRANSPARENT_KEYS] == true
    val boxed = state.prefsFlags[PocKeys.BOXED_KEYS] == true
    for (key in state.previewKeys) {
        if (key.w <= 0f || key.h <= 0f) continue
        val left = offsetX + key.x * scale
        val top = offsetY + key.y * scale
        val keyW = key.w * scale
        val keyH = key.h * scale
        if (keyW < 2f || keyH < 2f) continue
        val background = when (key.kind) {
            5 -> colors.spaceBg
            1 -> colors.keyBg
            else -> colors.buttonBg
        }
        val foreground = when (key.kind) {
            5 -> colors.spaceFg
            1 -> colors.keyFg
            else -> colors.buttonFg
        }
        if (!transparent) {
            drawRoundRect(
                color = Color(background),
                topLeft = Offset(left, top),
                size = Size(keyW, keyH),
                cornerRadius = radius,
            )
        }
        if (boxed) {
            drawRoundRect(
                color = Color(colors.outline),
                topLeft = Offset(left, top),
                size = Size(keyW, keyH),
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        val label = key.label.orEmpty().ifBlank { key.hint.orEmpty() }
        if (label.isBlank()) continue
        val fontSize = (keyH * 0.38f).coerceAtLeast(5f).coerceAtMost(11.dp.toPx())
        if (keyW < fontSize || keyH < fontSize) continue
        val labelColor = if (transparent) Color(colors.inkFg) else Color(foreground)
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = labelColor,
                fontSize = fontSize.toSp(),
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                left + (keyW - measured.size.width) / 2f,
                top + (keyH - measured.size.height) / 2f,
            ),
        )
    }
}

@Composable
private fun PocSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun PocThemeCards(
    options: List<PocThemeOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items = options, key = { it.key }) { option ->
            PocThemeCard(
                option = option,
                selected = option.key == selectedKey,
                onClick = { onSelect(option.key) },
            )
        }
    }
}

@Composable
private fun PocThemeCard(option: PocThemeOption, selected: Boolean, onClick: () -> Unit) {
    val colors = option.colors
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(colors.outline).copy(alpha = 0.6f)
    }
    Column(
        modifier = Modifier
            .width(116.dp)
            .height(88.dp)
            .background(color = Color(colors.surface), shape = shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color(colors.keyBg), RoundedCornerShape(4.dp)),
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color(colors.actionBg), RoundedCornerShape(4.dp)),
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color(colors.surface), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(colors.outline), RoundedCornerShape(4.dp)),
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color(colors.keyFg), RoundedCornerShape(4.dp)),
            )
        }
        Text(
            text = option.name,
            style = MaterialTheme.typography.labelMedium,
            color = Color(colors.inkFg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Text(
                text = stringResource(R.string.compose_poc_theme_selected),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PocLanguageAndPresets(
    state: PocUiState,
    onLanguage: (String) -> Unit,
    onPreset: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.compose_poc_language_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.language == "ru",
                    onClick = { onLanguage("ru") },
                    label = { Text(stringResource(R.string.language_ru)) },
                )
                FilterChip(
                    selected = state.language == "en",
                    onClick = { onLanguage("en") },
                    label = { Text(stringResource(R.string.language_en)) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.compose_poc_presets_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (state.preset == null) {
                    Text(
                        text = stringResource(R.string.compose_poc_preset_custom),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.preset == TuningSettings.PRESET_STRICT,
                    onClick = { onPreset(TuningSettings.PRESET_STRICT) },
                    label = { Text(stringResource(R.string.tuning_preset_strict)) },
                )
                FilterChip(
                    selected = state.preset == TuningSettings.PRESET_BALANCED,
                    onClick = { onPreset(TuningSettings.PRESET_BALANCED) },
                    label = { Text(stringResource(R.string.tuning_preset_balanced)) },
                )
                FilterChip(
                    selected = state.preset == TuningSettings.PRESET_RELAXED,
                    onClick = { onPreset(TuningSettings.PRESET_RELAXED) },
                    label = { Text(stringResource(R.string.tuning_preset_relaxed)) },
                )
            }
        }
    }
}

@Composable
private fun PocSwitchRow(
    row: PocRow,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (row.summary.isNotBlank()) {
                Text(
                    text = row.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PocSoundSlider(
    row: PocRow,
    value: Int,
    onChange: (Int) -> Unit,
    onCommit: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (row.summary.isNotBlank()) {
                    Text(
                        text = row.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = "$value%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            steps = 9,
            onValueChangeFinished = onCommit,
        )
    }
}

@Composable
private fun PocSizeSlider(
    row: PocRow,
    index: Int,
    onChange: (Int) -> Unit,
    onCommit: () -> Unit,
) {
    val maxIndex = KeyboardSize.KEYS.size - 1
    val safeIndex = index.coerceIn(0, maxIndex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (row.summary.isNotBlank()) {
                    Text(
                        text = row.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = KeyboardSize.KEYS[safeIndex],
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = safeIndex.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..maxIndex.toFloat(),
            steps = (maxIndex - 1).coerceAtLeast(0),
            onValueChangeFinished = onCommit,
        )
    }
}

@Composable
private fun PocResetRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tuning_reset_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.tuning_reset_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painter = painterResource(id = R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocThemeSheet(
    options: List<PocThemeOption>,
    selectedKey: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.compose_poc_theme_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.compose_poc_theme_sheet_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                items(items = options, key = { it.key }) { option ->
                    val selected = option.key == selectedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option.key) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(
                                        Color(option.colors.surface),
                                        RoundedCornerShape(5.dp),
                                    )
                                    .border(
                                        1.dp,
                                        Color(option.colors.outline),
                                        RoundedCornerShape(5.dp),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(
                                        Color(option.colors.keyBg),
                                        RoundedCornerShape(5.dp),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(
                                        Color(option.colors.actionBg),
                                        RoundedCornerShape(5.dp),
                                    ),
                            )
                        }
                        Text(
                            text = option.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Text(
                                text = stringResource(R.string.compose_poc_theme_selected),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isRowChecked(state: PocUiState, row: PocRow): Boolean {
    return when (row.kind) {
        PocRowKind.ENGINE -> state.settings[row.key] == true
        PocRowKind.PREF -> state.prefsFlags[row.key] == true
        PocRowKind.INCOGNITO -> state.incognito
        PocRowKind.PHONETIC -> state.phonetic
        else -> false
    }
}
