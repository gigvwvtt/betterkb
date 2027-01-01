package ru.betterkb.mobile.settings.quick

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger

/** Owns quick actions ordering/hidden list/preview; drag offsets stay local in Compose. */
class QuickStateHolder(
    private val persistence: QuickActionsPersistence,
    private val previewGateway: QuickPreviewGateway,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger
) {
    private val initialActive = persistence.loadActive()
    private val _state = MutableStateFlow(
        QuickUiState(
            active = initialActive,
            hidden = QuickActionsModel.hidden(initialActive)
        )
    )
    val state: StateFlow<QuickUiState> = _state.asStateFlow()

    fun onAction(action: QuickAction) {
        when (action) {
            is QuickAction.Hide -> hide(action.action)
            is QuickAction.Restore -> restore(action.action)
            is QuickAction.DragStarted -> dragStarted(action.action)
            is QuickAction.Drop -> drop(
                action.action, action.fromIndex, action.targetIndex, action.overDrop, action.commit)
            is QuickAction.PreviewOpen -> previewOpen(action.action)
            QuickAction.PreviewClose -> _state.value = QuickReducer.closePreview(_state.value)
        }
    }

    fun refresh() {
        val active = persistence.loadActive()
        _state.value = _state.value.copy(
            active = active,
            hidden = QuickActionsModel.hidden(active)
        )
    }

    private fun hide(action: String) {
        val pos = _state.value.active.indexOf(action)
        if (pos < 0) return
        val next = QuickReducer.hide(_state.value, action)
        persist(next)
        logger.event("quick.hide", "action=$action from=$pos")
    }

    private fun restore(action: String) {
        val next = QuickReducer.restore(_state.value, action)
        persist(next)
        logger.event("quick.restore", "action=$action")
    }

    private fun dragStarted(action: String) {
        val index = _state.value.active.indexOf(action)
        if (index < 0) return
        logger.event("quick.drag.start", "action=$action index=$index")
    }

    private fun drop(action: String, fromIndex: Int, targetIndex: Int, overDrop: Boolean, commit: Boolean) {
        val outcome = QuickReducer.drop(
            _state.value, action, fromIndex, targetIndex, overDrop, commit)
        if (!outcome.moved && !outcome.hid) return
        _state.value = outcome.state
        persistence.save(outcome.state.active)
        notifier.settingsChanged()
        logger.event("quick_actions.change", "enabled=${outcome.state.active.size}")
        if (outcome.hid) {
            logger.event("quick.drag_hide",
                "action=$action from=$fromIndex mode=drop_zone")
        } else {
            logger.event("quick.drag_reorder",
                "action=$action from=$fromIndex to=$targetIndex")
        }
    }

    private fun persist(state: QuickUiState) {
        persistence.save(state.active)
        _state.value = state
        notifier.settingsChanged()
        logger.event("quick_actions.change", "enabled=${state.active.size}")
    }

    private fun previewOpen(action: String) {
        val total: Int
        val preview = ArrayList<String>()
        if (action == "clipboard") {
            val entries = previewGateway.clipboardTexts() ?: emptyList()
            total = entries.size
            for (i in 0 until minOf(3, entries.size)) {
                var text = entries[i].replace('\n', ' ').trim()
                if (text.length > 48) text = text.substring(0, 47) + "…"
                if (text.isEmpty()) text = "…"
                preview.add(text)
            }
        } else {
            total = 0
        }
        _state.value = QuickReducer.withPreview(_state.value, action, preview, total)
        logger.event("quick.preview.open", "action=$action")
    }
}
