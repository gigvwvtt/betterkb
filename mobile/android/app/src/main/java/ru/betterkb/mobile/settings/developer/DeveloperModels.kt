package ru.betterkb.mobile.settings.developer

import androidx.compose.runtime.Immutable
import ru.betterkb.mobile.logging.DebugLogSharePolicy

@Immutable
data class ProfileUi(
    val active: String = "public",
    val requested: String = "public",
    val source: String = "",
    val fallback: Boolean = false,
    val reason: String = "",
    val detail: String = ""
)

@Immutable
data class ProfileSwitchUi(
    val active: String,
    val requested: String,
    val source: String,
    val fallback: Boolean,
    val reason: String,
    val detail: String,
    val userWords: Int
)

@Immutable
data class ShareUiState(
    val visible: Boolean = false,
    val redact: Boolean = true,
    val encrypt: Boolean = true,
    val warning: DebugLogSharePolicy.Warning? = null,
    val pendingRedact: Boolean? = null,
    val pendingEncrypt: Boolean? = null,
    val sending: Boolean = false
)

@Immutable
data class DeveloperUiState(
    val profile: ProfileUi = ProfileUi(),
    val lastSwitch: ProfileSwitchUi? = null,
    val profileSwitching: Boolean = false,
    val share: ShareUiState = ShareUiState()
)

sealed interface DeveloperAction {
    data class ProfileSelected(val profile: String) : DeveloperAction
    data object ShareOpen : DeveloperAction
    data object ShareDismiss : DeveloperAction
    data class ShareRedactChanged(val value: Boolean) : DeveloperAction
    data class ShareEncryptChanged(val value: Boolean) : DeveloperAction
    data object ShareWarningConfirm : DeveloperAction
    data object ShareWarningCancel : DeveloperAction
    data class ShareSend(val password: String) : DeveloperAction
}

data class ShareToggleOutcome(
    val state: ShareUiState,
    val warningShown: DebugLogSharePolicy.Warning?
)

/** Pure share-dialog policy transitions. */
object ShareReducer {
    fun open(state: ShareUiState): ShareUiState = ShareUiState(visible = true)

    fun dismiss(state: ShareUiState): ShareUiState = ShareUiState(visible = false)

    fun toggle(
        state: ShareUiState,
        value: Boolean,
        changeRedact: Boolean
    ): ShareToggleOutcome {
        val proposedRedact = if (changeRedact) value else state.redact
        val proposedEncrypt = if (changeRedact) state.encrypt else value
        val current = DebugLogSharePolicy.State(state.redact, state.encrypt)
        val transition = DebugLogSharePolicy.requestChange(
            current, proposedRedact, proposedEncrypt)
        if (!transition.needsConfirmation) {
            return ShareToggleOutcome(
                state.copy(
                    redact = transition.state.redact,
                    encrypt = transition.state.encrypt,
                    warning = null,
                    pendingRedact = null,
                    pendingEncrypt = null
                ),
                null
            )
        }
        return ShareToggleOutcome(
            state.copy(
                warning = transition.warning,
                pendingRedact = transition.proposed.redact,
                pendingEncrypt = transition.proposed.encrypt
            ),
            transition.warning
        )
    }

    fun confirmWarning(state: ShareUiState): Pair<ShareUiState, DebugLogSharePolicy.Warning?> {
        val warning = state.warning
        val pending = if (state.pendingRedact != null && state.pendingEncrypt != null) {
            DebugLogSharePolicy.State(state.pendingRedact, state.pendingEncrypt)
        } else null
        val next = if (pending != null) {
            val confirmed = DebugLogSharePolicy.confirm(pending)
            state.copy(
                redact = confirmed.redact,
                encrypt = confirmed.encrypt,
                warning = null,
                pendingRedact = null,
                pendingEncrypt = null
            )
        } else {
            state.copy(warning = null, pendingRedact = null, pendingEncrypt = null)
        }
        return next to warning
    }

    fun cancelWarning(state: ShareUiState): Pair<ShareUiState, DebugLogSharePolicy.Warning?> {
        val warning = state.warning
        return state.copy(
            warning = null,
            pendingRedact = null,
            pendingEncrypt = null
        ) to warning
    }

    fun sending(state: ShareUiState, redact: Boolean, encrypt: Boolean): ShareUiState =
        state.copy(visible = false, sending = true, redact = redact, encrypt = encrypt)

    fun sendFinished(state: ShareUiState): ShareUiState =
        state.copy(sending = false)
}
