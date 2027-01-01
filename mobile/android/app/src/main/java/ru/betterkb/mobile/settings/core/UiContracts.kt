package ru.betterkb.mobile.settings.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import ru.betterkb.mobile.logging.DebugLogShare

enum class EngineStatus { LOADING, READY, FAILED }

/** One-shot shell effects consumed by the Activity. */
sealed interface UiEffect {
    data object Finish : UiEffect
    data class Toast(val text: String) : UiEffect
    data class LaunchShare(val result: DebugLogShare.Result) : UiEffect
    data object OpenImeSettings : UiEffect
    data object ShowImePicker : UiEffect
    data object OpenDictionaryTransfer : UiEffect
}

/** Bounded effect bus shared by feature state holders; Activity collects it once. */
class EffectBus {
    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 32)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    fun emit(effect: UiEffect) {
        _effects.tryEmit(effect)
    }
}

/** Resolves localized resources without leaking Android Context into state holders. */
interface StringProvider {
    fun get(resId: Int, vararg args: Any): String
}

/** Small typed result used by platform boundaries. */
sealed interface SettingsResult<out T> {
    data class Ok<T>(val value: T) : SettingsResult<T>
    data class Err(val code: String, val detail: String = "") : SettingsResult<Nothing>

    fun valueOrNull(): T? = (this as? Ok)?.value
    val isOk: Boolean get() = this is Ok
}

/** Cross-feature engine lifecycle events; features refresh only their own slice. */
sealed interface AppEvent {
    data object EngineReady : AppEvent
    data object EngineFailed : AppEvent
    data object ProfileChanged : AppEvent
}

class AppEventBus {
    private val _events = MutableSharedFlow<AppEvent>(
        replay = 1,
        extraBufferCapacity = 8
    )
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    fun emit(event: AppEvent) {
        _events.tryEmit(event)
    }
}
