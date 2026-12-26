package io.github.ohmynfccard.hook.oppo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.View
import io.github.ohmynfccard.hook.FaceCapture
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.ProviderClient
import io.github.ohmynfccard.hook.oppo.bridge.FaceServer
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge

/**
 * 欧加系钱包卡面引擎 v1
 * 适配 5.52.0 ~ 5.53.0
 *
 *  - 控件 Hook
 *    显式方法名 Hook CircleNetworkImageView 的 String 加载方法 Fin* 容器 setter
 *    能解析为已配置卡片的 String 参数都会替换成钱包私有 filesDir 内的 file:// 路径，由钱包自己的 Glide 加载
 *
 *  - 模型 getter
 *    记录 url -> (aid/appCode/cardType/cardNo、名称、余额) 并上报卡片
 *
 *  - 亮度
 *    CardCoverSettingUtil#loadBitmapSync 在 5.52.0 为 (Context,String)，在 5.53.0 为 (Context,String,int,int)
 *    按方法名 + String 参数 + Bitmap 返回匹配
 *
 *  - 原生自定义卡面
 *    EntranceCard.localImgPath 优先级 + setLocalImgPath 观测
 *
 *  - 诊断
 *    widgetHits/fileReplacements/recordedModels/bridgeMode -> engine_state + OpLog
 *
 * 该文件只保留对外入口与安装编排，各职责实现在同包的扩展文件中
 *   模型观测 -> ModelObserver.kt
 *   控件拦截 -> WidgetHook.kt
 *   卡面图片抓取 -> FaceCaptureHook.kt
 *   卡片上报 -> CardReporter.kt
 *   诊断 -> Diagnostics.kt
 *   共享状态 -> HookState.kt
 */
object OppoFaceHookEngine {
    const val WALLET_PACKAGE = "com.finshell.wallet"

    fun install(classLoader: ClassLoader, processName: String?, walletPackage: String = WALLET_PACKAGE) {
        HookState.installEngine(classLoader, processName, walletPackage)
    }

    fun isArmed(): Boolean = HookState.armed

    fun engineStateJson(): String = HookState.buildEngineStateJson()

    fun forceReportNow() {
        HookState.pushAllNow()
    }

    fun cardsJson(): String = HookState.buildCardsJson()
}

// ================================================================ 安装

internal fun HookState.installEngine(classLoader: ClassLoader, processName: String?, walletPackage: String) {
    if (installed) return
    installed = true
    this.walletPackage = walletPackage
    this.processName = processName ?: ""
    this.classLoaderName = classLoader.toString()
    this.isMainProcess = this.processName.isEmpty() ||
        this.processName == walletPackage ||
        this.processName == "$walletPackage:main"
    try {
        ProviderClient.walletPackage = walletPackage
        // OPPO IPC 回环 socket 桥
        OppoBridge.start(walletPackage) { buildEngineStateJson() }
        OppoBridge.setConfigListener { refreshAll() }
        OppoBridge.setConnectedListener { pushAllNow() }
        OppoBridge.setCardSnapshotSupplier { buildCardsJson() }
        OppoBridge.setCardSnapshotReadySupplier { cardsSnapshotReady }
        FaceServer.start { FaceServer.urlsFromCards(buildCardsJson()) }
        OppoBridge.setOriginalInvalidatedListener { type, id -> FaceCapture.invalidate(type, id) }
        FaceCapture.backend = object : FaceCapture.Backend {
            override fun snapshotNeeded(type: String, id: String): Boolean =
                OppoBridge.originalNeeded(type, id)

            override fun save(type: String, id: String, jpeg: ByteArray): Boolean {
                val ok = OppoBridge.saveOriginal(type, id, jpeg)
                if (ok) OppoBridge.sendOriginal(type, id, jpeg)
                return ok
            }
        }
    } catch (_: Throwable) {
    }
    // 每个进程都安装 Hook 并证明已注入
    try {
        sendHeartbeat("install")
    } catch (_: Throwable) {
    }
    try {
        installApplicationHook(classLoader)
    } catch (_: Throwable) {
    }
    try {
        hookModelGetters(classLoader)          // 模型观测
        hookCardPackageRemoval(classLoader)    // 卡包移除动作
        hookLocalImgSetters(classLoader)       // 原生主题设置/重置观测
        hookEntranceMeta(classLoader)          // 门禁名称/封面的关联
        hookNetworkImageViews(classLoader)     // CNIV String 加载器
        hookContainers(classLoader)            // Fin* 容器
        hookBrightnessLoader(classLoader)      // H-E 亮度
        hookBrightnessFetch(classLoader)       // H-E2 亮度抓取
        ensureRefreshReceiver()
        armed = handles.isNotEmpty()
        HLog.i("OPPO engine r19: armed=$armed hooks=${handles.size} proc=$processName default=$isMainProcess")
        OppoBridge.oplog(
            "oppo",
            "armed",
            "proc=$processName default=$isMainProcess hooks=${handles.size} " +
                "attempted=${attemptedHooks.get()} installed=${installedHooks.get()} " +
                "missed=${missedTargets.size} classProbes=${probeClasses(classLoader)}",
        )
    } catch (t: Throwable) {
        HLog.e("OPPO engine install failed (fail-open)", t)
        OppoBridge.oplog("oppo", "init-fail", t.javaClass.simpleName + ": " + t.message)
    }
    // 打破 ART 对被 Hook 的单行 getter/加载器的内联
    deoptimizeHookCallers(classLoader)
    startHeartbeatLoop()
}

