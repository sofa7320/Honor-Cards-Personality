package io.github.ohmynfccard

import android.app.Application
import android.os.Handler
import android.os.Looper
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Application entry that tracks whether LSPosed has bound its [XposedService].
 *
 * libxposed-service merges `io.github.libxposed.service.XposedProvider` (authority
 * `<applicationId>.XposedService`) into the manifest; LSPosed delivers the framework binder to
 * that provider only when it is running and this module is enabled. [onServiceBind] /
 * [onServiceDied] are therefore the authoritative module-activation signal.
 *
 * `FaceProvider`'s `ping` cannot be used for this: it lives in this same app process and answers
 * even when LSPosed never loaded the module into any wallet process.
 */
class OhMyNfcCardApplication : Application(), XposedServiceHelper.OnServiceListener {

    override fun onCreate() {
        super.onCreate()
        try { XposedServiceHelper.registerListener(this) } catch (_: Throwable) {}
    }

    override fun onServiceBind(service: XposedService) {
        xposedService = service
        dispatchServiceState(service)
    }

    override fun onServiceDied(service: XposedService) {
        xposedService = null
        dispatchServiceState(null)
    }

    /** Service callbacks may arrive on a binder thread; UI state is always updated on main. */
    private fun dispatchServiceState(service: XposedService?) {
        val dispatch = {
            for (listener in serviceStateListeners) {
                if (listener in serviceStateListeners) {
                    try { listener.onServiceStateChanged(service) } catch (_: Throwable) {}
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch()
        } else {
            mainHandler.post(dispatch)
        }
    }

    interface ServiceStateListener {
        fun onServiceStateChanged(service: XposedService?)
    }

    companion object {
        private val mainHandler = Handler(Looper.getMainLooper())
        private val serviceStateListeners = CopyOnWriteArraySet<ServiceStateListener>()

        @Volatile
        var xposedService: XposedService? = null
            private set

        val isActivated: Boolean
            get() = xposedService != null

        fun addServiceStateListener(
            listener: ServiceStateListener,
            notifyImmediately: Boolean = true,
        ) {
            serviceStateListeners.add(listener)
            if (notifyImmediately) {
                try { listener.onServiceStateChanged(xposedService) } catch (_: Throwable) {}
            }
        }

        fun removeServiceStateListener(listener: ServiceStateListener) {
            serviceStateListeners.remove(listener)
        }
    }
}
