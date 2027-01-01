package ru.betterkb.mobile.composepoc

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.ui.KeyboardSize

private val PocPreviewShape = RoundedCornerShape(18.dp)
private val PocThemeCardShape = RoundedCornerShape(14.dp)
private val PocPresetsShape = RoundedCornerShape(16.dp)
private val PocSearchShape = RoundedCornerShape(14.dp)

private data class PreviewRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val radius: Float,
    val color: Int,
    val stroke: Stroke?,
)

private data class PreviewLabel(
    val layout: TextLayoutResult,
    val x: Float,
    val y: Float,
)

private class PreviewRender(
    val rects: List<PreviewRect>,
    val labels: List<PreviewLabel>,
)

@Composable
internal fun ComposePocApp(holder: ComposePocStateHolder) {
    val context = LocalContext.current
    val theme = holder.themeState
    LaunchedEffect(Unit) {
        withFrameNanos { }
        holder.recordFirstFrame()
        holder.syncNightMode(
            ThemeResolver.isNightMode(context.resources.configuration.uiMode),
        )
    }
    ComposePocTheme(colors = theme.colors) {
        when {
            holder.loading -> PocLoading()
            holder.error -> PocError()
            else -> ComposePocScreen(holder = holder)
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
private fun ComposePocScreen(holder: ComposePocStateHolder) {
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(8.dp))
        },
    ) { padding ->
        PocBody(
            holder = holder,
            snackbarHostState = snackbarHostState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .systemBarsPadding()
                .imePadding(),
        )
    }
}

