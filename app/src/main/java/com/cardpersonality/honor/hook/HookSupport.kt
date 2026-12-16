package com.cardpersonality.honor.hook

import com.cardpersonality.honor.hook.api.MethodHook

/** Shared helper: install a hook and log/track it, never throwing. */
internal fun hookLogged(
    label: String,
    block: () -> MethodHook.Unhook?,
): MethodHook.Unhook? {
    return try {
        val h = block()
        if (h != null) HLog.i("hooked $label") else HLog.w("hook target not found: $label")
        h
    } catch (t: Throwable) {
        HLog.e("hook failed: $label", t)
        null
    }
}

/** Convenience wrapper for an after-call hook with full fail-open protection. */
internal fun safeAfter(
    label: String,
    body: (MethodHook.MethodHookParam) -> Unit,
): MethodHook = object : MethodHook() {
    override fun afterHookedMethod(param: MethodHookParam?) {
        if (param == null) return
        try {
            body(param)
        } catch (t: Throwable) {
            HLog.e("$label after-hook error", t)
        }
    }
}

