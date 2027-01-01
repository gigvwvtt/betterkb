package ru.betterkb.mobile.settings.developer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.betterkb.mobile.R
import ru.betterkb.mobile.logging.DebugLogSharePolicy
import ru.betterkb.mobile.settings.core.AppDispatchers
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.EngineCoordinator
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.SettingsResult
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect

/** Owns debug-only data profile switching and encrypted/redacted log sharing. */
class DeveloperStateHolder(
    private val scope: CoroutineScope,
    private val profileGateway: ProfileGateway,
    private val shareGateway: LogShareGateway,
    private val engineCoordinator: EngineCoordinator,
    private val notifier: KeyboardNotifier,
    private val dispatchers: AppDispatchers,
    private val debug: Boolean,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(DeveloperUiState(
        profile = profileFrom(profileGateway.activeResolution())
    ))
    val state: StateFlow<DeveloperUiState> = _state.asStateFlow()

    val profileSwitching: StateFlow<Boolean> = state
        .map { it.profileSwitching }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) {
                    refreshProfile()
                }
            }
        }
    }

    fun onAction(action: DeveloperAction) {
        if (!debug) return
        when (action) {
            is DeveloperAction.ProfileSelected -> switchProfile(action.profile)
            DeveloperAction.ShareOpen -> shareOpen()
            DeveloperAction.ShareDismiss ->
                _state.value = _state.value.copy(share = ShareReducer.dismiss(_state.value.share))
            is DeveloperAction.ShareRedactChanged -> shareToggle(action.value, changeRedact = true)
            is DeveloperAction.ShareEncryptChanged -> shareToggle(action.value, changeRedact = false)
            DeveloperAction.ShareWarningConfirm -> shareWarningConfirm()
            DeveloperAction.ShareWarningCancel -> shareWarningCancel()
            is DeveloperAction.ShareSend -> shareSend(action.password)
        }
    }

    fun refreshProfile() {
        _state.value = _state.value.copy(
            profile = profileFrom(profileGateway.activeResolution())
        )
    }

    private fun profileFrom(res: ProfileResolution?): ProfileUi {
        if (res == null) return ProfileUi()
        return ProfileUi(
            active = res.active,
            requested = res.requested,
            source = res.source,
            fallback = res.fallback,
            reason = res.reason,
            detail = res.detail
        )
    }

    private fun switchProfile(requested: String) {
        if (_state.value.profileSwitching) return
        val current = profileGateway.activeResolution()
        val persisted = profileGateway.persistedRequested()
        if (requested == current?.active && requested == persisted) {
            toast(R.string.variant_final_dev_profile_same)
            return
        }
        _state.value = _state.value.copy(
            profileSwitching = true,
            lastSwitch = null,
            share = _state.value.share.copy(warning = null, pendingRedact = null, pendingEncrypt = null)
        )
        val target = when (val result = profileGateway.switchProfile(requested)) {
            is SettingsResult.Ok -> result.value
            is SettingsResult.Err -> {
                _state.value = _state.value.copy(profileSwitching = false)
                logger.event("profile.switch_failed", "requested=$requested reason=exception")
                toast(R.string.variant_final_profile_switch_failed, profileLabel(requested))
                return
            }
        }
        notifier.profileChanged()
        logger.event("profile.switch",
            "requested=$requested active=${target.active} fallback=${target.fallback}")
        scope.launch {
            val ok = engineCoordinator.awaitReload()
            if (ok) {
                val summary = ProfileSwitchUi(
                    active = target.active,
                    requested = target.requested,
                    source = target.source,
                    fallback = target.fallback,
                    reason = target.reason,
                    detail = target.detail,
                    userWords = profileGateway.userWordCount()
                )
                _state.value = _state.value.copy(
                    profileSwitching = false,
                    profile = profileFrom(target),
                    lastSwitch = summary
                )
                logger.event("profile.ready",
                    "requested=$requested active=${target.active}" +
                        " fallback=${target.fallback} words=${summary.userWords}")
            } else {
                _state.value = _state.value.copy(
                    profileSwitching = false,
                    lastSwitch = null
                )
                logger.event("profile.failed",
                    "requested=$requested active=${target.active} reason=engine_load")
                toast(R.string.variant_final_profile_switch_failed, profileLabel(requested))
            }
        }
    }

    private fun shareOpen() {
        if (!shareGateway.isAvailable() || !shareGateway.engineAvailable()) return
        _state.value = _state.value.copy(share = ShareReducer.open(_state.value.share))
        logger.event("share.open")
    }

    private fun shareToggle(value: Boolean, changeRedact: Boolean) {
        val outcome = ShareReducer.toggle(_state.value.share, value, changeRedact)
        _state.value = _state.value.copy(share = outcome.state)
        if (outcome.warningShown != null) {
            logShareWarning(outcome.warningShown, "show")
        }
    }

    private fun shareWarningConfirm() {
        val (next, warning) = ShareReducer.confirmWarning(_state.value.share)
        _state.value = _state.value.copy(share = next)
        if (warning != null) logShareWarning(warning, "confirm")
    }

    private fun shareWarningCancel() {
        val (next, warning) = ShareReducer.cancelWarning(_state.value.share)
        _state.value = _state.value.copy(share = next)
        if (warning != null) logShareWarning(warning, "cancel")
    }

    private fun logShareWarning(warning: DebugLogSharePolicy.Warning, result: String) {
        val kind = when (warning) {
            DebugLogSharePolicy.Warning.UNENCRYPTED -> "unencrypted"
            DebugLogSharePolicy.Warning.UNREDACTED -> "unredacted"
            DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED -> "both"
            else -> return
        }
        logger.event("share.warning", "kind=$kind result=$result")
    }

    private fun shareSend(password: String) {
        val share = _state.value.share
        if (share.sending) return
        val doRedact = share.redact
        val doEncrypt = share.encrypt
        if (doEncrypt && password.isBlank()) {
            toast(R.string.variant_final_share_missing_pass)
            return
        }
        val chars = if (doEncrypt) password.toCharArray() else null
        _state.value = _state.value.copy(
            share = ShareReducer.sending(share, doRedact, doEncrypt)
        )
        toast(R.string.variant_final_share_preparing)
        logger.event("share.send", "redact=$doRedact encrypt=$doEncrypt")
        scope.launch {
            val result = withContext(dispatchers.io) {
                shareGateway.prepare(doRedact, doEncrypt, chars)
            }
            _state.value = _state.value.copy(
                share = ShareReducer.sendFinished(_state.value.share)
            )
            when (result) {
                is SettingsResult.Ok -> effects.emit(UiEffect.LaunchShare(result.value))
                is SettingsResult.Err -> {
                    logger.event("share.error", "reason=${result.code}")
                    toast(R.string.variant_final_share_failed, result.code)
                }
            }
        }
    }

    private fun profileLabel(profile: String): String = if (profile == "private") {
        strings.get(R.string.variant_final_dev_profile_private_label)
    } else {
        strings.get(R.string.variant_final_dev_profile_public_label)
    }

    private fun toast(res: Int, vararg args: Any) {
        effects.emit(UiEffect.Toast(strings.get(res, *args)))
    }
}