@Composable
private fun PocBody(
    holder: ComposePocStateHolder,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier,
) {
    val queryState = rememberSaveable { mutableStateOf("") }
    val showThemeSheet = rememberSaveable { mutableStateOf(false) }
    val showResetDialog = rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val query = queryState.value
    val showMessage = remember(scope, snackbarHostState) {
        { message: String? ->
            if (!message.isNullOrBlank()) {
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }
    val onAllThemes = remember(holder, showThemeSheet) {
        {
            holder.logSheet(true)
            showThemeSheet.value = true
        }
    }
    val onThemeSelect = remember(holder, showMessage) {
        { key: String -> showMessage(holder.setTheme(key)) }
    }
    val onSwitch = remember(holder, showMessage) {
        { row: PocRow, checked: Boolean -> showMessage(holder.setSwitch(row, checked)) }
    }
    val onLanguage = remember(holder) {
        { code: String -> holder.selectLanguage(code) }
    }
    val onPreset = remember(holder, showMessage) {
        { id: String -> showMessage(holder.applyPreset(id)) }
    }
    val onReset = remember(holder, showMessage) {
        { showMessage(holder.resetTuning()) }
    }
    val onOpenReset = remember(showResetDialog) {
        { showResetDialog.value = true }
    }
    val onQueryChange = remember(queryState) {
        { value: String -> queryState.value = value }
    }
    val onClearQuery = remember(queryState, focusManager) {
        {
            queryState.value = ""
            focusManager.clearFocus()
        }
    }
    val onSearch = remember(focusManager) {
        { focusManager.clearFocus() }
    }
    val entries: List<PocListEntry> by remember(holder) {
        derivedStateOf {
            PocFilter.buildEntries(PocFilter.filter(holder.categories, queryState.value))
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        holder.recordContentFrame()
    }
    LaunchedEffect(query) {
        delay(250)
        val matches = PocFilter.filter(holder.categories, query).sumOf { it.rows.size }
        holder.logSearch(query.trim().length, matches)
    }
    BackHandler(enabled = query.isNotEmpty() && !showThemeSheet.value && !showResetDialog.value) {
        queryState.value = ""
        focusManager.clearFocus()
    }

    Column(modifier = modifier) {
        PocHeader(holder = holder, onAllThemes = onAllThemes)
        PocSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onClear = onClearQuery,
            onSearch = onSearch,
        )
        PocPreviewCard(holder = holder)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (query.isBlank()) {
                item(key = "themes_header", contentType = PocContentTypes.HEADER) {
                    PocSectionTitle(stringResource(R.string.compose_poc_themes_title))
                }
                item(key = "themes_cards", contentType = PocContentTypes.THEME_CARDS) {
                    PocThemeCards(holder = holder, onSelect = onThemeSelect)
                }
                item(key = "language_presets", contentType = PocContentTypes.PRESETS) {
                    PocLanguageAndPresets(
                        holder = holder,
                        onLanguage = onLanguage,
                        onPreset = onPreset,
                    )
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty", contentType = PocContentTypes.EMPTY) {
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
                items(
                    items = entries,
                    key = { it.key },
                    contentType = { it.contentType },
                ) { entry ->
                    when (entry) {
                        is PocListEntry.Header -> PocSectionTitle(entry.title)
                        is PocListEntry.Switch -> PocSwitchRow(
                            holder = holder,
                            row = entry.row,
                            onToggle = onSwitch,
                        )
                        is PocListEntry.SoundSlider -> PocSoundSlider(
                            holder = holder,
                            row = entry.row,
                        )
                        is PocListEntry.SizeSlider -> PocSizeSlider(
                            holder = holder,
                            row = entry.row,
                        )
                        is PocListEntry.Reset -> PocResetRow(onClick = onOpenReset)
                    }
                }
            }
        }
    }

    if (showResetDialog.value) {
        AlertDialog(
            onDismissRequest = { showResetDialog.value = false },
            title = { Text(stringResource(R.string.compose_poc_reset_title)) },
            text = { Text(stringResource(R.string.compose_poc_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog.value = false
                        onReset()
                    },
                ) {
                    Text(stringResource(R.string.compose_poc_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog.value = false }) {
                    Text(stringResource(R.string.compose_poc_cancel))
                }
            },
        )
    }

    if (showThemeSheet.value) {
        val onSheetDismiss = remember(holder, showThemeSheet) {
            {
                holder.logSheet(false)
                showThemeSheet.value = false
            }
        }
        val onSheetSelect = remember(holder, showThemeSheet, onThemeSelect) {
            { key: String ->
                onThemeSelect(key)
                holder.logSheet(false)
                showThemeSheet.value = false
            }
        }
        PocThemeSheet(
            holder = holder,
            onDismiss = onSheetDismiss,
            onSelect = onSheetSelect,
        )
    }
}

@Composable
private fun PocHeader(holder: ComposePocStateHolder, onAllThemes: () -> Unit) {
    val themeState = holder.themeState
    val totalRows = remember(holder) { holder.categories.sumOf { it.rows.size } }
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
                    themeState.themeCount,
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
    val keyboardOptions = remember { KeyboardOptions(imeAction = ImeAction.Search) }
    val keyboardActions = remember(onSearch) {
        KeyboardActions(onSearch = { onSearch() })
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(text = stringResource(R.string.settings_search_hint)) },
        singleLine = true,
        shape = PocSearchShape,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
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
private fun PocPreviewCard(holder: ComposePocStateHolder) {
    val preview = holder.previewState
    val colors = preview.colors
    val transparent = holder.flag(PocKeys.TRANSPARENT_KEYS)
    val boxed = holder.flag(PocKeys.BOXED_KEYS)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(Color(colors.surface), PocPreviewShape)
            .border(1.dp, Color(colors.outline).copy(alpha = 0.55f), PocPreviewShape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.compose_poc_preview_title),
                style = MaterialTheme.typography.labelLarge,
                color = Color(colors.inkFg),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = preview.themeName,
                style = MaterialTheme.typography.labelMedium,
                color = Color(colors.suggestionFg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (preview.candidates.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = preview.candidates.joinToString("   "),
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
            if (preview.keys.isEmpty()) {
                Text(
                    text = stringResource(R.string.compose_poc_preview_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(colors.suggestionFg),
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val width = size.width.coerceAtLeast(1f)
                            val height = size.height.coerceAtLeast(1f)
                            val bitmap = ImageBitmap(
                                width = width.toInt().coerceAtLeast(1),
                                height = height.toInt().coerceAtLeast(1),
                            )
                            val render = buildPreviewRender(
                                preview = preview,
                                transparent = transparent,
                                boxed = boxed,
                                textMeasurer = textMeasurer,
                                density = density,
                                width = width,
                                height = height,
                            )
                            CanvasDrawScope().draw(
                                density = density,
                                layoutDirection = layoutDirection,
                                canvas = androidx.compose.ui.graphics.Canvas(bitmap),
                                size = Size(width, height),
                            ) {
                                drawPreviewRender(render)
                            }
                            onDrawBehind { drawImage(bitmap) }
                        },
                )
            }
        }
    }
}

private fun buildPreviewRender(
    preview: PocPreviewState,
    transparent: Boolean,
    boxed: Boolean,
    textMeasurer: TextMeasurer,
    density: Density,
    width: Float,
    height: Float,
): PreviewRender {
    val colors = preview.colors
    val maxKeyX = preview.keys.maxOfOrNull { it.x + it.w } ?: 0f
    val maxKeyY = preview.keys.maxOfOrNull { it.y + it.h } ?: 0f
    val layoutW = maxOf(preview.layoutWidth.takeIf { it > 0f } ?: 1000f, maxKeyX)
    val layoutH = maxOf(preview.layoutHeight.takeIf { it > 0f } ?: 480f, maxKeyY)
    val scale = minOf(width / layoutW, height / layoutH)
    val offsetX = (width - layoutW * scale) / 2f
    val offsetY = (height - layoutH * scale) / 2f
    val radiusPx = with(density) { 5.dp.toPx() }
    val boxedStroke = with(density) {
        Stroke(width = 1.dp.toPx())
    }
    val maxFontPx = with(density) { 11.dp.toPx() }
    val rects = ArrayList<PreviewRect>(preview.keys.size * 2)
    val labels = ArrayList<PreviewLabel>(preview.keys.size)
    for (key in preview.keys) {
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
            rects.add(
                PreviewRect(
                    left = left,
                    top = top,
                    width = keyW,
                    height = keyH,
                    radius = radiusPx,
                    color = background,
                    stroke = null,
                ),
            )
        }
        if (boxed) {
            rects.add(
                PreviewRect(
                    left = left,
                    top = top,
                    width = keyW,
                    height = keyH,
                    radius = radiusPx,
                    color = colors.outline,
                    stroke = boxedStroke,
                ),
            )
        }
        val label = key.label.ifBlank { key.hint }
        if (label.isBlank()) continue
        val fontSizePx = (keyH * 0.38f).coerceAtLeast(5f).coerceAtMost(maxFontPx)
        if (keyW < fontSizePx || keyH < fontSizePx) continue
        val labelColor = Color(if (transparent) colors.inkFg else foreground)
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = labelColor,
                fontSize = with(density) { fontSizePx.toSp() },
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
        )
        labels.add(
            PreviewLabel(
                layout = measured,
                x = left + (keyW - measured.size.width) / 2f,
                y = top + (keyH - measured.size.height) / 2f,
            ),
        )
    }
    return PreviewRender(rects = rects, labels = labels)
}

private fun DrawScope.drawPreviewRender(render: PreviewRender) {
    drawPreviewRects(render.rects)
    for (label in render.labels) {
        drawText(
            textLayoutResult = label.layout,
            topLeft = Offset(label.x, label.y),
        )
    }
}

private fun DrawScope.drawPreviewRects(rects: List<PreviewRect>) {
    for (rect in rects) {
        val topLeft = Offset(rect.left, rect.top)
        val size = Size(rect.width, rect.height)
        val cornerRadius = CornerRadius(rect.radius, rect.radius)
        drawRoundRect(
            color = Color(rect.color),
            topLeft = topLeft,
            size = size,
            cornerRadius = cornerRadius,
            style = rect.stroke ?: Fill,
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
private fun PocSwatchStrip(
    colors: PocThemeColors,
    includeKeyFg: Boolean,
    modifier: Modifier,
) {
    val swatches = remember(colors, includeKeyFg) {
        if (includeKeyFg) {
            intArrayOf(colors.keyBg, colors.actionBg, colors.surface, colors.keyFg)
        } else {
            intArrayOf(colors.surface, colors.keyBg, colors.actionBg)
        }
    }
    Spacer(
        modifier = modifier.drawWithCache {
            val count = swatches.size
            val gap = 4.dp.toPx()
            val cell = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val radius = 4.dp.toPx()
            val outlineStroke = Stroke(width = 1.dp.toPx())
            val rects = ArrayList<PreviewRect>(count + 1)
            for (index in 0 until count) {
                val left = index * (cell + gap)
                rects.add(
                    PreviewRect(
                        left = left,
                        top = 0f,
                        width = cell,
                        height = size.height,
                        radius = radius,
                        color = swatches[index],
                        stroke = null,
                    ),
                )
                if (swatches[index] == colors.surface) {
                    rects.add(
                        PreviewRect(
                            left = left,
                            top = 0f,
                            width = cell,
                            height = size.height,
                            radius = radius,
                            color = colors.outline,
                            stroke = outlineStroke,
                        ),
                    )
                }
            }
            onDrawBehind { drawPreviewRects(rects) }
        },
    )
}

@Composable
private fun PocThemeCards(holder: ComposePocStateHolder, onSelect: (String) -> Unit) {
    val themeState = holder.themeState
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (option in themeState.quickOptions) {
            PocThemeCard(
                option = option,
                selected = option.key == themeState.requestedTheme,
                onClick = onSelect,
            )
        }
    }
}

@Composable
private fun PocThemeCard(
    option: PocThemeOption,
    selected: Boolean,
    onClick: (String) -> Unit,
) {
    val colors = option.colors
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(colors.outline).copy(alpha = 0.6f)
    }
    Column(
        modifier = Modifier
            .width(116.dp)
            .height(88.dp)
            .background(color = Color(colors.surface), shape = PocThemeCardShape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = PocThemeCardShape,
            )
            .clickable { onClick(option.key) }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PocSwatchStrip(
            colors = colors,
            includeKeyFg = true,
            modifier = Modifier
                .width(86.dp)
                .height(18.dp),
        )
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
    holder: ComposePocStateHolder,
    onLanguage: (String) -> Unit,
    onPreset: (String) -> Unit,
) {
    val language = holder.language
    val preset = holder.preset
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, PocPresetsShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.compose_poc_language_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PocChip(
                label = stringResource(R.string.language_ru),
                selected = language == "ru",
                onClick = { onLanguage("ru") },
            )
            PocChip(
                label = stringResource(R.string.language_en),
                selected = language == "en",
                onClick = { onLanguage("en") },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.compose_poc_presets_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (preset == null) {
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
            PocChip(
                label = stringResource(R.string.tuning_preset_strict),
                selected = preset == TuningSettings.PRESET_STRICT,
                onClick = { onPreset(TuningSettings.PRESET_STRICT) },
            )
            PocChip(
                label = stringResource(R.string.tuning_preset_balanced),
                selected = preset == TuningSettings.PRESET_BALANCED,
                onClick = { onPreset(TuningSettings.PRESET_BALANCED) },
            )
            PocChip(
                label = stringResource(R.string.tuning_preset_relaxed),
                selected = preset == TuningSettings.PRESET_RELAXED,
                onClick = { onPreset(TuningSettings.PRESET_RELAXED) },
            )
        }
    }
}

@Composable
private fun PocChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val content = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val decoration = if (selected) {
        Modifier.background(MaterialTheme.colorScheme.secondaryContainer, shape)
    } else {
        Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), shape)
    }
    Box(
        modifier = Modifier
            .height(32.dp)
            .then(decoration)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun PocSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val checkedTrack = MaterialTheme.colorScheme.primary
    val checkedThumb = MaterialTheme.colorScheme.onPrimary
    val uncheckedTrack = MaterialTheme.colorScheme.surfaceVariant
    val uncheckedOutline = MaterialTheme.colorScheme.outline
    val uncheckedThumb = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = Modifier
            .size(width = 52.dp, height = 32.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        val corner = size.height / 2f
        if (checked) {
            drawRoundRect(color = checkedTrack, cornerRadius = CornerRadius(corner, corner))
            drawCircle(
                color = checkedThumb,
                radius = size.height * 0.34f,
                center = Offset(size.width - size.height * 0.5f, size.height * 0.5f),
            )
        } else {
            drawRoundRect(color = uncheckedTrack, cornerRadius = CornerRadius(corner, corner))
            drawRoundRect(
                color = uncheckedOutline,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = uncheckedThumb,
                radius = size.height * 0.22f,
                center = Offset(size.height * 0.5f, size.height * 0.5f),
            )
        }
    }
}

@Composable
private fun PocSwitchRow(
    holder: ComposePocStateHolder,
    row: PocRow,
    onToggle: (PocRow, Boolean) -> Unit,
) {
    val checked = holder.checked(row)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(row, !checked) }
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
        PocSwitch(
            checked = checked,
            onCheckedChange = { onToggle(row, it) },
        )
    }
}

