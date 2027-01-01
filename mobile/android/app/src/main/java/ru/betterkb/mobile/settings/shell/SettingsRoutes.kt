package ru.betterkb.mobile.settings.shell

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.appearance.AppearanceAction
import ru.betterkb.mobile.settings.appearance.AppearanceScreen
import ru.betterkb.mobile.settings.appearance.PreviewScreen
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.ui.AppButtonStyle
import ru.betterkb.mobile.settings.core.ui.AppText
import ru.betterkb.mobile.settings.core.ui.LocalPalette
import ru.betterkb.mobile.settings.core.ui.SettingsButton
import ru.betterkb.mobile.settings.core.ui.SettingsTopBar
import ru.betterkb.mobile.settings.developer.DeveloperAction
import ru.betterkb.mobile.settings.developer.DeveloperScreen
import ru.betterkb.mobile.settings.dictionary.DictionaryAction
import ru.betterkb.mobile.settings.dictionary.DictionaryScreen
import ru.betterkb.mobile.settings.home.ChecklistCard
import ru.betterkb.mobile.settings.home.HomeAction
import ru.betterkb.mobile.settings.home.HomeScreen
import ru.betterkb.mobile.settings.info.AboutScreen
import ru.betterkb.mobile.settings.info.HelpScreen
import ru.betterkb.mobile.settings.info.InfoAction
import ru.betterkb.mobile.settings.info.LicenseTextScreen
import ru.betterkb.mobile.settings.info.LicensesScreen
import ru.betterkb.mobile.settings.language.LanguageAction
import ru.betterkb.mobile.settings.language.LanguageScreen
import ru.betterkb.mobile.settings.quick.QuickAction
import ru.betterkb.mobile.settings.quick.QuickScreen
import ru.betterkb.mobile.settings.sound.SoundAction
import ru.betterkb.mobile.settings.sound.SoundScreen
import ru.betterkb.mobile.settings.tuning.GesturesScreen
import ru.betterkb.mobile.settings.tuning.PrecisionScreen
import ru.betterkb.mobile.settings.tuning.TuningAction
import ru.betterkb.mobile.settings.tuning.TypingScreen

@Composable
fun HomeRoute(viewModel: SettingsShellViewModel, engineFailed: Boolean) {
    val container = viewModel.container
    val state by container.home.state.collectAsState()
    val summary by container.homeSummary.collectAsState()
    val onAction = remember(container) {
        { action: HomeAction -> container.home.onAction(action) }
    }
    val onNavigate = remember(viewModel) {
        { screen: SettingsScreen, anchor: String? -> viewModel.navigate(screen, anchor) }
    }
    HomeScreen(state, summary, engineFailed, onAction, onNavigate)
}

@Composable
fun AppearanceRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.appearance
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: AppearanceAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    val onOpenPreview = remember(viewModel) {
        { viewModel.navigate(SettingsScreen.PREVIEW) }
    }
    AppearanceScreen(state, onAction, onBack, onOpenPreview)
}

@Composable
fun PreviewRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.appearance
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: AppearanceAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    PreviewScreen(state, onAction, onBack)
}

@Composable
fun TypingRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.tuning
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: TuningAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    val onOpenPrecision = remember(viewModel) {
        { viewModel.navigate(SettingsScreen.PRECISION) }
    }
    TypingScreen(state, onAction, onBack, onOpenPrecision)
}

@Composable
fun PrecisionRoute(viewModel: SettingsShellViewModel) {
    val tuningHolder = viewModel.container.tuning
    val state by tuningHolder.state.collectAsState()
    val lang by viewModel.container.language.state.collectAsState()
    val onAction = remember(tuningHolder) {
        { action: TuningAction -> tuningHolder.onAction(action) }
    }
    val onBack = remember(viewModel) { { viewModel.back() } }
    PrecisionScreen(state, lang.lang, onAction, onBack)
}

@Composable
fun GesturesRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.tuning
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: TuningAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    GesturesScreen(state, onAction, onBack)
}

@Composable
fun SoundRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.sound
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: SoundAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    SoundScreen(state, onAction, onBack)
}

@Composable
fun LanguageRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.language
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: LanguageAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    LanguageScreen(state, onAction, onBack)
}

