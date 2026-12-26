package io.github.ohmynfccard.hook.oppo

import io.github.ohmynfccard.BuildConfig
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.LspLogCollector
import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.api.MethodHook
import io.github.ohmynfccard.hook.hookLogged
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge
import org.json.JSONArray
import org.json.JSONObject
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.matchers.MethodMatcher
import java.util.concurrent.atomic.AtomicLong

// ===== 计数与诊断 =====

internal fun HookState.attemptHook(label: String, block: () -> MethodHook.Unhook?): MethodHook.Unhook? {
    attemptedHooks.incrementAndGet()
    val unhook = try {
        hookLogged(label) { block() }
    } catch (_: Throwable) {
        null
    }
    if (unhook != null) {
        installedHooks.incrementAndGet()
        installedLabels.add(label)
    } else {
        recordMiss(label, null)
    }
    return unhook
}

internal fun HookState.recordMiss(target: String, t: Throwable?) {
    if (missedTargets.size < 80) missedTargets.add(target)
    val detail = if (t != null) "$target (${t.javaClass.simpleName})" else target
    HLog.lim("oppo_miss", 50) { "OPPO target missing: $detail" }
    OppoBridge.oplog("oppo", "hook-miss", detail)
}

internal fun HookState.bumpSource(source: String) {
    faceSource.getOrPut(source) { AtomicLong(0L) }.incrementAndGet()
}

internal fun HookState.noteReplace(identity: io.github.ohmynfccard.hook.CardIdentity, label: String) {
    val n = replaceCount.incrementAndGet()
    val safeKey = HLog.maskKey(identity.fileKey)
    HLog.limWithSummary("oppo_replace_$safeKey", 8) {
        "OPPO face replace $label: $safeKey (n=$n)"
    }
    if (n <= MAX_URL_LOGS) {
        OppoBridge.oplog("oppo", "face-applied", "$safeKey via=$label")
    }
}

internal fun HookState.buildEngineStateJson(): String {
    return try {
        val sources = JSONObject()
        for ((k, v) in faceSource) sources.put(k, v.get())
        JSONObject()
            .put("walletPackage", walletPackage)
            .put("installed", installed)
            .put("armed", armed)
            .put("installedCount", installedHooks.get())
            .put("attemptedCount", attemptedHooks.get())
            .put("observedUrls", urlToIdentity.size)
            .put("cardCount", detected.size)
            .put("replaceCount", replaceCount.get())
            .put("pairCount", pairCount.get())
            .put("captureCount", captureCount.get())
            .put("viewCaptureCount", viewCaptureAttempts.get())
            .put("widgetHits", widgetHits.get())
            .put("fileReplacements", fileReplacements.get())
            .put("recordedModels", recordedModels.get())
            .put("bridgeMode", "provider")
            .put("observedModels", observedModels.get())
            .put("reportedCards", reportedCards.get())
            .put("sentCards", sentCardKeys.size)
            .put("probesSource", "hooks")
            .put("skippedNoIdentity", skippedNoIdentity.get())
            .put("skipPlaceholder", skipPlaceholder.get())
            .put("lastHookReportAt", lastHookReportAt)
            .put("processName", processName)
            .put("isMainProcess", isMainProcess)
            .put("classLoaderName", classLoaderName)
            .put("heartbeatSent", heartbeatSent)
            .put("missedCount", missedTargets.size)
            .put("classProbes", probeClasses(null))
            .put("engineVersion", "r19")
            .put("moduleVersion", BuildConfig.VERSION_NAME)
            .put("faceSource", sources)
            .put("missed", JSONArray(missedTargets.toList()))
            .toString()
    } catch (_: Throwable) {
        "{}"
    }
}

/**
 * 通过回环桥实现的可靠 haertbeat
 */
internal fun HookState.installApplicationHook(cl: ClassLoader) {
    // 不需要 Hook Application#onCreate
}
internal fun HookState.sendHeartbeat(reason: String) {
    try {
        OppoBridge.sendHello(reason)
    } catch (_: Throwable) {
    }
}