@Composable
private fun PocSoundSlider(holder: ComposePocStateHolder, row: PocRow) {
    val value = holder.soundVolume
    val onChange = remember(holder) {
        { next: Float -> holder.updateSoundVolume(next.toInt()) }
    }
    val onCommit = remember(holder) {
        { holder.commitSoundVolume() }
    }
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
            onValueChange = onChange,
            valueRange = 0f..100f,
            steps = 9,
            onValueChangeFinished = onCommit,
        )
    }
}

@Composable
private fun PocSizeSlider(holder: ComposePocStateHolder, row: PocRow) {
    val maxIndex = KeyboardSize.KEYS.size - 1
    val safeIndex = holder.keyboardSizeIndex.coerceIn(0, maxIndex)
    val onChange = remember(holder, maxIndex) {
        { next: Float -> holder.updateKeyboardSizeIndex(next.toInt()) }
    }
    val onCommit = remember(holder) {
        { holder.commitKeyboardSize() }
    }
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
            onValueChange = onChange,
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
    holder: ComposePocStateHolder,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val themeState = holder.themeState
    val options = themeState.options
    val selectedKey = themeState.requestedTheme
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
                        PocSwatchStrip(
                            colors = option.colors,
                            includeKeyFg = false,
                            modifier = Modifier
                                .width(66.dp)
                                .height(20.dp),
                        )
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
