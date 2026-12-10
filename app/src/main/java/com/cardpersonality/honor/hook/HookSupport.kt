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

/**
 * Round-37 (Honor Wallet 11.0.4.300): obfuscation rotated the home/swipe/detail helper class
 * names while keeping method names and stable Android/Honor parameter types. Direct legacy class
 * lookup still succeeds on some names (they are reused for unrelated classes), so the predicate
 * fails there; try the alias chain derived from the 11.0.4.300 fingerprint before giving up.
 *
 * Method selection itself is always signature-predicate based at runtime (parameter/return types),
 * so aliases only supply candidate class names and never bypass the structural checks.
 */
private val WALLET_CLASS_ALIASES: Map<String, List<String>> = mapOf(
    "nn0" to listOf("dn0"),
    "z79" to listOf("b99"),
    "la8" to listOf("rb8"),
    "ia8" to listOf("ob8"),
    "nh5" to listOf("pi5"),
    "mv1" to listOf("kv1"),
    "pi3" to listOf("jj3"),
    "hv1" to listOf("gv1"),
    "to6" to listOf("op6"),
    "v8a" to listOf("x9a"),
    "ml1" to listOf("il1"),
    "hp1" to listOf("ep1"),
    "ff0" to listOf("ld3", "ye0"),
    "rc3" to listOf("ye0", "ld3"),
    "jg" to listOf(),
)

private fun findOnClassChain(
    cl: ClassLoader,
    className: String,
    predicate: (java.lang.reflect.Method) -> Boolean,
): java.lang.reflect.Method? {
    return try {
        var cls: Class<*>? = Class.forName(className, false, cl)
        var depth = 0
        while (cls != null && depth < 8) {
            cls.declaredMethods.firstOrNull(predicate)?.let { method ->
                method.isAccessible = true
                HLog.i("found method on ${cls!!.name}: ${method.name}(${method.parameterTypes.joinToString(",") { it.name }})")
                return method
            }
            cls = cls.superclass
            depth++
        }
        null
    } catch (t: Throwable) {
        HLog.w("class lookup failed: $className (${t.javaClass.simpleName}: ${t.message})")
        null
    }
}

/**
 * Finds a method by predicate inside a wallet class, walking superclasses too
 * (some app adapters inherit bind methods instead of declaring them). Legacy obfuscated class
 * names are tried first, then the 11.0.4.300 alias chain.
 */
internal fun findWalletMethod(
    cl: ClassLoader,
    className: String,
    predicate: (java.lang.reflect.Method) -> Boolean,
): java.lang.reflect.Method? {
    findOnClassChain(cl, className, predicate)?.let { return it }
    val aliases = WALLET_CLASS_ALIASES[className] ?: emptyList()
    for (alias in aliases) {
        val found = findOnClassChain(cl, alias, predicate)
        if (found != null) {
            HLog.i("hook alias mapped: $className -> $alias (${found.name})")
            return found
        }
    }
    return null
}
