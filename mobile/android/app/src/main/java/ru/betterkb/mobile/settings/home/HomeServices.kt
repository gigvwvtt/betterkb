package ru.betterkb.mobile.settings.home

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import ru.betterkb.mobile.BetterKbService
import ru.betterkb.mobile.settings.core.SettingsLogger

data class ImeChecks(val detectedEnabled: Boolean, val selected: Boolean)

interface ImeStatusProvider {
    fun checks(): ImeChecks
    fun observe(onChange: () -> Unit): AutoCloseable?
}

class AndroidImeStatusProvider(
    private val app: Application,
    private val logger: SettingsLogger
) : ImeStatusProvider {
    override fun checks(): ImeChecks =
        try {
            checksInternal()
        } catch (ignored: Exception) {
            logger.event("ime.checks_failed", "reason=exception")
            ImeChecks(false, false)
        }

    private fun checksInternal(): ImeChecks {
        val pkg = app.packageName
        val serviceClass = BetterKbService::class.java.name
        var detected = false
        try {
            val imm = app.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val installed: List<InputMethodInfo>? = imm?.enabledInputMethodList
            if (installed != null) {
                for (info in installed) {
                    if (isOurImeInfo(info, pkg, serviceClass)) {
                        detected = true
                        break
                    }
                }
            }
        } catch (ex: Exception) {
            logger.event("ime.enabled_list_failed", "reason=exception")
        }
        if (!detected) {
            try {
                val enabled = Settings.Secure.getString(app.contentResolver,
                    Settings.Secure.ENABLED_INPUT_METHODS)
                if (enabled != null) {
                    for (id in enabled.split(':')) {
                        if (ReadinessModel.matchesIme(pkg, serviceClass, id)) {
                            detected = true
                            break
                        }
                    }
                }
            } catch (ex: Exception) {
                logger.event("ime.enabled_secure_failed", "reason=exception")
            }
        }
        val selected = try {
            val current = Settings.Secure.getString(app.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD)
            ReadinessModel.matchesIme(pkg, serviceClass, current)
        } catch (ex: Exception) {
            logger.event("ime.current_failed", "reason=exception")
            false
        }
        return ImeChecks(detected, selected)
    }

    private fun isOurImeInfo(info: InputMethodInfo?, pkg: String, serviceClass: String): Boolean {
        if (info == null) return false
        if (pkg != info.packageName) return false
        val service = info.serviceName
        if (serviceClass == service) return true
        if (!service.isNullOrEmpty() &&
            ReadinessModel.matchesIme(pkg, serviceClass, "$pkg/$service")) return true
        return ReadinessModel.matchesIme(pkg, serviceClass, info.id)
    }

    override fun observe(onChange: () -> Unit): AutoCloseable? =
        try {
            val handler = Handler(Looper.getMainLooper())
            val observer = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    onChange.invoke()
                }
            }
            val resolver: ContentResolver = app.contentResolver
            resolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS),
                false, observer)
            resolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                false, observer)
            object : AutoCloseable {
                override fun close() {
                    try {
                        resolver.unregisterContentObserver(observer)
                    } catch (ignored: Exception) {
                    }
                }
            }
        } catch (ignored: Exception) {
            logger.event("ime.observer_failed", "reason=exception")
            null
        }
}
