package io.github.ohmynfccard.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.ohmynfccard.OhMyNfcCardApplication
import io.github.libxposed.service.XposedService

/**
 * Observes whether LSPosed has bound its [XposedService] to this module app.
 *
 * `null` means the module is not activated (or the framework is unavailable); the service
 * binding is updated live via [OhMyNfcCardApplication.addServiceStateListener].
 */
@Composable
fun rememberXposedService(): XposedService? {
    var current by remember { mutableStateOf(OhMyNfcCardApplication.xposedService) }
    DisposableEffect(Unit) {
        val listener = object : OhMyNfcCardApplication.ServiceStateListener {
            override fun onServiceStateChanged(service: XposedService?) {
                current = service
            }
        }
        OhMyNfcCardApplication.addServiceStateListener(listener, notifyImmediately = true)
        onDispose { OhMyNfcCardApplication.removeServiceStateListener(listener) }
    }
    return current
}
