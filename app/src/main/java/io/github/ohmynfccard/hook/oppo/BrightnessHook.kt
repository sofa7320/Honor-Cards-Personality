package io.github.ohmynfccard.hook.oppo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.api.MethodHook
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge

// ===== H-E 亮度 =====

internal fun HookState.hookBrightnessLoader(cl: ClassLoader) {
    if (!BRIGHTNESS_SYNC_HOOK_ENABLED) return
    for (className in listOf(
        "com.finshell.finui.utils.CardCoverSettingUtil\$Companion",
        "com.finshell.finui.utils.CardCoverSettingUtil",
    )) {
        try {
            val cls = Class.forName(className, false, cl)
            // 5.52：(Context,String)；5.53：(Context,String,int,int)。按方法名 + 第 1 个
            // String 参数 + Bitmap 返回值匹配，绝不按参数个数匹配。合成的 $default 包装
            // 会委托到真实方法，所以 Hook 真实方法即可覆盖两条调用路径。
            val methods = cls.declaredMethods.filter {
                it.name == "loadBitmapSync" && it.parameterCount >= 2 &&
                    it.parameterTypes[1] == String::class.java &&
                    it.returnType == Bitmap::class.java
            }
            for (method in methods) {
                val unhook = attemptHook("he:$className#loadBitmapSync") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, object : MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam?) {
                            try {
                                val url = param?.args?.getOrNull(1) as? String ?: return
                                val bitmap = customBitmap(url) ?: return
                                param.result = bitmap
                            } catch (_: Throwable) {
                            }
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
        } catch (_: Throwable) {
        }
    }
}

internal fun HookState.hookBrightnessFetch(cl: ClassLoader) {
    for (className in listOf(
        "com.finshell.finui.utils.CardCoverSettingUtil",
        "com.finshell.finui.utils.CardCoverSettingUtil\$Companion",
    )) {
        try {
            val cls = Class.forName(className, false, cl)
            val methods = cls.declaredMethods.filter { it.name.startsWith("fetchBrightnessUnderTextView") }
            for (method in methods) {
                val stringIndex = method.parameterTypes.indexOf(String::class.java)
                if (stringIndex < 0) continue
                val unhook = attemptHook("he2:$className#${method.name}") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, object : MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam?) {
                            try {
                                val url = param?.args?.getOrNull(stringIndex) as? String ?: return
                                val identity = lookupIdentity(null, url) ?: return
                                val replacement = resolveReplacement(identity, url) ?: return
                                param.args[stringIndex] = replacement
                            } catch (_: Throwable) {
                            }
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
            if (methods.isNotEmpty()) return
        } catch (_: Throwable) {
        }
    }
}

internal fun HookState.customBitmap(url: String): Bitmap? {
    val identity = lookupIdentity(null, url) ?: return null
    val face = OppoBridge.resolveFace(identity) ?: OppoBridge.resolveFaceByUrl(url) ?: return null
    val key = face.fileKey + "@" + face.version
    bitmapCache[key]?.let { if (!it.isRecycled) return it }
    return try {
        val bytes = face.file.readBytes()
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        bitmapCache[key] = bitmap
        bitmap
    } catch (_: Throwable) {
        null
    }
}
