package ru.betterkb.mobile.settings.tuning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.TuningSettings

class TuningTest {
    @Test
    fun tuningModelSnapsAndFormats() {
        assertEquals(0.457, TuningModel.snapToStep(0.4567, 0.20, 0.70, 0.001), 1e-9)
        assertEquals(0.20, TuningModel.snapToStep(0.10, 0.20, 0.70, 0.001), 1e-9)
        assertEquals(0.70, TuningModel.snapToStep(0.99, 0.20, 0.70, 0.001), 1e-9)
        assertFalse(TuningModel.differs(0.4201, 0.42, 0.001))
        assertTrue(TuningModel.differs(0.421, 0.42, 0.001))
        assertEquals(50, TuningModel.seekMax(0.0, 5.0, 0.1))
        assertEquals(20, TuningModel.progressFor(2.0, 0.0, 5.0, 0.1))
        assertEquals(2.0, TuningModel.valueForProgress(20, 0.0, 5.0, 0.1), 1e-9)
        assertEquals("4", TuningModel.formatNumber(4.0, true))
        assertEquals("0.500", TuningModel.formatNumber(0.5, false))
        assertEquals("5", TuningModel.formatLogValue(5.0))
    }

    @Test
    fun tuningContentCoversCatalogKeys() {
        assertEquals(TuningSettings.KEYS.toSet(), TuningContent.tuningToggleKeys)
        assertFalse(TuningContent.tuningToggleKeys.contains("incognito"))
        assertFalse(TuningContent.tuningToggleKeys.contains("clipboard_suggestions"))
        assertEquals("swipe_typing", TuningContent.gestureKeys.first())
        assertEquals(8, TuningContent.precisionParamGroups.size)
    }

    @Test
    fun reducerTogglesGroupsEditorAndPresetState() {
        var state = TuningUiState()
        assertTrue("lengths" in state.openGroups)
        state = TuningReducer.toggleGroup(state, "lengths")
        assertFalse("lengths" in state.openGroups)
        state = TuningReducer.toggleGroup(state, "margin_known")
        assertTrue("margin_known" in state.openGroups)
        state = TuningReducer.openEditor(state, "calibration.margin_known.ru.medium")
        assertEquals("calibration.margin_known.ru.medium", state.paramEditor?.key)
        state = TuningReducer.requestReset(state)
        assertTrue(state.showResetConfirm)
        state = TuningReducer.closeTransient(state)
        assertEquals(null, state.paramEditor)
        assertFalse(state.showResetConfirm)

        val param = TuningParam("p", "float", "calibration", "margin_known", "ru", "short",
            "", 0.5, 0.1, 1.0, 0.01, "label", "")
        state = TuningReducer.withSnapshot(
            state,
            flags = mapOf("swipe_typing" to true),
            incognito = true,
            catalog = listOf(param),
            values = mapOf("p" to 0.7),
            calibrationPreset = TuningSettings.PRESET_BALANCED,
            tuner = TunerStatus.defaults()
        )
        assertTrue(state.flag("swipe_typing"))
        assertTrue(state.incognito)
        assertEquals(0.7, state.value(param), 1e-9)
        assertEquals(0.5, state.value("missing") ?: 0.5, 1e-9)
        assertEquals(TuningSettings.detectPreset(state.flags), state.boolPreset())
    }
}
