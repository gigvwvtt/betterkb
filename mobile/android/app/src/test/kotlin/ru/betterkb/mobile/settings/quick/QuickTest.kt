package ru.betterkb.mobile.settings.quick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.testing.FakeKeyboardNotifier
import ru.betterkb.mobile.settings.testing.InMemoryPrefsStore
import ru.betterkb.mobile.settings.testing.RecordingLogger

class QuickTest {
    @Test
    fun modelKeepsOrderAndResolvesDragTransitions() {
        val saved = listOf("themes", "clipboard", "nope", "themes")
        val active = QuickActionsModel.active(saved)
        assertEquals(listOf("themes", "clipboard"), active)
        assertEquals(listOf("editor", "launcher", "settings"),
            QuickActionsModel.hidden(active))
        assertEquals(listOf("themes"), QuickActionsModel.hide(active, "clipboard"))
        val hidden = QuickActionsModel.hide(listOf("clipboard", "editor"), "clipboard")
        assertEquals(listOf("editor"), hidden)
        assertEquals(listOf("editor", "clipboard"),
            QuickActionsModel.restore(hidden, "clipboard"))
        assertEquals(listOf("editor", "clipboard"),
            QuickActionsModel.restore(listOf("editor", "clipboard"), "clipboard"))
        assertEquals(listOf("b", "a", "c"),
            QuickActionsModel.move(listOf("a", "b", "c"), 1, 0))
        assertEquals(listOf("a", "b", "c"),
            QuickActionsModel.move(listOf("a", "b", "c"), 0, 99))
        assertEquals(1, QuickActionsModel.destinationForGap(0, 2, 5))
        assertEquals(4, QuickActionsModel.destinationForGap(0, 5, 5))
        assertEquals(0, QuickActionsModel.destinationForGap(3, 0, 5))
        assertEquals(4, QuickActionsModel.destinationForGap(4, 99, 5))
        assertEquals(0, QuickActionsModel.destinationForGap(0, 0, 0))

        val hiddenOnDrop = QuickActionsModel.resolveDrop(
            active, "clipboard", 1, 0, overDrop = true)
        assertTrue(hiddenOnDrop.hid)
        assertEquals(listOf("themes"), hiddenOnDrop.active)
        val moved = QuickActionsModel.resolveDrop(active, "clipboard", 1, 0, overDrop = false)
        assertTrue(moved.moved)
        assertEquals(listOf("clipboard", "themes"), moved.active)
        val noop = QuickActionsModel.resolveDrop(active, "themes", 0, 0, overDrop = false)
        assertFalse(noop.moved)
        assertFalse(noop.hid)
    }

    @Test
    fun reducerHandlesHideRestoreDropAndPreview() {
        var state = QuickUiState(active = listOf("themes", "clipboard"),
            hidden = listOf("editor", "launcher", "settings"))
        val hidden = QuickReducer.hide(state, "clipboard")
        assertEquals(listOf("themes"), hidden.active)
        assertEquals(listOf("clipboard", "editor", "launcher", "settings"), hidden.hidden)
        state = QuickReducer.restore(hidden, "clipboard")
        assertEquals(listOf("themes", "clipboard"), state.active)

        val cancelled = QuickReducer.drop(state, "clipboard", 1, 0, false, commit = false)
        assertFalse(cancelled.moved)
        assertEquals(state, cancelled.state)
        val dropped = QuickReducer.drop(state, "clipboard", 1, 0, false, commit = true)
        assertTrue(dropped.moved)
        assertEquals(listOf("clipboard", "themes"), dropped.state.active)
        val hiddenDrop = QuickReducer.drop(state, "clipboard", 1, 0, true, commit = true)
        assertTrue(hiddenDrop.hid)
        assertEquals(listOf("themes"), hiddenDrop.state.active)

        val preview = QuickReducer.withPreview(state, "clipboard", listOf("a"), 3)
        assertEquals("clipboard", preview.previewAction)
        assertEquals(listOf("a"), preview.previewClipboard)
        assertEquals(3, preview.previewClipboardTotal)
        assertNull(QuickReducer.closePreview(preview).previewAction)
    }

    @Test
    fun persistenceKeepsEmptyStringDistinctFromMissingPref() {
        val store = PrefsQuickActionsStore(InMemoryPrefsStore())
        assertNull(store.raw())
        store.setRaw("")
        assertEquals("", store.raw())
        store.setRaw("settings,clipboard")
        assertEquals("settings,clipboard", store.raw())
        val persistence = QuickActionsPersistence(store)
        assertEquals(listOf("settings", "clipboard"), persistence.loadActive())
        persistence.save(emptyList())
        assertEquals(emptyList<String>(), persistence.loadActive())
    }

    @Test
    fun stateHolderUsesFakePreviewGatewayAndLogsDrop() {
        val store = PrefsQuickActionsStore(InMemoryPrefsStore())
        val persistence = QuickActionsPersistence(store)
        val preview = object : QuickPreviewGateway {
            override fun clipboardTexts(): List<String> =
                listOf("first line\nsecond line", "x".repeat(60))
        }
        val notifier = FakeKeyboardNotifier()
        val logger = RecordingLogger()
        val holder = QuickStateHolder(persistence, preview, notifier, logger)
        assertEquals(QuickActionsModel.ACTIONS, holder.state.value.active)

        holder.onAction(QuickAction.PreviewOpen("clipboard"))
        assertEquals("clipboard", holder.state.value.previewAction)
        assertEquals(2, holder.state.value.previewClipboardTotal)
        assertEquals(2, holder.state.value.previewClipboard.size)
        assertTrue(holder.state.value.previewClipboard[0].length <= 48)
        assertTrue(holder.state.value.previewClipboard[1].endsWith("…"))
        holder.onAction(QuickAction.PreviewClose)
        assertNull(holder.state.value.previewAction)

        holder.onAction(QuickAction.DragStarted("clipboard"))
        holder.onAction(QuickAction.Drop("clipboard", 0, 0, overDrop = true, commit = true))
        assertFalse("clipboard" in holder.state.value.active)
        assertTrue("clipboard" in holder.state.value.hidden)
        assertTrue(logger.events.any { it.startsWith("quick.drag_hide") })
        assertEquals(1, notifier.settingsChanges)

        holder.onAction(QuickAction.Restore("clipboard"))
        assertTrue("clipboard" in holder.state.value.active)
        assertTrue(logger.events.any { it.startsWith("quick.restore") })
        assertEquals(2, notifier.settingsChanges)
    }
}
