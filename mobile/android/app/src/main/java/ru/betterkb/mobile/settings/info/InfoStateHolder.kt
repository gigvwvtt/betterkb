package ru.betterkb.mobile.settings.info

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.SettingsResult

class AssetLicenseAssetSource(
    private val app: Application,
    private val logger: SettingsLogger
) : LicenseAssetSource {
    override fun read(asset: String): SettingsResult<String> {
        if (asset.isEmpty()) return SettingsResult.Err("empty_asset")
        return try {
            val text = app.assets.open(asset).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            SettingsResult.Ok(text)
        } catch (ex: Exception) {
            logger.event("license.read_failed", "asset=$asset")
            SettingsResult.Err("read_failed", asset)
        }
    }
}

class EngineInfoFactsSource(
    private val version: String,
    private val langProvider: () -> String,
    private val themeCountProvider: () -> Int
) : InfoFactsSource {
    override fun versionName(): String = version
    override fun engineLang(): String = langProvider()
    override fun themeCount(): Int = themeCountProvider()
}

/** Owns help/about facts and async-agnostic license text loading. */
class InfoStateHolder(
    private val scope: CoroutineScope,
    private val assets: LicenseAssetSource,
    private val facts: InfoFactsSource,
    private val logger: SettingsLogger,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<InfoUiState> = _state.asStateFlow()

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) refreshFacts()
            }
        }
    }

    private fun initialState(): InfoUiState = InfoReducer.withAbout(
        InfoUiState(),
        facts.versionName(),
        facts.engineLang(),
        facts.themeCount()
    )

    fun onAction(action: InfoAction) {
        when (action) {
            is InfoAction.LoadLicense -> loadLicense(action.asset, action.titleKey)
            is InfoAction.ToggleHelp ->
                _state.value = InfoReducer.toggleHelp(_state.value, action.index)
        }
    }

    fun refreshFacts() {
        _state.value = InfoReducer.withAbout(
            _state.value,
            facts.versionName(),
            facts.engineLang(),
            facts.themeCount()
        )
    }

    private fun loadLicense(asset: String, titleKey: String) {
        when (val result = assets.read(asset)) {
            is SettingsResult.Ok -> {
                _state.value = InfoReducer.withLicense(
                    _state.value, asset, titleKey, result.value, missing = false)
            }
            is SettingsResult.Err -> {
                logger.event("license.read_failed", "asset=$asset reason=${result.code}")
                _state.value = InfoReducer.withLicense(
                    _state.value, asset, titleKey, "", missing = true)
            }
        }
    }
}
