package io.github.ohmynfccard.hook

import android.util.Log
import io.github.ohmynfccard.hook.api.HookBridge

/**
 * Logging helper for the wallet process.
 *
 * Everything is best-effort: a logging failure must never take the wallet down.
 * Lines are written both to logcat (tag OH_MY_NFC_CARD) and to the LSPosed log
 * (HookBridge.log) so the verifier can read them without root filtering.
 */
object HLog {
    const val TAG = "OH_MY_NFC_CARD"
    const val ALIVE = "OH_MY_NFC_CARD_ALIVE"

    /** Log-safe face key (`[wallet|]type:****<last4>`); raw card identities must never be logged. */
    fun maskKey(fileKey: String): String = io.github.ohmynfccard.data.OpLog.maskKey(fileKey)

    /** Log-safe URL: length + host + short hash, never query/path values. */
    fun maskUrl(raw: String?): String = io.github.ohmynfccard.data.OpLog.maskUrl(raw)

    private val counters = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun i(msg: String) {
        try {
            Log.i(TAG, msg)
        } catch (_: Throwable) {
        }
        try {
            HookBridge.log("$TAG $msg")
        } catch (_: Throwable) {
        }
    }

    fun w(msg: String, t: Throwable? = null) {
        try {
            if (t != null) Log.w(TAG, msg, t) else Log.w(TAG, msg)
        } catch (_: Throwable) {
        }
        try {
            if (t != null) HookBridge.log("$TAG WARN $msg :: $t") else HookBridge.log("$TAG WARN $msg")
        } catch (_: Throwable) {
        }
    }

    fun e(msg: String, t: Throwable? = null) {
        try {
            if (t != null) Log.e(TAG, msg, t) else Log.e(TAG, msg)
        } catch (_: Throwable) {
        }
        try {
            if (t != null) HookBridge.log("$TAG ERROR $msg :: $t") else HookBridge.log("$TAG ERROR $msg")
        } catch (_: Throwable) {
        }
    }

    /** Emits at most [max] lines per [key] to keep logcat readable on hot paths. */
    fun lim(key: String, max: Int = 20, msg: () -> String) {
        val n = counters.merge(key, 1) { a, _ -> a + 1 } ?: 1
        if (n <= max) i(msg())
    }

    /** Emits the first [max] lines per [key], then one summary line when suppressed. */
    fun limWithSummary(key: String, max: Int = 20, msg: () -> String) {
        val n = counters.merge(key, 1) { a, _ -> a + 1 } ?: 1
        if (n <= max) {
            i(msg())
        } else if (n == max + 1) {
            i("$key: further lines suppressed")
        }
    }
}
