package ru.betterkb.mobile.settings.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsTopBar
import ru.betterkb.mobile.settings.core.ui.TextFieldInput

@Composable
fun HomeScreen(
    home: HomeUiState,
    summary: HomeSummary,
    engineFailed: Boolean,
    onAction: (HomeAction) -> Unit,
    onNavigate: (SettingsScreen, String?) -> Unit
) {
    val p = LocalPalette.current
    val focusManager = LocalFocusManager.current
    val normalScroll = rememberScrollState()
    val testFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val query = home.searchQuery
    val results = home.searchResults
    val readiness = home.readiness(engineFailed)
    val warning = ReadinessModel.warning(readiness)
    val collapsed = home.collapsed && ReadinessModel.shouldCollapseChecklist(readiness)
    val onSearchChanged = remember(onAction) { { q: String -> onAction(HomeAction.SearchChanged(q)) } }
    val onTestChanged = remember(onAction) { { t: String -> onAction(HomeAction.TestChanged(t)) } }
    val onEnableClick = remember(onAction) { { onAction(HomeAction.OpenImeSettings) } }
    val onPickClick = remember(onAction) { { onAction(HomeAction.ShowImePicker) } }
    val onFocusTest: () -> Unit = remember(normalScroll, testFocus, scope) {
        {
            scope.launch { normalScroll.animateScrollTo(0) }
            testFocus.requestFocus()
            Unit
        }
    }
    val onSearchSubmit = remember(results, onNavigate, focusManager) {
        {
            val first = results.firstOrNull()
            if (first != null) {
                focusManager.clearFocus()
                onNavigate(first.screen, first.anchor)
            }
        }
    }
    val onNavigateResult = remember(onNavigate, focusManager) {
        { screen: SettingsScreen, anchor: String? ->
            focusManager.clearFocus()
            onNavigate(screen, anchor)
        }
    }

    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(stringResource(R.string.variant_final_home_title), showBack = false)
        TextFieldInput(
            value = query,
            onValueChange = onSearchChanged,
            placeholder = stringResource(R.string.variant_final_search_hint),
            leadingIconRes = R.drawable.variant_final_ic_search,
            imeAction = ImeAction.Search,
            onImeAction = onSearchSubmit,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (query.isBlank()) {
            Column(
                Modifier.fillMaxSize().weight(1f)
                    .verticalScroll(normalScroll)
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 28.dp)
            ) {
                AnimatedVisibility(
                    visible = warning == ReadinessModel.Warning.KEYBOARD_DISABLED ||
                        warning == ReadinessModel.Warning.KEYBOARD_NOT_SELECTED,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val warnText = if (warning == ReadinessModel.Warning.KEYBOARD_DISABLED) {
                        stringResource(R.string.variant_final_warn_keyboard_disabled)
                    } else {
                        stringResource(R.string.variant_final_warn_keyboard_not_selected)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(p.warnSoft))
                            .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppText("!", color = Color(p.warn), size = 13.sp,
                            weight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                        Spacer(Modifier.width(6.dp))
                        AppText(warnText, color = Color(p.warn), size = 12.5.sp,
                            modifier = Modifier.weight(1f))
                    }
                }
                AnimatedVisibility(
                    visible = !collapsed,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    ChecklistCard(
                        hasText = home.hasText,
                        enabled = home.enabled,
                        selected = home.imeSelected,
                        allDone = readiness.allStepsDone,
                        testText = home.testText,
                        testFocus = testFocus,
                        onEnableClick = onEnableClick,
                        onPickClick = onPickClick,
                        onFocusTest = onFocusTest,
                        onTestChanged = onTestChanged
                    )
                }
                Spacer(Modifier.height(4.dp))
                PrimaryTiles(summary = summary, onNavigate = onNavigate)
                SecondaryMenu(summary = summary, onNavigate = onNavigate)
            }
        } else {
            SearchResults(
                results = results,
                query = query,
                onNavigate = onNavigateResult,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}
