package ru.betterkb.mobile.settings.developer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.logging.DebugLogSharePolicy

class DeveloperTest {
    @Test
    fun shareToggleRequiresConfirmationWhenTurningOffProtection() {
        val safe = ShareUiState(visible = true, redact = true, encrypt = true)
        val safeChange = ShareReducer.toggle(safe, value = false, changeRedact = true)
        assertEquals(DebugLogSharePolicy.Warning.UNREDACTED, safeChange.warningShown)
        assertEquals(false, safeChange.state.pendingRedact)
        assertEquals(true, safeChange.state.redact)
        assertEquals(true, safeChange.state.encrypt)

        val cancelled = ShareReducer.cancelWarning(safeChange.state)
        assertEquals(DebugLogSharePolicy.Warning.UNREDACTED, cancelled.second)
        assertNull(cancelled.first.warning)
        assertEquals(true, cancelled.first.redact)

        val confirmed = ShareReducer.confirmWarning(safeChange.state)
        assertEquals(false, confirmed.first.redact)
        assertEquals(true, confirmed.first.encrypt)
        assertNull(confirmed.first.warning)

        val unencrypted = ShareReducer.toggle(safe, value = false, changeRedact = false)
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED, unencrypted.warningShown)
        val both = ShareReducer.toggle(
            ShareUiState(visible = true, redact = false, encrypt = true),
            value = false, changeRedact = false)
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED, both.warningShown)

        val noWarning = ShareReducer.toggle(
            ShareUiState(visible = true, redact = false, encrypt = false),
            value = true, changeRedact = true)
        assertNull(noWarning.warningShown)
        assertEquals(true, noWarning.state.redact)
        assertEquals(false, noWarning.state.encrypt)
    }

    @Test
    fun shareLifecycleAndSendingState() {
        val opened = ShareReducer.open(ShareUiState())
        assertTrue(opened.visible)
        val sending = ShareReducer.sending(opened, redact = true, encrypt = true)
        assertFalse(sending.visible)
        assertTrue(sending.sending)
        val finished = ShareReducer.sendFinished(sending)
        assertFalse(finished.sending)
        assertEquals(true, finished.redact)
        val dismissed = ShareReducer.dismiss(finished)
        assertFalse(dismissed.visible)
        assertEquals(true, dismissed.redact)
        assertEquals(true, dismissed.encrypt)
    }
}
