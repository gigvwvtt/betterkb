package ru.betterkb.mobile.settings.dictionary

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.SearchModel
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.HLine
import ru.betterkb.mobile.settings.core.ui.LocalAppFont
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton

@Composable
fun DictionaryEmpty(
    query: String,
    tab: Int,
    onSubmit: () -> Unit
) {
    val p = LocalPalette.current
    val emptyRes = when (tab) {
        1 -> R.string.variant_final_dict_empty_blocked
        2 -> R.string.variant_final_dict_empty_learned
        else -> R.string.variant_final_dict_empty_user
    }
    val text = if (query.isEmpty()) stringResource(emptyRes)
    else stringResource(R.string.variant_final_dict_empty_filtered)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppText(
            text, color = Color(p.muted), size = 13.sp,
            textAlign = TextAlign.Center, lineHeight = 17.sp
        )
        if (query.isNotEmpty() && tab != 1) {
            Spacer(Modifier.height(10.dp))
            SettingsButton(
                text = stringResource(
                    R.string.variant_final_dict_empty_filtered_action, query),
                style = AppButtonStyle.TONAL,
                minHeight = 42.dp,
                onClick = onSubmit
            )
        }
    }
}

@Composable
fun DictionaryRow(
    word: String,
    query: String,
    tab: Int,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onForget: (String) -> Unit
) {
    val p = LocalPalette.current
    val subRes = when (tab) {
        1 -> R.string.variant_final_dict_row_blocked
        2 -> R.string.variant_final_dict_row_learned
        else -> R.string.variant_final_dict_row_own
    }
    Column(Modifier.fillMaxWidth().height(65.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .padding(start = 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                val annotated = remember(word, query, p.ink, p.accentText) {
                    buildAnnotatedString {
                        val range = SearchModel.range(word, query)
                        if (range == null) {
                            append(word)
                        } else {
                            append(word.substring(0, range[0]))
                            withStyle(SpanStyle(
                                color = Color(p.accentText),
                                fontWeight = FontWeight.Bold
                            )) {
                                append(word.substring(range[0], range[1]))
                            }
                            append(word.substring(range[1]))
                        }
                    }
                }
                Text(
                    text = annotated,
                    color = Color(p.ink),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                AppText(
                    stringResource(subRes),
                    size = 11.5.sp, color = Color(p.muted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (tab == 1) {
                DictAction(
                    stringResource(R.string.variant_final_dict_action_unblock),
                    Color(p.ink)
                ) { onUnblock(word) }
            } else {
                DictAction(
                    stringResource(R.string.variant_final_dict_action_block),
                    Color(p.ink)
                ) { onBlock(word) }
                Spacer(Modifier.width(4.dp))
                DictAction(
                    stringResource(R.string.variant_final_dict_action_forget),
                    Color(p.warn)
                ) { onForget(word) }
            }
        }
        HLine(Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun DictAction(label: String, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.widthIn(min = 52.dp).height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(p.cardSoft))
            .border(1.dp, Color(p.line), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(label, color = color, size = 11.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
    }
}
