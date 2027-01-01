package ru.betterkb.mobile.settings.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.SettingsPalette
import ru.betterkb.mobile.theme.ThemeRoles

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
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily? = null
) {
    Text(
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
    Image(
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
        AppImage(
            resId, contentDescription, Modifier.size(22.dp),
            tint ?: Color(LocalPalette.current.muted)
        )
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
        modifier = Modifier.fillMaxWidth().height(64.dp)
            .padding(start = if (showBack) 6.dp else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconAction(
                R.drawable.variant_final_ic_back,
                stringResource(R.string.variant_final_back),
                tint = Color(p.ink),
                onClick = onBack
            )
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            AppText(
                title, size = 20.sp, weight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrEmpty()) {
                AppText(
                    subtitle, size = 12.sp, color = Color(p.muted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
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

@Composable
fun MutedPill(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(999.dp)).background(background)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text, color = foreground, size = 11.sp, weight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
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
    val fill = rememberColorFill(p.card, p.dark, seed)
    val accent = SettingsPalette.readableColor(fill, seed, p.ink, 4.5)
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(12.dp))
            .background(Color(fill)),
        contentAlignment = Alignment.Center
    ) {
        AppImage(iconRes, null, Modifier.size(size * 0.5f), Color(accent))
    }
}

@Composable
private fun rememberColorFill(card: Int, dark: Boolean, seed: Int): Int {
    return androidx.compose.runtime.remember(card, dark, seed) {
        ThemeRoles.blendColor(card, seed, if (dark) 0.22f else 0.14f)
    }
}
