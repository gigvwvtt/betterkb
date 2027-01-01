package ru.betterkb.mobile.settings.developer

import android.app.Application
import ru.betterkb.mobile.engine.DataProfile
import ru.betterkb.mobile.engine.EngineHolder
import ru.betterkb.mobile.logging.DebugLogShare
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.SettingsResult

data class ProfileResolution(
    val active: String,
    val requested: String,
    val source: String,
    val fallback: Boolean,
    val reason: String,
    val detail: String
)

interface ProfileGateway {
    fun activeResolution(): ProfileResolution?
    fun persistedRequested(): String?
    fun switchProfile(requested: String): SettingsResult<ProfileResolution>
    fun userWordCount(): Int
}

class AndroidProfileGateway(
    private val app: Application,
    private val session: EngineSession,
    private val logger: SettingsLogger
) : ProfileGateway {
    override fun activeResolution(): ProfileResolution? =
        try {
            EngineHolder.activeResolution(app)?.let(::convert)
        } catch (ignored: Exception) {
            logger.event("profile.resolve_failed", "reason=exception")
            null
        }

    override fun persistedRequested(): String? =
        try {
            DataProfile.persistedRequested(app)
        } catch (ignored: Exception) {
            logger.event("profile.persisted_failed", "reason=exception")
            null
        }

    override fun switchProfile(requested: String): SettingsResult<ProfileResolution> = try {
        val resolution = EngineHolder.switchProfile(app, requested)
        SettingsResult.Ok(convert(resolution))
    } catch (ex: Throwable) {
        SettingsResult.Err("exception", ex.message ?: "")
    }

    override fun userWordCount(): Int = session.engine()?.userWords()?.size ?: 0

    private fun convert(res: DataProfile.Resolution): ProfileResolution {
        return ProfileResolution(
            active = res.active ?: DataProfile.PUBLIC,
            requested = res.requested ?: DataProfile.PUBLIC,
            source = res.source ?: "",
            fallback = res.fallback,
            reason = res.reason ?: "",
            detail = res.detail ?: ""
        )
    }
}

interface LogShareGateway {
    fun isAvailable(): Boolean
    fun engineAvailable(): Boolean
    fun prepare(
        redact: Boolean,
        encrypt: Boolean,
        passphrase: CharArray?
    ): SettingsResult<DebugLogShare.Result>
}

class AndroidLogShareGateway(
    private val app: Application,
    private val session: EngineSession,
    private val logger: SettingsLogger
) : LogShareGateway {
    override fun isAvailable(): Boolean = DebugLogShare.isAvailable()

    override fun engineAvailable(): Boolean = session.engine() != null

    override fun prepare(
        redact: Boolean,
        encrypt: Boolean,
        passphrase: CharArray?
    ): SettingsResult<DebugLogShare.Result> {
        return try {
            val metrics = session.engine()?.metricsSnapshot() ?: ""
            val result = DebugLogShare.prepare(app, metrics, redact, encrypt, passphrase)
            if (result.ok) SettingsResult.Ok(result)
            else SettingsResult.Err(result.error ?: "prepare_failed")
        } catch (ex: Throwable) {
            logger.event("share.error", "reason=exception")
            SettingsResult.Err("exception")
        } finally {
            passphrase?.fill('\u0000')
        }
    }
}