@Composable
fun DictionaryRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.dictionary
    val state by holder.state.collectAsState()
    val onAction = remember(holder) {
        { action: DictionaryAction -> holder.onAction(action) }
    }
    val onBack = remember(viewModel) { { viewModel.back() } }
    DictionaryScreen(state, onAction, onBack)
}

@Composable
fun QuickRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.quick
    val state by holder.state.collectAsState()
    val appearance by viewModel.container.appearance.state.collectAsState()
    val onAction = remember(holder) { { action: QuickAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    QuickScreen(state, appearance.theme, appearance.themes, onAction, onBack)
}

@Composable
fun HelpRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.info
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: InfoAction -> holder.onAction(action) } }
    val onNavigate = remember(viewModel) {
        { screen: SettingsScreen, anchor: String? -> viewModel.navigate(screen, anchor) }
    }
    val onBack = remember(viewModel) { { viewModel.back() } }
    HelpScreen(state, onAction, onNavigate, onBack)
}

@Composable
fun AboutRoute(viewModel: SettingsShellViewModel) {
    val state by viewModel.container.info.state.collectAsState()
    val onNavigate = remember(viewModel) {
        { screen: SettingsScreen, anchor: String? -> viewModel.navigate(screen, anchor) }
    }
    val onBack = remember(viewModel) { { viewModel.back() } }
    AboutScreen(state, onNavigate, onBack)
}

@Composable
fun LicensesRoute(viewModel: SettingsShellViewModel) {
    val onOpenLicense = remember(viewModel) {
        { asset: String, titleKey: String -> viewModel.openLicense(asset, titleKey) }
    }
    val onBack = remember(viewModel) { { viewModel.back() } }
    LicensesScreen(onOpenLicense, onBack)
}

@Composable
fun LicenseTextRoute(viewModel: SettingsShellViewModel) {
    val state by viewModel.container.info.state.collectAsState()
    val onBack = remember(viewModel) { { viewModel.back() } }
    LicenseTextScreen(state, onBack)
}

@Composable
fun DeveloperRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.developer
    val state by holder.state.collectAsState()
    val onAction = remember(holder) { { action: DeveloperAction -> holder.onAction(action) } }
    val onBack = remember(viewModel) { { viewModel.back() } }
    DeveloperScreen(state, onAction, onBack)
}

@Composable
fun EngineFailureRoute(viewModel: SettingsShellViewModel) {
    val holder = viewModel.container.home
    val state by holder.state.collectAsState()
    val p = LocalPalette.current
    val testFocus = remember { FocusRequester() }
    val readiness = state.readiness(engineFailed = true)
    val onEnable = remember(holder) {
        { holder.onAction(HomeAction.OpenImeSettings) }
    }
    val onPick = remember(holder) {
        { holder.onAction(HomeAction.ShowImePicker) }
    }
    val onTestChanged = remember(holder) {
        { text: String -> holder.onAction(HomeAction.TestChanged(text)) }
    }
    Column(Modifier.fillMaxSize().background(Color(p.bg))) {
        SettingsTopBar(
            title = stringResource(R.string.variant_final_home_title),
            showBack = false
        )
        Column(
            Modifier.fillMaxSize().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 28.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Color(p.warnSoft))
                    .border(1.dp, Color(p.line), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText("!", color = Color(p.warn), size = 13.sp,
                    weight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                Spacer(Modifier.width(6.dp))
                AppText(
                    stringResource(R.string.variant_final_warn_engine_failed),
                    color = Color(p.warn), size = 13.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(4.dp))
            AppText(
                stringResource(R.string.variant_final_warn_engine_detail),
                color = Color(p.muted), size = 12.5.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            SettingsButton(
                text = stringResource(R.string.variant_final_engine_retry),
                style = AppButtonStyle.PRIMARY,
                minHeight = 46.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                onClick = { viewModel.retryEngine() }
            )
            Spacer(Modifier.height(6.dp))
            ChecklistCard(
                hasText = state.hasText,
                enabled = state.enabled,
                selected = state.imeSelected,
                allDone = readiness.allStepsDone,
                testText = state.testText,
                testFocus = testFocus,
                onEnableClick = onEnable,
                onPickClick = onPick,
                onFocusTest = { testFocus.requestFocus() },
                onTestChanged = onTestChanged
            )
        }
    }
}