// ===== 配置变更 / 刷新 =====

internal fun HookState.ensureRefreshReceiver() {
    if (configReceiverRegistered) return
    val ctx = ProviderClient.appContext() ?: return
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                refreshAll()
            } catch (_: Throwable) {
            }
        }
    }
    val filter = IntentFilter(CONFIG_CHANGED_ACTION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
    } else {
        @Suppress("UnspecifiedRegisterReceiverFlag")
        ctx.registerReceiver(receiver, filter)
    }
    configReceiverRegistered = true
}

/**
 * CONFIG_CHANGED
 * 清理内存缓存，然后重载所有已登记的视图
 */
internal fun HookState.refreshAll() {
    bitmapCache.clear()
    val entries: List<Pair<View, String>> = try {
        synchronized(viewToLastUrl) {
            viewToLastUrl.entries.mapNotNull { e ->
                val v = e.key
                val u = e.value
                if (v == null || u == null || !v.isAttachedToWindow) null else v to u
            }
        }
    } catch (_: Throwable) {
        emptyList()
    }
    if (!ACTIVE_REFRESH_ENABLED) {
        OppoBridge.oplog("oppo", "refresh", "views=${entries.size} reloaded=0 (active refresh disabled)")
        return
    }
    // Config/PUT 帧到达桥接 RX 线程
    mainHandler.post {
        var reloaded = 0
        for ((view, url) in entries) {
            try {
                if (!view.isAttachedToWindow) continue
                val identity = lookupIdentity(view, url) ?: continue
                val replacement = resolveReplacement(identity, url) ?: continue
                if (callWalletLoad(view, replacement)) reloaded++
            } catch (_: Throwable) {
            }
        }
        OppoBridge.oplog("oppo", "refresh", "views=${entries.size} reloaded=$reloaded")
    }
}

private fun callWalletLoad(view: View, path: String): Boolean {
    return try {
        // CNIV 直接加载
        // 重载 Fin* 容器内部实现的 CircleNetworkImageView
        val target = if (hasStringLoader(view)) view else (innerFaceView(view) ?: return false)
        val method = target.javaClass.methods.firstOrNull {
            (it.name == "setImageUrl" || it.name == "setImageBitmap") &&
                it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
        } ?: return false
        method.invoke(target, path)
        true
    } catch (_: Throwable) {
        false
    }
}

private fun hasStringLoader(view: View): Boolean =
    view.javaClass.methods.any {
        (it.name == "setImageUrl" || it.name == "setImageBitmap") &&
            it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
    }
