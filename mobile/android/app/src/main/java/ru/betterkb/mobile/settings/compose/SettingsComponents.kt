package ru.betterkb.mobile.settings.compose

import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import ru.betterkb.mobile.R
import ru.betterkb.mobile.theme.ThemeRoles
import ru.betterkb.mobile.ui.KeyboardView
import kotlin.math.max

@Composable
fun AppText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    size: TextUnit = 14.sp,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily? = null
) {
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier,
        color = color ?: Color(LocalPalette.current.ink),
        fontSize = size,
        fontWeight = weight,
        fontFamily = fontFamily ?: LocalAppFont.current,
        lineHeight = lineHeight,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        letterSpacing = letterSpacing
    )
}

@Composable
fun AppImage(
    resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    androidx.compose.foundation.Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = tint?.let { ColorFilter.tint(it) }
    )
}

@Composable
fun IconAction(
    resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppImage(resId, contentDescription, Modifier.size(22.dp), tint ?: Color(LocalPalette.current.muted))
    }
}

@Composable
fun SettingsTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = true,
    onBack: () -> Unit = {}
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = if (showBack) 6.dp else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconAction(
                R.drawable.variant_final_ic_back,
                androidx.compose.ui.res.stringResource(R.string.variant_final_back),
                tint = Color(p.ink),
                onClick = onBack
            )
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            AppText(title, size = 20.sp, weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                AppText(subtitle, size = 12.sp,
                    color = Color(p.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun SettingsScaffold(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = true,
    onBack: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(title, subtitle, showBack, onBack)
        content()
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    background: Color = Color(LocalPalette.current.card),
    borderColor: Color = Color(LocalPalette.current.line),
    borderWidth: Dp = 1.dp,
    radius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    var m = modifier.clip(shape).background(background)
    if (borderWidth > 0.dp) m = m.border(borderWidth, borderColor, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(modifier = m, content = content)
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    AppText(
        title,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp),
        color = Color(LocalPalette.current.muted),
        size = 12.sp,
        weight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp
    )
}

@Composable
fun HLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Color(LocalPalette.current.line)))
}

enum class AppButtonStyle { PRIMARY, TONAL, OUTLINED, TEXT, DANGER }

@Composable
fun SettingsButton(
    text: String,
    style: AppButtonStyle = AppButtonStyle.PRIMARY,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconRes: Int? = null,
    minHeight: Dp = 46.dp
) {
    val p = LocalPalette.current
    val container = when (style) {
        AppButtonStyle.PRIMARY -> Color(p.accent)
        AppButtonStyle.TONAL -> Color(p.accentSoft)
        AppButtonStyle.DANGER -> Color(p.warn)
        else -> Color.Transparent
    }
    val contentColor = when (style) {
        AppButtonStyle.PRIMARY -> Color(p.onAccent)
        AppButtonStyle.TONAL -> Color(p.accentText)
        AppButtonStyle.DANGER -> Color(p.card)
        AppButtonStyle.OUTLINED -> Color(p.ink)
        AppButtonStyle.TEXT -> Color(p.ink)
    }
    val shape = RoundedCornerShape(14.dp)
    val m = modifier.heightIn(min = minHeight)
    val contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    val content: @Composable RowScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (iconRes != null) {
                AppImage(iconRes, null, Modifier.size(16.dp), contentColor)
                Spacer(Modifier.width(6.dp))
            }
            AppText(text, color = contentColor, size = 13.sp, weight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    when (style) {
        AppButtonStyle.TEXT -> TextButton(
            onClick = onClick, modifier = m, enabled = enabled,
            contentPadding = contentPadding, content = content
        )
        AppButtonStyle.OUTLINED -> OutlinedButton(
            onClick = onClick, modifier = m, enabled = enabled, shape = shape,
            border = BorderStroke(1.dp, Color(p.lineStrong)),
            contentPadding = contentPadding,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
            content = content
        )
        else -> Button(
            onClick = onClick, modifier = m, enabled = enabled, shape = shape,
            contentPadding = contentPadding,
            colors = ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = contentColor,
                disabledContainerColor = Color(p.cardSoft),
                disabledContentColor = Color(p.faint)
            ),
            content = content
        )
    }
}

