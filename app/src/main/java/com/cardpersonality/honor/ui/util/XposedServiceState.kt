package com.cardpersonality.honor.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.cardpersonality.honor.CardPersonalityApplication
import io.github.libxposed.service.XposedService

/**
 * Observes whether LSPosed has bound its [XposedService] to this module app.
 *
 * `null` means the module is not activated (or the framework is unavailable); the service
 * binding is updated live via [CardPersonalityApplication.addServiceStateListener].
 */
@Composable
fun rememberXposedService(): XposedService? {
    var current by remember { mutableStateOf(CardPersonalityApplication.xposedService) }
    DisposableEffect(Unit) {
        val listener = object : CardPersonalityApplication.ServiceStateListener {
            override fun onServiceStateChanged(service: XposedService?) {
                current = service
            }
        }
        CardPersonalityApplication.addServiceStateListener(listener, notifyImmediately = true)
        onDispose { CardPersonalityApplication.removeServiceStateListener(listener) }
    }
    return current
}
