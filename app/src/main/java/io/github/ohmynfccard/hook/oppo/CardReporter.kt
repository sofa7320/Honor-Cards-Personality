package io.github.ohmynfccard.hook.oppo

import android.view.View
import io.github.ohmynfccard.data.CardBalance
import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.Wallets
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge
import org.json.JSONArray
import org.json.JSONObject

// ===== 身份查找 =====

internal fun HookState.lookupIdentity(view: View?, url: String): CardIdentity? {
    // RecyclerView 会复用视图，优先按 URL 查找
    val norm = normalizeUrl(url)
    val byUrl = (if (norm != null) urlToIdentity[norm] else null) ?: urlToIdentity[url]
    if (byUrl != null) {
        if (view != null) viewToIdentity[view] = byUrl
        return byUrl
    }
    return if (view != null) viewToIdentity[view] else null
}

// ===== 卡片记录与上报 =====

/**
 * 过滤占位卡。银行卡/信用卡记录可能在推导出卡号/AID 之前合法地上报
 * identity=-1（见 identityOf），所以仅有 -1/0 不再足以丢弃一张卡——否则部分 OPPO 机型上
 * 银行卡会消失。
 */
internal fun isPlaceholderCard(identity: CardIdentity, faceUrl: String?, name: String): Boolean {
    val label = name.ifBlank { identity.name }.trim()
    if (label.contains("添加")) return true
    val id = identity.id.trim()
    val idPlaceholder = id.isEmpty() || id == "-1" || id == "0"
    if (!idPlaceholder) return false
    if (identity.type == "transit") return true
    return faceUrl.isNullOrBlank() && label.length <= 2
}

internal fun HookState.recordCard(identity: CardIdentity, faceUrl: String?, name: String = "", balance: CardBalance? = null) {
    // 只有主进程可以上报卡片
    // 子进程上报会把名称翻回默认值，并把本地自定义路径换回远程默认地址
    if (!isMainProcess) return
    if (isPlaceholderCard(identity, faceUrl, name)) {
        skipPlaceholder.incrementAndGet()
        return
    }
    // 同一张实体卡不能以两个类型族同时出现
    for ((k, v) in detected) {
        if (v.optString("identity") == identity.id && v.optString("type") != identity.type) {
            detected.remove(k)
            OppoBridge.oplog(
                "oppo", "dedupe-type",
                "keep=${identity.type} drop=${v.optString("type")} card=${HLog.maskKey(identity.fileKey)}",
            )
        }
    }
    if (pairCount.get() == 0L) pairCount.incrementAndGet()
    val key = Wallets.configKey(walletPackage, identity.fileKey)
    val normUrl = dedupeUrl(faceUrl)
    val normName = name.ifBlank { identity.name }.trim()
    var duplicateKey: String? = null
    var duplicate: JSONObject? = null
    if (normUrl != null) {
        for ((k, v) in detected) {
            if (k == key) continue
            if (v.optString("type") != identity.type) continue
            val otherUrl = dedupeUrl(v.optString("faceUrl", ""))
            if (otherUrl != null && otherUrl == normUrl) {
                duplicateKey = k
                duplicate = v
                break
            }
        }
    }
    if (duplicate != null && duplicateKey != null) {
        val oldIdentity = duplicate.optString("identity")
        val keepNew = isAidIdentity(identity.id) && !isAidIdentity(oldIdentity)
        if (keepNew) {
            detected.remove(duplicateKey)
            OppoBridge.oplog(
                "oppo",
                "dedupe",
                "keep=${HLog.maskKey(identity.fileKey)} drop=${HLog.maskKey("${identity.type}:$oldIdentity")}",
            )
        } else {
            // 合并到优先保留 AID 的记录，并更新它当前的卡面/名称/余额
            try {
                duplicate.put("lastSeen", System.currentTimeMillis())
                if (!name.isBlank()) duplicate.put("name", name)
                if (faceUrl != null) duplicate.put("faceUrl", faceUrl)
                if (balance != null) duplicate.put("balance", balance.toJson())
                detected[duplicateKey] = duplicate
            } catch (_: Throwable) {
            }
            OppoBridge.oplog(
                "oppo",
                "dedupe",
                "keep=${HLog.maskKey("${identity.type}:$oldIdentity")} drop=${HLog.maskKey(identity.fileKey)}",
            )
            reportIfDue()
            return
        }
    }
    try {
        val o = JSONObject()
            .put("type", identity.type)
            .put("identity", identity.id)
            .put("name", normName)
            .put("subtitle", "")
            .put("lastSeen", System.currentTimeMillis())
            .put("appElementIds", JSONArray())
            .put("wallet", walletPackage)
            .put("walletKind", Wallets.kindOf(walletPackage))
            .put("walletLabel", Wallets.labelOf(walletPackage))
        if (balance != null) o.put("balance", balance.toJson())
        if (faceUrl != null) o.put("faceUrl", faceUrl) else o.put("faceUrl", JSONObject.NULL)
        detected[key] = o
        reportIfDue()
    } catch (_: Throwable) {
    }
}

private fun isAidIdentity(id: String): Boolean {
    val v = id.trim().uppercase()
    if (v.length < 10) return false
    if (v.startsWith("A0000006")) return true
    return v.firstOrNull()?.isLetter() == true && v.count { it.isDigit() } >= 6
}

internal fun HookState.reportIfDue() {
    val now = System.currentTimeMillis()
    val last = lastReportAt.get()
    if (now - last < 10_000L) return
    if (!lastReportAt.compareAndSet(last, now)) return
    if (detected.isEmpty()) return
    try {
        sendAllDetected()
    } catch (_: Throwable) {
    }
}

/** 发送完整的已识别卡片快照 */
internal fun HookState.sendAllDetected() {
    if (!isMainProcess) return
    val arr = JSONArray()
    for (o in detected.values) arr.put(o)
    OppoBridge.sendCards(arr.toString())
    sentCardKeys.addAll(detected.keys)
    reportedCards.set(sentCardKeys.size.toLong())
    lastHookReportAt = System.currentTimeMillis()
    sendHeartbeat("hook-report")
}

/** 重置节流并立即推送全部卡片 */
internal fun HookState.pushAllNow() {
    try {
        lastReportAt.set(0L)
        sendAllDetected()
    } catch (_: Throwable) {
    }
}

/** 给桥接 REQ_CARDS 拉取协议的完整已识别卡片快照 */
internal fun HookState.buildCardsJson(): String {
    return try {
        val arr = JSONArray()
        for (o in detected.values) arr.put(o)
        arr.toString()
    } catch (_: Throwable) {
        "[]"
    }
}