@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val p = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(p.switchThumbOn),
            checkedTrackColor = Color(p.accent),
            checkedBorderColor = Color(p.accent),
            uncheckedThumbColor = Color(p.switchThumbOff),
            uncheckedTrackColor = Color(p.switchTrackOff),
            uncheckedBorderColor = Color(p.lineStrong),
            disabledCheckedThumbColor = Color(p.onAccent),
            disabledCheckedTrackColor = Color(p.line),
            disabledUncheckedThumbColor = Color(p.faint),
            disabledUncheckedTrackColor = Color(p.cardSoft),
            disabledUncheckedBorderColor = Color(p.line)
        )
    )
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            AppText(title, size = 14.5.sp, weight = FontWeight.SemiBold,
                color = if (enabled) Color(p.ink) else Color(p.faint))
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                AppText(subtitle, size = 12.sp, color = Color(p.muted), lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        AppSwitch(checked, onCheckedChange, enabled)
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(p.cardSoft))
            .border(1.dp, Color(p.line), RoundedCornerShape(14.dp))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(11.dp)
            var m = Modifier.weight(1f).fillMaxHeight().clip(shape)
            if (selected) {
                m = m.background(Color(p.card)).border(1.dp, Color(p.accent), shape)
            }
            Box(
                modifier = m.clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    label,
                    modifier = Modifier.padding(horizontal = 2.dp),
                    color = if (selected) Color(p.ink) else Color(p.muted),
                    size = 11.5.sp,
                    weight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun TextFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIconRes: Int? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textSize: TextUnit = 14.sp,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null
) {
    val p = LocalPalette.current
    val font = LocalAppFont.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .background(Color(p.input))
            .border(1.dp, Color(p.line), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIconRes != null) {
            AppImage(leadingIconRes, null, Modifier.size(18.dp), Color(p.muted))
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.weight(1f).padding(vertical = 11.dp)) {
            if (value.isEmpty()) {
                AppText(placeholder, color = Color(p.muted), size = textSize, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = (if (focusRequester != null) Modifier.fillMaxWidth().then(
                    Modifier.focusRequester(focusRequester)) else Modifier.fillMaxWidth()),
                enabled = enabled,
                singleLine = singleLine,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Color(p.ink),
                    fontSize = textSize,
                    fontFamily = font
                ),
                cursorBrush = SolidColor(Color(p.accent)),
                visualTransformation = visualTransformation,
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onSearch = { onImeAction() },
                    onDone = { onImeAction() },
                    onGo = { onImeAction() }
                )
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(6.dp))
            trailingContent()
        }
    }
}

@Composable
fun CircleIconTile(
    iconRes: Int,
    seed: Int,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val p = LocalPalette.current
    val fill = ThemeRoles.blendColor(p.card, seed, if (p.dark) 0.22f else 0.14f)
    val accent = SettingsPalette.readableColor(fill, seed, p.ink, 4.5)
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(12.dp)).background(Color(fill)),
        contentAlignment = Alignment.Center
    ) {
        AppImage(iconRes, null, Modifier.size(size * 0.5f), Color(accent))
    }
}

@Composable
fun MiniKeyboard(theme: ThemeSpec, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark)
        val surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark)
        val keyBg = ThemeRoles.resolvedFill(theme.keyBg, surface,
            ThemeRoles.keycapFallback(surface, theme.keyFg, dark))
        val buttonBg = ThemeRoles.resolvedFill(theme.buttonBg, surface,
            ThemeRoles.buttonFallback(surface, theme.keyFg, dark))
        val spaceBg = ThemeRoles.resolvedFill(theme.spaceBg, surface,
            ThemeRoles.spaceFallback(surface, theme.keyFg, dark))
        val actionBg = ThemeRoles.resolvedFill(theme.actionBg, surface,
            ThemeRoles.keycapFallback(surface, theme.keyFg, dark))
        val radius = 16.dp.toPx()
        drawRoundRect(
            color = Color(surface),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(radius, radius)
        )
        if (theme.bg2 != theme.bg1 && theme.bg2 != 0) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(theme.bg1), Color(theme.bg2)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(radius, radius)
            )
        }
        val padX = 9.dp.toPx()
        val padTop = 8.dp.toPx()
        val padBottom = 9.dp.toPx()
        val gap = 2.4.dp.toPx()
        val rowGap = 2.6.dp.toPx()
        val rows = 4
        val usableH = size.height - padTop - padBottom - rowGap * (rows - 1)
        val rowH = max(4.dp.toPx(), usableH / rows)
        val usableW = size.width - padX * 2f
        val keyRadius = minOf(5.dp.toPx(), rowH * 0.28f)
        for (row in 0 until rows) {
            val top = padTop + row * (rowH + rowGap)
            when (row) {
                0 -> drawKeys(padX, top, usableW, rowH, gap, keyRadius, 10, keyBg)
                1 -> drawKeys(padX + 7.dp.toPx(), top, usableW - 14.dp.toPx(),
                    rowH, gap, keyRadius, 9, keyBg)
                2 -> drawWeighted(padX, top, usableW, rowH, gap, keyRadius,
                    floatArrayOf(1.25f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1.25f),
                    intArrayOf(buttonBg, keyBg, keyBg, keyBg, keyBg, keyBg, keyBg, keyBg, buttonBg))
                else -> drawWeighted(padX, top, usableW, rowH, gap, keyRadius,
                    floatArrayOf(1.25f, 1f, 4.2f, 1.25f),
                    intArrayOf(buttonBg, buttonBg, spaceBg, actionBg))
            }
        }
    }
}

