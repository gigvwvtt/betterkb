package ru.betterkb.mobile.settings.quick

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Local drag state for quick actions. Only offset/overDrop are snapshot state
 * read in layout/draw phases; the VM receives start and final drop only.
 */
@Stable
class QuickDragState {
    var action by mutableStateOf<String?>(null)
        private set
    var overDrop by mutableStateOf(false)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set
    var fromIndex: Int = -1
        private set
    var targetIndex: Int = -1
        private set

    val dragging: Boolean get() = action != null

    fun start(actionName: String, index: Int) {
        action = actionName
        fromIndex = index
        targetIndex = index
        offsetY = 0f
        overDrop = false
    }

    fun update(totalY: Float, target: Int, overDropZone: Boolean) {
        offsetY = totalY
        targetIndex = target
        if (overDrop != overDropZone) overDrop = overDropZone
    }

    fun reset() {
        action = null
        fromIndex = -1
        targetIndex = -1
        offsetY = 0f
        overDrop = false
    }
}
