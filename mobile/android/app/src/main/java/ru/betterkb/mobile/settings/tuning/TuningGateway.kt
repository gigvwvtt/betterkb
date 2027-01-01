package ru.betterkb.mobile.settings.tuning

import ru.betterkb.mobile.settings.TunerStatus
import ru.betterkb.mobile.settings.TuningParam
import ru.betterkb.mobile.settings.TuningSettings
import ru.betterkb.mobile.settings.core.EngineSession

data class TuningSnapshot(
    val flags: Map<String, Boolean>,
    val incognito: Boolean,
    val catalog: List<TuningParam>,
    val values: Map<String, Double>,
    val calibrationPreset: String,
    val tuner: TunerStatus
)

/** Narrow engine boundary for tuning switches, presets, params and tuner. */
interface TuningGateway {
    fun snapshot(): TuningSnapshot?
    fun setFlag(key: String, value: Boolean): Boolean
    fun setIncognito(value: Boolean): Boolean
    fun applyPreset(id: String): TuningSettings.ApplyResult?
    fun resetTuning(): TuningSettings.ApplyResult?
    fun setValue(key: String, value: Double): Boolean
    fun tunerStatus(): TunerStatus?
    fun setTunerEnabled(enabled: Boolean): Boolean
    fun applyTuner(): Boolean
    fun resetTuner(): Boolean
    fun flushState()
}

class EngineTuningGateway(private val session: EngineSession) : TuningGateway {
    override fun snapshot(): TuningSnapshot? {
        val engine = session.engine() ?: return null
        return TuningSnapshot(
            flags = engine.settings()?.toMap() ?: emptyMap(),
            incognito = engine.incognito(),
            catalog = engine.tuningCatalog()?.toList() ?: emptyList(),
            values = engine.tuningValues()?.toMap() ?: emptyMap(),
            calibrationPreset = engine.tuningPreset() ?: "",
            tuner = engine.tunerStatus() ?: TunerStatus.defaults()
        )
    }

    override fun setFlag(key: String, value: Boolean): Boolean =
        session.engine()?.setSetting(key, value) ?: false

    override fun setIncognito(value: Boolean): Boolean =
        session.engine()?.setIncognito(value) ?: false

    override fun applyPreset(id: String): TuningSettings.ApplyResult? =
        session.engine()?.applyTuningPreset(id)

    override fun resetTuning(): TuningSettings.ApplyResult? =
        session.engine()?.resetTuning()

    override fun setValue(key: String, value: Double): Boolean =
        session.engine()?.setTuningValue(key, value) ?: false

    override fun tunerStatus(): TunerStatus? =
        session.engine()?.tunerStatus()

    override fun setTunerEnabled(enabled: Boolean): Boolean =
        session.engine()?.setTunerEnabled(enabled) ?: false

    override fun applyTuner(): Boolean =
        session.engine()?.applyTuner() ?: false

    override fun resetTuner(): Boolean =
        session.engine()?.resetTuner() ?: false

    override fun flushState() {
        session.engine()?.flushState()
    }
}