private fun DrawScope.drawKeys(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    gap: Float,
    radius: Float,
    count: Int,
    color: Int
) {
    val keyW = (width - gap * (count - 1)) / count
    for (i in 0 until count) {
        val x = left + i * (keyW + gap)
        drawRoundRect(
            color = Color(color),
            topLeft = Offset(x, top),
            size = Size(keyW, height),
            cornerRadius = CornerRadius(radius, radius)
        )
    }
}

private fun DrawScope.drawWeighted(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    gap: Float,
    radius: Float,
    weights: FloatArray,
    colors: IntArray
) {
    var total = 0f
    for (w in weights) total += w
    val usable = width - gap * (weights.size - 1)
    var x = left
    for (i in weights.indices) {
        val keyW = usable * (weights[i] / total)
        drawRoundRect(
            color = Color(colors[i]),
            topLeft = Offset(x, top),
            size = Size(keyW, height),
            cornerRadius = CornerRadius(radius, radius)
        )
        x += keyW + gap
    }
}

/** Live keyboard preview rendered through the existing Java KeyboardView. */
@Composable
fun LiveKeyboardPreview(
    state: SettingsUiState,
    modifier: Modifier = Modifier,
    onTextChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val themeKey = state.engineTheme.key
    val appearance = state.appearance
    val latestCallback = rememberUpdatedState(onTextChanged)
    val keyboard = remember(themeKey) {
        KeyboardView(context).apply {
            setListener(object : KeyboardView.Listener {
                override fun onTextChanged(text: String) {
                    latestCallback.value(text)
                }
            })
        }
    }
    DisposableEffect(keyboard) {
        keyboard.start()
        onDispose { keyboard.release() }
    }
    var heightPx by remember(themeKey) { mutableIntStateOf(0) }
    var lastBoxed by remember(keyboard) { mutableStateOf<Boolean?>(null) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth
        else with(density) { 320.dp.roundToPx() }
        LaunchedEffect(keyboard, widthPx, appearance.size, appearance.textSize,
            appearance.font, appearance.transparent, appearance.boxed,
            appearance.keyHints, appearance.spaceLabel, appearance.iconStyle) {
            keyboard.setKeyboardSize(appearance.size)
            keyboard.setKeyTextSize(appearance.textSize)
            keyboard.setTransparentKeys(appearance.transparent)
            keyboard.setKeyHintsEnabled(appearance.keyHints)
            keyboard.setSpaceLabelMode(appearance.spaceLabel)
            keyboard.reloadAppearance()
            if (lastBoxed != appearance.boxed) {
                lastBoxed = appearance.boxed
                keyboard.reloadFromState()
            }
            if (widthPx > 0) {
                keyboard.measure(
                    View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                val minH = with(density) { 88.dp.roundToPx() }
                val target = max(minH, keyboard.measuredHeight)
                if (target != heightPx) heightPx = target
            }
        }
        val heightDp = with(density) {
            if (heightPx > 0) heightPx.toDp() else 160.dp
        }
        AndroidView(
            factory = { keyboard },
            modifier = Modifier.fillMaxWidth().height(heightDp)
        )
    }
}

@Composable
fun BottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color(0x88000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(top = 36.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(p.card))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .navigationBarsPadding()
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp)
                        .width(38.dp).height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(p.lineStrong))
                )
                content()
            }
        }
    }
}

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
                    androidx.compose.ui.res.stringResource(R.string.variant_final_loading),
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
                    androidx.compose.ui.res.stringResource(R.string.variant_final_profile_switching),
                    size = 14.sp,
                    color = Color(palette.ink),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val p = LocalPalette.current
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = Color(p.accent),
            activeTrackColor = Color(p.accent),
            inactiveTrackColor = Color(p.line),
            activeTickColor = Color(p.onAccent),
            inactiveTickColor = Color(p.faint),
            disabledThumbColor = Color(p.faint),
            disabledActiveTrackColor = Color(p.line),
            disabledInactiveTrackColor = Color(p.cardSoft)
        )
    )
}

@Composable
fun HorizontalScrollRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun MutedPill(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(999.dp)).background(background)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(text, color = foreground, size = 11.sp, weight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
