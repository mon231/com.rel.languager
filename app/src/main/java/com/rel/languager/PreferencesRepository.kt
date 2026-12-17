package com.rel.languager

import android.content.SharedPreferences
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Single point of access to the Xposed framework service inside the module app.
 *
 * Configuration is stored in framework-managed remote preferences: the hooked processes read
 * the same group read-only via [io.github.libxposed.api.XposedInterface.getRemotePreferences],
 * and every edit is pushed to them over binder without restarting the target apps.
 */
object PreferencesRepository : XposedServiceHelper.OnServiceListener {

    fun interface ServiceStateListener {
        fun onServiceStateChanged(ready: Boolean)
    }

    private val listeners = CopyOnWriteArraySet<ServiceStateListener>()
    private val pendingEdits = mutableListOf<(SharedPreferences) -> Unit>()

    @Volatile
    private var service: XposedService? = null

    /** Must be called once from [LanguagerApp.onCreate]. */
    fun init() {
        XposedServiceHelper.registerListener(this)
    }

    val isReady: Boolean
        get() = service != null

    override fun onServiceBind(service: XposedService) {
        synchronized(this) {
            this.service = service
            val prefs = service.getRemotePreferences(Constants.PREFS_GROUP)
            val queued = pendingEdits.toList()
            pendingEdits.clear()
            queued.forEach { runCatching { it(prefs) } }
        }
        listeners.forEach { it.onServiceStateChanged(true) }
    }

    override fun onServiceDied(service: XposedService) {
        this.service = null
        listeners.forEach { it.onServiceStateChanged(false) }
    }

    fun addListener(listener: ServiceStateListener) {
        listeners.add(listener)
        listener.onServiceStateChanged(isReady)
    }

    fun removeListener(listener: ServiceStateListener) {
        listeners.remove(listener)
    }

    /** Snapshot of all stored preferences, or null while the framework is not connected. */
    fun snapshot(): Map<String, *>? =
        runCatching { service?.getRemotePreferences(Constants.PREFS_GROUP)?.all }.getOrNull()

    /**
     * Runs an editor transaction against the remote preferences. If the framework is not
     * connected yet (or the binder call fails), the transaction is queued in memory and
     * executed once a service is available.
     */
    fun edit(block: SharedPreferences.Editor.() -> Unit) {
        synchronized(this) {
            val current = service
            if (current == null) {
                pendingEdits += { prefs -> prefs.edit().apply(block).apply() }
                return
            }
            val ok = runCatching {
                current.getRemotePreferences(Constants.PREFS_GROUP).edit().apply(block).apply()
            }.isSuccess
            if (!ok) {
                service = null
                pendingEdits += { prefs -> prefs.edit().apply(block).apply() }
            }
        }
    }
}
