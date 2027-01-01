package ru.betterkb.mobile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import ru.betterkb.mobile.logging.DebugLogShare
import ru.betterkb.mobile.settings.compose.AboutScreen
import ru.betterkb.mobile.settings.compose.AppButtonStyle
import ru.betterkb.mobile.settings.compose.AppearanceScreen
import ru.betterkb.mobile.settings.compose.AppText
import ru.betterkb.mobile.settings.compose.ChecklistCard
import ru.betterkb.mobile.settings.compose.ConfirmDialog
import ru.betterkb.mobile.settings.compose.DeveloperScreen
import ru.betterkb.mobile.settings.compose.DictionaryScreen
import ru.betterkb.mobile.settings.compose.EngineStatus
import ru.betterkb.mobile.settings.compose.GesturesScreen
import ru.betterkb.mobile.settings.compose.HelpScreen
import ru.betterkb.mobile.settings.compose.HomeScreen
import ru.betterkb.mobile.settings.compose.LanguageScreen
import ru.betterkb.mobile.settings.compose.LicenseTextScreen
import ru.betterkb.mobile.settings.compose.LicensesScreen
import ru.betterkb.mobile.settings.compose.LoadingScreen
import ru.betterkb.mobile.settings.compose.LocalPalette
import ru.betterkb.mobile.settings.compose.PrecisionScreen
import ru.betterkb.mobile.settings.compose.PreviewScreen
import ru.betterkb.mobile.settings.compose.ProfileSwitchOverlay
import ru.betterkb.mobile.settings.compose.QuickScreen
import ru.betterkb.mobile.settings.compose.ReadinessModel
import ru.betterkb.mobile.settings.compose.SettingsButton
import ru.betterkb.mobile.settings.compose.SettingsEffect
import ru.betterkb.mobile.settings.compose.SettingsIntent
import ru.betterkb.mobile.settings.compose.SettingsScreen
import ru.betterkb.mobile.settings.compose.SettingsTheme
import ru.betterkb.mobile.settings.compose.SettingsTopBar
import ru.betterkb.mobile.settings.compose.SettingsUiState
import ru.betterkb.mobile.settings.compose.SettingsViewModel
import ru.betterkb.mobile.settings.compose.ShareSheet
import ru.betterkb.mobile.settings.compose.ShareWarningDialog
import ru.betterkb.mobile.settings.compose.SoundScreen
import ru.betterkb.mobile.settings.compose.TextScreen
import ru.betterkb.mobile.ui.UiDialogs