/**
 *  classProbes 由真正安装成功的 Hook 推导
 */
internal fun HookState.probeClasses(cl: ClassLoader?): String {
    val probes = JSONObject()
    probes.put("CircleNetworkImageView", installedLabels.any { it.startsWith("cniv:") })
    probes.put("NfcCard", installedLabels.any { it.startsWith("model:") })
    probes.put("FinBigCardFaceView", installedLabels.any { it.startsWith("container:") })
    probes.put("CardCoverSettingUtil", installedLabels.any { it.startsWith("he:") || it.startsWith("he2:") })
    probes.put("EntranceCard", installedLabels.any { it.startsWith("entrance:") || it.startsWith("localimg:") })
    probes.put("probesSource", "hooks")
    return probes.toString()
}

/** 证明每个进程都已注入 */
internal fun HookState.startHeartbeatLoop() {
    try {
        mainHandler.postDelayed(object : Runnable {
            override fun run() {
                try {
                    sendHeartbeat("periodic")
                } catch (_: Throwable) {
                }
                try {
                    // 每第 4 tick 推送一次自行采集的 LSPosed / 模块日志
                    if (lspLogTick.incrementAndGet() % 4L == 1L) {
                        worker.execute {
                            val text = LspLogCollector.collect()
                            if (text.isNotBlank()) OppoBridge.sendLspLog(processName, text)
                        }
                    }
                } catch (_: Throwable) {
                }
                try {
                    mainHandler.postDelayed(this, 15_000L)
                } catch (_: Throwable) {
                }
            }
        }, 15_000L)
    } catch (_: Throwable) {
    }
}

/**
 * 反优化调用方
 * 
 * ART 会把单行方法体内联进调用方，导致被 Hook 的被调方从已编译调用方中根本不执行
 * deoptimize callers 可强制恢复真实调用，否则逐卡观测会不完整且不稳定
 */
internal fun HookState.deoptimizeHookCallers(cl: ClassLoader) {
    worker.execute {
        var bridge: DexKitBridge? = null
        try {
            val module = HookBridge.module ?: return@execute
            val apk = Regex("zip file \"([^\"]+)\"").find(classLoaderName)?.groupValues?.get(1)
                ?: return@execute
            System.loadLibrary("dexkit")
            bridge = DexKitBridge.create(apk)
            var count = 0
            var failed = 0
            val members = HookBridge.hookedExecutables.sortedBy { deoptPriority(it.declaringClass.name) }
            for (member in members) {
                if (count >= MAX_DEOPTIMIZE) break
                val data = try {
                    bridge.findMethod(
                        FindMethod.create().matcher(
                            MethodMatcher.create()
                                .declaredClass(member.declaringClass.name)
                                .name(member.name)
                                .paramTypes(*member.parameterTypes.map { it.name }.toTypedArray()),
                        ),
                    ).singleOrNull()
                } catch (_: Throwable) {
                    null
                } ?: continue
                for (caller in data.callers) {
                    if (count >= MAX_DEOPTIMIZE) break
                    try {
                        if (module.deoptimize(caller.getMethodInstance(cl))) count++ else failed++
                    } catch (_: Throwable) {
                        failed++
                    }
                }
            }
            HLog.i("OPPO deoptimize callers: ok=$count failed=$failed cap=$MAX_DEOPTIMIZE")
            OppoBridge.oplog("oppo", "deopt", "callers=$count failed=$failed")
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "deopt-fail", t.javaClass.simpleName)
        } finally {
            try {
                bridge?.close()
            } catch (_: Throwable) {
            }
        }
    }
}

private fun deoptPriority(className: String): Int = when {
    className.contains("NfcCard") || className.contains("EntranceCard") ||
        className.contains("PayCardInfo") || className.contains("CardDetailRsp") ||
        className.contains("CarInfo") ||
        className.contains("CardInfo") || className.contains("VerifyIssuer") ||
        className.contains("BackupCard") -> 0
    className.contains("CircleNetworkImageView") -> 1
    className.contains("Fin") -> 2
    else -> 3
}
