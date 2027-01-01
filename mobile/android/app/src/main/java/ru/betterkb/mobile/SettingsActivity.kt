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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.collect
import ru.betterkb.mobile.logging.DebugLogShare
import ru.betterkb.mobile.settings.core.EngineStatus
import ru.betterkb.mobile.settings.core.NavigationState
import ru.betterkb.mobile.settings.core.SettingsScreen
import ru.betterkb.mobile.settings.core.UiEffect
import ru.betterkb.mobile.settings.core.ui.LoadingScreen
import ru.betterkb.mobile.settings.core.ui.ProfileSwitchOverlay
import ru.betterkb.mobile.settings.core.ui.SettingsTheme
import ru.betterkb.mobile.settings.shell.AboutRoute
import ru.betterkb.mobile.settings.shell.AppearanceRoute
import ru.betterkb.mobile.settings.shell.DeveloperRoute
import ru.betterkb.mobile.settings.shell.DictionaryRoute
import ru.betterkb.mobile.settings.shell.EngineFailureRoute
import ru.betterkb.mobile.settings.shell.GesturesRoute
import ru.betterkb.mobile.settings.shell.HelpRoute
import ru.betterkb.mobile.settings.shell.HomeRoute
import ru.betterkb.mobile.settings.shell.LanguageRoute
import ru.betterkb.mobile.settings.shell.LicenseTextRoute
import ru.betterkb.mobile.settings.shell.LicensesRoute
import ru.betterkb.mobile.settings.shell.PrecisionRoute
import ru.betterkb.mobile.settings.shell.PreviewRoute
import ru.betterkb.mobile.settings.shell.QuickRoute
import ru.betterkb.mobile.settings.shell.SettingsShellViewModel
import ru.betterkb.mobile.settings.shell.SettingsShellViewModelFactory
import ru.betterkb.mobile.settings.shell.SoundRoute
import ru.betterkb.mobile.settings.shell.TypingRoute
import ru.betterkb.mobile.ui.UiDialogs

/** Single Compose settings entry backed by feature state holders. */
class SettingsActivity : ComponentActivity() {
    private val viewModel: SettingsShellViewModel by lazy {
        val factory = SettingsShellViewModelFactory {
            ru.betterkb.mobile.settings.shell.SettingsContainer.create(application)
        }
        ViewModelProvider(this, factory)[SettingsShellViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.getStringExtra(EXTRA_SCREEN)?.let { key ->
            SettingsScreen.fromKey(key)?.let { screen -> viewModel.navigate(screen) }
        }
        setContent {
            SettingsApp(viewModel)
        }
    }

    companion object {
        const val EXTRA_SCREEN = "settings_screen"
        const val SCREEN_APPEARANCE = "appearance"
    }
}

@Composable
private fun SettingsApp(viewModel: SettingsShellViewModel) {
    val palette by viewModel.container.appearance.palette.collectAsState()
    SettingsTheme(palette) {
        ActivityContent(viewModel)
    }
}

@Composable
private fun ActivityContent(viewModel: SettingsShellViewModel) {
    val container = viewModel.container
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val nav by container.navigation.state.collectAsState()
    val engineStatus by container.engineCoordinator.status.collectAsState()
    val profileSwitching by container.developer.profileSwitching.collectAsState()
    val palette = ru.betterkb.mobile.settings.core.ui.LocalPalette.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                container.home.onAction(
                    ru.betterkb.mobile.settings.home.HomeAction.RefreshIme)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        container.effects.effects.collect { effect ->
            handleEffect(context, activity, effect)
        }
    }

    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !palette.dark
        controller.isAppearanceLightNavigationBars = !palette.dark
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color(palette.bg))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        BackHandler(enabled = true) { viewModel.back() }
        when {
            engineStatus == EngineStatus.LOADING -> LoadingScreen(palette)
            engineStatus == EngineStatus.FAILED -> EngineFailureRoute(viewModel)
            else -> SettingsScreenHost(viewModel, nav)
        }
        if (profileSwitching) ProfileSwitchOverlay(palette)
    }
}

private suspend fun handleEffect(
    context: Context,
    activity: Activity?,
    effect: UiEffect
) {
    when (effect) {
        UiEffect.Finish -> activity?.finish()
        is UiEffect.Toast -> Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
        is UiEffect.LaunchShare -> {
            if (activity == null) {
                Toast.makeText(
                    context,
                    context.getString(R.string.variant_final_share_launch_failed, "no_activity"),
                    Toast.LENGTH_LONG
                ).show()
            } else {
                val launch = DebugLogShare.launch(activity, effect.result)
                if (!launch.ok) {
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.variant_final_share_launch_failed, launch.error),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        UiEffect.OpenImeSettings -> {
            try {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            } catch (ex: Exception) {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                    as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }
        UiEffect.ShowImePicker -> {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                as? InputMethodManager
            imm?.showInputMethodPicker()
        }
        UiEffect.OpenDictionaryTransfer -> {
            UiDialogs.showDictionary(context, null)
        }
    }
}

@Composable
private fun SettingsScreenHost(
    viewModel: SettingsShellViewModel,
    nav: NavigationState
) {
    val holder = rememberSaveableStateHolder()
    val screen = nav.currentScreen
    val scopeKey = if (screen == SettingsScreen.LICENSE_TEXT)
        "${screen.key}:${nav.licenseAsset}" else screen.key
    holder.SaveableStateProvider(scopeKey) {
        when (screen) {
            SettingsScreen.HOME -> HomeRoute(viewModel, engineFailed = false)
            SettingsScreen.APPEARANCE -> AppearanceRoute(viewModel)
            SettingsScreen.PREVIEW -> PreviewRoute(viewModel)
            SettingsScreen.TEXT -> TypingRoute(viewModel)
            SettingsScreen.PRECISION -> PrecisionRoute(viewModel)
            SettingsScreen.SOUND -> SoundRoute(viewModel)
            SettingsScreen.LANGUAGE -> LanguageRoute(viewModel)
            SettingsScreen.GESTURES -> GesturesRoute(viewModel)
            SettingsScreen.DICTIONARY -> DictionaryRoute(viewModel)
            SettingsScreen.QUICK -> QuickRoute(viewModel)
            SettingsScreen.HELP -> HelpRoute(viewModel)
            SettingsScreen.ABOUT -> AboutRoute(viewModel)
            SettingsScreen.LICENSES -> LicensesRoute(viewModel)
            SettingsScreen.LICENSE_TEXT -> LicenseTextRoute(viewModel)
            SettingsScreen.DEVELOPER ->
                if (viewModel.container.debug) DeveloperRoute(viewModel)
                else HomeRoute(viewModel, engineFailed = false)
        }
    }
}
