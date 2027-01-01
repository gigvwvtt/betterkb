package ru.betterkb.mobile.settings.core

import android.app.Application
import ru.betterkb.mobile.BetterKbService
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.engine.EngineHolder

/** Narrow adapter over EngineHolder so features never call the engine singleton directly. */
interface EngineSession {
    fun engine(): Engine?
    fun prewarm()
    fun whenReady(onReady: (Engine?) -> Unit)
}

class AppEngineSession(private val app: Application) : EngineSession {
    override fun engine(): Engine? {
        val ready = EngineHolder.peek()
        return if (ready != null && ready.isOpen()) ready else null
    }

    override fun prewarm() {
        EngineHolder.prewarm(app)
    }

    override fun whenReady(onReady: (Engine?) -> Unit) {
        EngineHolder.prewarm(app)
        EngineHolder.whenReady(app) { engine ->
            if (engine != null && engine.isOpen()) onReady(engine) else onReady(null)
        }
    }
}

/** Service notification boundary used after persisted setting changes. */
interface KeyboardNotifier {
    fun settingsChanged()
    fun profileChanged()
}

class AndroidKeyboardNotifier : KeyboardNotifier {
    override fun settingsChanged() = BetterKbService.notifySettingsChanged()
    override fun profileChanged() = BetterKbService.notifyProfileChanged()
}

/** Coordinates engine load state and broadcasts ready events once per load. */
class EngineCoordinator(
    private val session: EngineSession,
    private val appEvents: AppEventBus,
    private val logger: SettingsLogger
) {
    private val _status = kotlinx.coroutines.flow.MutableStateFlow(EngineStatus.LOADING)
    val status: kotlinx.coroutines.flow.StateFlow<EngineStatus> = _status

    fun start() {
        try {
            val ready = session.engine()
            if (ready != null) {
                onReady(initial = true)
                return
            }
            _status.value = EngineStatus.LOADING
            session.whenReady { engine ->
                if (engine != null) onReady(initial = true) else onFailed()
            }
        } catch (ignored: Exception) {
            logger.event("engine.start_failed", "reason=exception")
            onFailed()
        }
    }

    fun retry() {
        try {
            val ready = session.engine()
            if (ready != null) {
                onReady(initial = false)
                return
            }
            logger.event("engine.retry")
            _status.value = EngineStatus.LOADING
            session.whenReady { engine ->
                if (engine != null) onReady(initial = false) else onFailed()
            }
        } catch (ignored: Exception) {
            logger.event("engine.retry_failed", "reason=exception")
            onFailed()
        }
    }

    /** Wait for the engine after a profile switch and refresh every feature. */
    suspend fun awaitReload(): Boolean {
        val engine = kotlinx.coroutines.suspendCancellableCoroutine<Engine?> { cont ->
            try {
                session.whenReady { ready ->
                    if (cont.isActive) cont.resumeWith(Result.success(ready))
                }
            } catch (ignored: Exception) {
                logger.event("engine.reload_failed", "reason=exception")
                if (cont.isActive) cont.resumeWith(Result.success(null))
            }
        }
        return if (engine != null) {
            onReady(initial = false, emit = true)
            true
        } else {
            onFailed()
            false
        }
    }

    private fun onReady(initial: Boolean, emit: Boolean = true) {
        logger.event("engine.ready", "initial=$initial")
        _status.value = EngineStatus.READY
        if (emit) appEvents.emit(AppEvent.EngineReady)
    }

    private fun onFailed() {
        logger.event("engine.failed", "reason=init")
        _status.value = EngineStatus.FAILED
        appEvents.emit(AppEvent.EngineFailed)
    }
}
