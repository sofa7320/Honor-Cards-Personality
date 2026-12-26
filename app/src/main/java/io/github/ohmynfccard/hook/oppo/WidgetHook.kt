package io.github.ohmynfccard.hook.oppo

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.api.MethodHook
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge

// ===== 控件 Hook =====

internal fun HookState.hookNetworkImageViews(cl: ClassLoader) {
    val cls = try {
        Class.forName("com.finshell.finui.widget.imageview.CircleNetworkImageView", false, cl)
    } catch (t: Throwable) {
        recordMiss("class:CircleNetworkImageView", t)
        return
    }
    var installedMethods = 0
    for (method in cls.declaredMethods) {
        if (method.name !in CNIV_NAMES) continue
        if (method.parameterCount < 1) continue
        if (method.parameterTypes[0] != String::class.java) continue
        installedMethods++
        val unhook = attemptHook("cniv:${method.name}/${method.parameterCount}") {
            method.isAccessible = true
            HookBridge.hookMethod(method, object : MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam?) {
                    try {
                        param ?: return
                        handleWidgetCall(param)
                    } catch (_: Throwable) {
                    }
                }
            })
        }
        if (unhook != null) handles.add(unhook)
    }
    if (installedMethods == 0) recordMiss("methods:CNIV", null)
    OppoBridge.oplog("oppo", "cniv-hooks", "methods=$installedMethods")
}

internal fun HookState.hookContainers(cl: ClassLoader) {
    for ((className, methodNames) in CONTAINER_METHODS) {
        try {
            val cls = Class.forName(className, false, cl)
            var count = 0
            for (method in cls.declaredMethods) {
                if (method.name !in methodNames) continue
                if (method.parameterCount < 1) continue
                if (method.parameterTypes[0] != String::class.java) continue
                count++
                val unhook = attemptHook("container:${className.substringAfterLast('.')}#${method.name}") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, object : MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam?) {
                            try {
                                param ?: return
                                handleWidgetCall(param)
                            } catch (_: Throwable) {
                            }
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
            if (count == 0) recordMiss("methods:$className", null)
        } catch (t: Throwable) {
            recordMiss("container:$className", t)
        }
    }
}

/**
 * 遍历每个 String 参数，若能解析为已配置的 OPPO 卡片，就替换为钱包侧 file:// 卡面
 * 若卡片没有自定义卡面，则为真正的卡面视图安排原图快照
 */
internal fun HookState.handleWidgetCall(param: MethodHook.MethodHookParam) {
    val args = param.args
    if (args.isEmpty()) return
    val host = param.thisObject
    val hostView = host as? View
    val isFace = isCardFace(host, hostView)
    var replacedAny = false
    for (i in args.indices) {
        val url = args[i] as? String ?: continue
        if (url.isEmpty()) continue
        if (url.startsWith("file://")) continue
        val identity = lookupIdentity(hostView, url) ?: continue
        // 登记仍在使用的视图
        if (hostView != null) viewToLastUrl[hostView] = url
        val replacement = resolveReplacement(identity, url)
        if (replacement != null) {
            args[i] = replacement
            replacedAny = true
            bumpSource("file")
            fileReplacements.incrementAndGet()
            noteReplace(identity, "widget#${(host?.javaClass?.simpleName ?: "?")}")
            if (isFace) widgetHits.incrementAndGet()
            val reportUrl = localCustomFace[identity.fileKey] ?: sanitizedFaceUrl(url)
            recordCard(identity, reportUrl, urlMeta[url]?.name ?: "", urlMeta[url]?.balance)
        } else if (isFace) {
            if (OppoBridge.resolveFace(identity) == null) {
                val captureView = (hostView as? ImageView) ?: innerFaceView(host)
                if (captureView != null) {
                    scheduleCapture(captureView, identity, "widget")
                    scheduleViewFaceCapture(captureView, identity, "widget")
                } else {
                    // 抓取渲染后的容器/根视图，或读取 Bitmap 字段
                    scheduleRootCapture(hostView ?: (host as? View), identity, "widget-root")
                }
            }
        }
    }
    if (replacedAny) {
        if (hostView != null) {
            val identity = lookupIdentity(hostView, "")
            if (identity != null) viewToIdentity[hostView] = identity
        }
    }
}

private fun HookState.isCardFace(target: Any?, view: View?): Boolean {
    if (target != null && target.javaClass.name in CARD_FACE_CONTAINERS) return true
    var current: View? = view
    var depth = 0
    while (current != null && depth < 8) {
        if (current.javaClass.name in CARD_FACE_CONTAINERS) return true
        current = current.parent as? View
        depth++
    }
    return false
}

internal fun innerFaceView(host: Any?): ImageView? {
    if (host is ImageView) return host
    val view = host as? View ?: return null
    for (name in listOf("card_img", "iv_card_img", "smallCardFaceView", "nfc_consume_card_img")) {
        try {
            val id = view.resources.getIdentifier(name, "id", view.context.packageName)
            if (id != 0) (view.findViewById<View>(id) as? ImageView)?.let { return it }
        } catch (_: Throwable) {
        }
    }
    return findFirstImageView(view)
}

private fun findFirstImageView(root: View): ImageView? {
    if (root is ImageView) return root
    if (root is ViewGroup) {
        for (i in 0 until root.childCount) {
            findFirstImageView(root.getChildAt(i))?.let { return it }
        }
    }
    return null
}

// ===== 钱包侧文件替换 =====

/**
 * 本地替换钱包侧文件
 * 
 * 面板通过 bridge 推送渲染好的卡面，钱包把它们存到 files/ohmynfccard/faces/
 * 此处把 URL 参数换成该本地 file:// 路径
 */
internal fun HookState.resolveReplacement(identity: CardIdentity, url: String): String? {
    return try {
        val face = OppoBridge.resolveFace(identity) ?: OppoBridge.resolveFaceByUrl(url)
        if (face == null) {
            OppoBridge.oplog("oppo", "replace-miss", "id=${sha256Hex(identity.id).take(10)} url=${maskUrl(url)}")
            return null
        }
        bumpSource("file")
        OppoBridge.oplog(
            "oppo",
            "replace-hit",
            "id=${sha256Hex(identity.id).take(10)} keyHash=${sha256Hex(face.fileKey).take(12)}",
        )
        "file://" + face.file.absolutePath
    } catch (t: Throwable) {
        OppoBridge.oplog("oppo", "file-replace-fail", t.javaClass.simpleName)
        null
    }
}