/** Single Compose settings screen backed by the engine and SharedPreferences. */
class SettingsActivity : ComponentActivity() {
    private val viewModel: SettingsViewModel by lazy {
        ViewModelProvider(this).get(SettingsViewModel::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.getStringExtra(EXTRA_SCREEN)?.let { key ->
            SettingsScreen.fromKey(key)?.let { screen ->
                viewModel.onIntent(SettingsIntent.Navigate(screen))
            }
        }
        setContent {
            val state by viewModel.state.collectAsState()
            SettingsTheme(state.palette) {
                ActivityContent(state, viewModel)
            }
        }
    }

    companion object {
        const val EXTRA_SCREEN = "settings_screen"
        const val SCREEN_APPEARANCE = "appearance"
    }
}

@Composable
private fun ActivityContent(state: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onIntent(SettingsIntent.RefreshSystemState)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SettingsEffect.Finish -> activity?.finish()
                is SettingsEffect.Toast ->
                    Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
                is SettingsEffect.LaunchShare -> {
                    val target = activity
                    if (target == null) {
                        Toast.makeText(context,
                            context.getString(R.string.variant_final_share_launch_failed, "no_activity"),
                            Toast.LENGTH_LONG).show()
                    } else {
                        val launch = DebugLogShare.launch(target, effect.result)
                        if (!launch.ok) {
                            Toast.makeText(context,
                                context.getString(R.string.variant_final_share_launch_failed,
                                    launch.error),
                                Toast.LENGTH_LONG).show()
                        }
                    }
                }
                SettingsEffect.OpenImeSettings -> {
                    try {
                        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    } catch (ex: Exception) {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                            as? InputMethodManager
                        imm?.showInputMethodPicker()
                    }
                }
                SettingsEffect.ShowImePicker -> {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                        as? InputMethodManager
                    imm?.showInputMethodPicker()
                }
                SettingsEffect.OpenDictionaryTransfer -> {
                    UiDialogs.showDictionary(context, null)
                }
            }
        }
    }

    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !state.palette.dark
        controller.isAppearanceLightNavigationBars = !state.palette.dark
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color(state.palette.bg))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        BackHandler(enabled = true) { viewModel.onIntent(SettingsIntent.Back) }
        when {
            state.engineStatus == EngineStatus.LOADING -> LoadingScreen(state.palette)
            state.engineStatus == EngineStatus.FAILED ->
                EngineFailureScreen(state, viewModel::onIntent)
            else -> ScreenHost(state, viewModel::onIntent)
        }
        if (state.profileSwitching) ProfileSwitchOverlay(state.palette)
        ConfirmDialog(state.confirm, viewModel::onIntent)
        if (state.share.visible) ShareSheet(state, viewModel::onIntent)
        if (state.share.warning != null) ShareWarningDialog(state, viewModel::onIntent)
    }
}

@Composable
private fun ScreenHost(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    val holder = rememberSaveableStateHolder()
    val screen = state.currentScreen
    val scopeKey = if (screen == SettingsScreen.LICENSE_TEXT)
        "${screen.key}:${state.licenseAsset}" else screen.key
    holder.SaveableStateProvider(scopeKey) {
        when (screen) {
            SettingsScreen.HOME -> HomeScreen(state, onIntent)
            SettingsScreen.APPEARANCE -> AppearanceScreen(state, onIntent)
            SettingsScreen.PREVIEW -> PreviewScreen(state, onIntent)
            SettingsScreen.TEXT -> TextScreen(state, onIntent)
            SettingsScreen.PRECISION -> PrecisionScreen(state, onIntent)
            SettingsScreen.SOUND -> SoundScreen(state, onIntent)
            SettingsScreen.LANGUAGE -> LanguageScreen(state, onIntent)
            SettingsScreen.GESTURES -> GesturesScreen(state, onIntent)
            SettingsScreen.DICTIONARY -> DictionaryScreen(state, onIntent)
            SettingsScreen.QUICK -> QuickScreen(state, onIntent)
            SettingsScreen.HELP -> HelpScreen(state, onIntent)
            SettingsScreen.ABOUT -> AboutScreen(state, onIntent)
            SettingsScreen.LICENSES -> LicensesScreen(state, onIntent)
            SettingsScreen.LICENSE_TEXT -> LicenseTextScreen(state, onIntent)
            SettingsScreen.DEVELOPER ->
                if (state.debug) DeveloperScreen(state, onIntent)
                else HomeScreen(state, onIntent)
        }
    }
}

@Composable
private fun EngineFailureScreen(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    val p = LocalPalette.current
    val testFocus = remember { FocusRequester() }
    val readiness = state.home.readiness(engineFailed = true)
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
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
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
                onClick = { onIntent(SettingsIntent.EngineRetry) }
            )
            Spacer(Modifier.height(6.dp))
            ChecklistCard(
                hasText = state.home.hasText,
                enabled = state.home.enabled,
                selected = state.home.imeSelected,
                allDone = readiness.allStepsDone,
                testText = state.home.testText,
                testFocus = testFocus,
                onIntent = onIntent,
                onFocusTest = { testFocus.requestFocus() },
                onTestChanged = { onIntent(SettingsIntent.HomeTestChanged(it)) }
            )
        }
    }
}
