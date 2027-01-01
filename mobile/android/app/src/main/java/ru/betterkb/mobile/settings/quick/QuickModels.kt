package ru.betterkb.mobile.settings.quick

import androidx.compose.runtime.Immutable
import kotlin.math.max
import kotlin.math.min

/** Pure active/hidden and drag-reorder helpers for quick actions. */
object QuickActionsModel {
    val ACTIONS: List<String> = listOf("clipboard", "editor", "launcher", "themes", "settings")

    fun active(saved: List<String>?, all: List<String> = ACTIONS): List<String> {
        val out = ArrayList<String>()
        if (saved != null) {
            for (action in saved) {
                if (action in all && action !in out) out.add(action)
            }
        }
        return out
    }

    fun hidden(active: List<String>?, all: List<String> = ACTIONS): List<String> =
        all.filter { it !in (active ?: emptyList()) }

    fun hide(active: List<String>?, action: String): List<String> =
        (active ?: emptyList()).filter { it != action }

    fun restore(active: List<String>?, action: String, all: List<String> = ACTIONS): List<String> {
        val out = (active ?: emptyList()).toMutableList()
        if (action in all && action !in out) out.add(action)
        return out
    }

    fun move(active: List<String>?, from: Int, to: Int): List<String> {
        val out = (active ?: emptyList()).toMutableList()
        if (from < 0 || from >= out.size || to < 0 || to >= out.size) return out
        val item = out.removeAt(from)
        out.add(to, item)
        return out
    }

    fun destinationForGap(from: Int, gap: Int, size: Int): Int {
        if (size <= 0) return 0
        var dest = gap
        if (from >= 0 && dest > from) dest--
        return max(0, min(size - 1, dest))
    }

    data class DropResult(
        val active: List<String>,
        val action: String,
        val fromIndex: Int,
        val targetIndex: Int,
        val moved: Boolean,
        val hid: Boolean
    )

    fun resolveDrop(
        active: List<String>?,
        action: String?,
        fromIndex: Int,
        targetIndex: Int,
        overDrop: Boolean
    ): DropResult {
        val current = active ?: emptyList()
        if (action == null) return DropResult(current, "", fromIndex, targetIndex, false, false)
        if (overDrop) {
            val pos = current.indexOf(action)
            if (pos < 0) return DropResult(current, action, fromIndex, targetIndex, false, false)
            return DropResult(hide(current, action), action, pos, targetIndex, false, true)
        }
        if (targetIndex < 0 || targetIndex >= current.size || targetIndex == fromIndex) {
            return DropResult(current, action, fromIndex, targetIndex, false, false)
        }
        return DropResult(move(current, fromIndex, targetIndex), action, fromIndex,
            targetIndex, true, false)
    }
}

@Immutable
data class QuickUiState(
    val active: List<String> = QuickActionsModel.ACTIONS,
    val hidden: List<String> = emptyList(),
    val previewAction: String? = null,
    val previewClipboard: List<String> = emptyList(),
    val previewClipboardTotal: Int = 0
)

sealed interface QuickAction {
    data class Hide(val action: String) : QuickAction
    data class Restore(val action: String) : QuickAction
    data class DragStarted(val action: String) : QuickAction
    data class Drop(
        val action: String,
        val fromIndex: Int,
        val targetIndex: Int,
        val overDrop: Boolean,
        val commit: Boolean
    ) : QuickAction
    data class PreviewOpen(val action: String) : QuickAction
    data object PreviewClose : QuickAction
}

data class QuickDropOutcome(
    val state: QuickUiState,
    val moved: Boolean,
    val hid: Boolean
)

object QuickReducer {
    fun hide(state: QuickUiState, action: String): QuickUiState {
        val next = QuickActionsModel.hide(state.active, action)
        return state.copy(active = next, hidden = QuickActionsModel.hidden(next))
    }

    fun restore(state: QuickUiState, action: String): QuickUiState {
        val next = QuickActionsModel.restore(state.active, action)
        return state.copy(active = next, hidden = QuickActionsModel.hidden(next))
    }

    fun drop(
        state: QuickUiState,
        action: String,
        fromIndex: Int,
        targetIndex: Int,
        overDrop: Boolean,
        commit: Boolean
    ): QuickDropOutcome {
        if (!commit) return QuickDropOutcome(state, moved = false, hid = false)
        val result = QuickActionsModel.resolveDrop(
            state.active, action, fromIndex, targetIndex, overDrop)
        if (!result.moved && !result.hid) return QuickDropOutcome(state, false, false)
        val nextActive = result.active
        return QuickDropOutcome(
            state.copy(active = nextActive, hidden = QuickActionsModel.hidden(nextActive)),
            moved = result.moved,
            hid = result.hid
        )
    }

    fun withPreview(
        state: QuickUiState,
        action: String,
        clipboard: List<String>,
        total: Int
    ): QuickUiState = state.copy(
        previewAction = action,
        previewClipboard = clipboard,
        previewClipboardTotal = total
    )

    fun closePreview(state: QuickUiState): QuickUiState =
        state.copy(previewAction = null)
}
