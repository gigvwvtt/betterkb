package ru.betterkb.mobile.settings.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.SearchModel
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppCard
import ru.betterkb.mobile.settings.core.ui.AppImage
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalAppFont
import ru.betterkb.mobile.settings.core.ui.LocalPalette

@Composable
fun SearchResults(
    results: List<SearchModel.Entry>,
    query: String,
    onNavigate: (SettingsScreen, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val scroll = rememberScrollState()
    Column(
        modifier.verticalScroll(scroll)
            .padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 28.dp)
    ) {
        AppText(
            stringResource(R.string.variant_final_search_found, results.size),
            size = 14.sp, weight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        if (results.isEmpty()) {
            AppCard(background = Color(p.cardSoft), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    AppText(
                        stringResource(R.string.variant_final_search_empty_title),
                        size = 16.sp, weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        stringResource(R.string.variant_final_search_empty_body),
                        size = 13.sp, color = Color(p.muted)
                    )
                }
            }
        } else {
            AppCard {
                Column(Modifier.padding(vertical = 4.dp)) {
                    val shown = remember(results) { results.take(24) }
                    shown.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Box(
                                Modifier.fillMaxWidth().padding(start = 16.dp)
                                    .height(1.dp).background(Color(p.line))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                .clickable { onNavigate(entry.screen, entry.anchor) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                HighlightedText(
                                    entry.title, query,
                                    Color(p.ink), Color(p.accentText),
                                    14.5.sp, FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(2.dp))
                                AppText(
                                    entry.subtitle, size = 12.sp,
                                    color = Color(p.muted), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AppImage(
                                R.drawable.variant_final_ic_chevron, null,
                                Modifier.size(20.dp), Color(p.muted)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightedText(
    text: String,
    query: String,
    base: Color,
    accent: Color,
    size: TextUnit,
    weight: FontWeight
) {
    val annotated = remember(text, query, base, accent) {
        buildAnnotatedString {
            val range = SearchModel.range(text, query)
            if (range == null) {
                append(text)
            } else {
                append(text.substring(0, range[0]))
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                    append(text.substring(range[0], range[1]))
                }
                append(text.substring(range[1]))
            }
        }
    }
    Text(
        text = annotated,
        color = base,
        fontSize = size,
        fontWeight = weight,
        fontFamily = LocalAppFont.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
