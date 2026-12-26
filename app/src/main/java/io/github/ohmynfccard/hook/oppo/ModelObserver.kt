package io.github.ohmynfccard.hook.oppo

import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.FaceCapture
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.api.MethodHook
import io.github.ohmynfccard.hook.balance.WalletBalanceExtractors
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge
import io.github.ohmynfccard.hook.safeAfter
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

// ===== 模型 getter =====

internal fun HookState.hookModelGetters(cl: ClassLoader) {
    for ((className, getterNames) in CARD_MODEL_GETTERS) {
        var cls: Class<*>? = null
        var resolvedName = className
        var lastError: Throwable? = null
        for (candidate in listOf(className) + MODEL_CLASS_ALIASES[className].orEmpty()) {
            try {
                cls = Class.forName(candidate, false, cl)
                resolvedName = candidate
                break
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (cls == null) {
            recordMiss("modelclass:$className", lastError)
            continue
        }
        for (getterName in getterNames) {
            for (method in cls.declaredMethods) {
                if (method.name != getterName || method.parameterCount != 0) continue
                if (method.returnType != String::class.java) continue
                val unhook = attemptHook("model:$resolvedName#$getterName") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, safeAfter("OPPO-model-$resolvedName-$getterName") { param ->
                        val url = param.getResult() as? String
                        if (url.isNullOrBlank()) return@safeAfter
                        try {
                            recordModel(param.thisObject, url, resolvedName, getterName)
                        } catch (t: Throwable) {
                            OppoBridge.oplog("oppo", "model-record-fail", t.javaClass.simpleName)
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
        }
    }
    OppoBridge.oplog("oppo", "model-hooks", "classes=${CARD_MODEL_GETTERS.size}")
}

/** after-hook 入口 */
internal fun HookState.recordModel(card: Any?, url: String, className: String, getterName: String) {
    if (recording.get() == true) return
    recording.set(true)
    try {
        recordModelInner(card, url, className, getterName)
    } finally {
        recording.set(false)
    }
}

/** after-hook 主体 */
internal fun HookState.recordModelInner(card: Any?, url: String, className: String, getterName: String) {
    if (card != null && className.contains("EntranceCard")) updateEntranceMeta(card)
    val meta = metaOf(card, className)
    urlMeta[url] = meta
    observedModels.incrementAndGet()
    // 避免识别主题预览界面的无信息卡片
    var identity = identityOf(card, className) ?: run {
        skippedNoIdentity.incrementAndGet()
        return
    }
    // 对权威行无 cardType 的门禁卡，为该 aid 建立类型族
    if (className.contains("EntranceCard")) {
        aidType[identity.id]?.let { known ->
            if (known != identity.type) identity = identity.copy(type = known)
        }
    }
    aidType[identity.id] = identity.type
    aliasUrl(url, identity)
    var effective = syncLocalCustomFace(identity, card, url)
    // 过期的 localImgPath（文件已删除？）须回退到远程默认卡面
    if (!isHttpUrl(effective) && !fileExists(effective)) {
        val remote = (card?.let { fieldByName(it, "cardImgUrl")?.get(it) } as? String)
            ?: entranceMeta[identity.id]?.cardImgUrl
        if (remote != null && isHttpUrl(remote)) {
            effective = remote
            urlMeta[effective] = meta
            aliasUrl(effective, identity)
        }
    }
    if (effective != url) {
        urlMeta[effective] = meta
        aliasUrl(effective, identity)
    }
    recordedModels.incrementAndGet()
    val firstHit = hitLogged.getOrPut("model:$className#$getterName") { AtomicBoolean(false) }
        .compareAndSet(false, true)
    if (firstHit) {
        OppoBridge.oplog(
            "oppo",
            "model-hit",
            "first $className#$getterName ${HLog.maskKey(identity.fileKey)}",
        )
    }
    // 钱包原生自定义卡面生效期间，把本地路径作为 faceUrl 上报
    val reportUrl = localCustomFace[identity.fileKey] ?: sanitizedFaceUrl(effective)
    recordCard(identity, reportUrl, meta.name, meta.balance)
    handleFaceSource(identity, effective)
    val n = recordedModels.get()
    if (n <= MAX_URL_LOGS) {
        OppoBridge.oplog(
            "oppo",
            "model-record",
            "#$n src=${className.substringAfterLast('.')}::$getterName " +
                "${HLog.maskKey(identity.fileKey)} name=${meta.name} balance=${meta.balance?.amountCents ?: 0}",
        )
    }
}

/**
 * 复刻钱包自身的卡面优先级
 *
 * AutoSwitchListAdapter：File(localImgPath).exists() 时优先本地，否则使用远程 cardImg，并同步维护 [HookState.localCustomFace]
 * 暴露 localImgPath 的实体，若上报空值或失效路径会清除该状态，使原生主题重置后远程 URL 重新成为权威来源
 */
internal fun HookState.syncLocalCustomFace(identity: CardIdentity, card: Any?, url: String): String {
    if (card == null) return localCustomFace[identity.fileKey] ?: url
    val local = localCustomOf(card)
    if (local != null) {
        localCustomFace[identity.fileKey] = local
        return local
    }
    if (supportsLocalCustom(card)) {
        if (localCustomFace.remove(identity.fileKey) != null) {
            OppoBridge.invalidateOriginal(identity.type, identity.id)
            FaceCapture.invalidate(identity.type, identity.id)
        }
        return url
    }
    // 无 localImgPath 成员的实体不能代表自定义卡面，由 EntranceCard 关联代表它
    val aid = firstGetter(card, "getAid")
    val joinedLocal = aid?.let { entranceLocalOf(it) }
    if (joinedLocal != null) {
        localCustomFace[identity.fileKey] = joinedLocal
        return joinedLocal
    }
    if (aid != null && entranceMeta.containsKey(aid)) {
        if (localCustomFace.remove(identity.fileKey) != null) {
            OppoBridge.invalidateOriginal(identity.type, identity.id)
            FaceCapture.invalidate(identity.type, identity.id)
        }
        return url
    }
    return localCustomFace[identity.fileKey] ?: url
}

internal fun HookState.localCustomOf(card: Any): String? {

    // 261212 注 by crrashh1542
    // 不要在此调用 getLocalImgPath()！！！！
    // 该 getter 本身也被 Hook，在这里调用会重入 recordModel -> syncLocalCustomFace -> localCustomOf，
    // 无限递归导致 StackOverflowError，钱包页面绑定失败，整个钱包黑屏

    val local = try {
        fieldByName(card, "localImgPath")?.get(card) as? String
    } catch (_: Throwable) {
        null
    } ?: return null
    if (local.isBlank() || isHttpUrl(local)) return null
    return try {
        if (File(local).isFile) local else null
    } catch (_: Throwable) {
        null
    }
}

internal fun supportsLocalCustom(card: Any): Boolean {
    return try {
        card.javaClass.methods.any { it.name == "getLocalImgPath" && it.parameterCount == 0 } ||
            fieldByName(card, "localImgPath") != null
    } catch (_: Throwable) {
        false
    }
}

/** 两轮车钥匙也挂在门禁小程序下，但会带有 ebike 标记 */
internal fun HookState.ebikeMarker(card: Any?): Boolean {
    if (card == null) return false
    val aid = firstGetter(card, "getAid")
    return listOf(
        firstGetter(card, "getSceneType"),
        firstGetter(card, "getSubType"),
        firstGetter(card, "getSubCardType"),
        firstGetter(card, "getAppCode"),
        extMapValue(card, "subCardType"),
        aid?.let { entranceMeta[it]?.appCode },
    ).any { ebikeText(it) }
}

private fun ebikeText(value: String?): Boolean {
    val s = value?.lowercase().orEmpty()
    return s.contains("ebike") || s.contains("scooter") ||
        s.contains("two_wheel") || s.contains("twowheel")
}

/** 
 * 钱包优先级
 * 先 localImgPath，再选中的裁剪图 localImgSelPath
 */
internal fun HookState.entranceLocalOf(aid: String): String? {
    val meta = entranceMeta[aid] ?: return null
    for (path in listOf(meta.localImgPath, meta.localImgSelPath)) {
        if (path.isNotBlank() && !isHttpUrl(path) && fileExists(path)) return path
    }
    return null
}

/** 只读字段读取门禁卡权威行 */
internal fun HookState.updateEntranceMeta(card: Any): String? {
    val aid = (fieldByName(card, "aid")?.get(card) as? String)?.trim().orEmpty()
    if (aid.isEmpty()) return null
    fun str(name: String): String =
        (fieldByName(card, name)?.get(card) as? String)?.trim().orEmpty()
    entranceMeta[aid] = EntranceMeta(
        cardName = str("cardName"),
        cardImgUrl = str("cardImgUrl"),
        localImgPath = str("localImgPath"),
        localImgSelPath = str("localImgSelPath"),
        appCode = str("appCode"),
    )
    return aid
}

/** 重新上报门禁卡 */
internal fun HookState.reportEntrance(aid: String) {
    val meta = entranceMeta[aid] ?: return
    val type = aidType[aid] ?: if (ebikeText(meta.appCode)) "ebike" else "access"
    val identity = CardIdentity(type, aid, meta.cardName.ifBlank { aid })
    val face = entranceLocalOf(aid) ?: meta.cardImgUrl.takeIf { isHttpUrl(it) }
    if (face != null) {
        urlMeta[face] = FaceMeta(meta.cardName, type, null)
        aliasUrl(face, identity)
    }
    recordCard(identity, face, meta.cardName)
    if (face != null) handleFaceSource(identity, face)
}

/** 观测卡包列表从不调用的 EntranceCard 成员 */
internal fun HookState.hookEntranceMeta(cl: ClassLoader) {
    for (className in listOf(
        "com.nearme.wallet.db.EntranceCard",
        "com.nearme.wallet.entrance.bean.EntranceCard",
    )) {
        try {
            val cls = Class.forName(className, false, cl)
            for (method in cls.declaredMethods) {
                if (method.name !in ENTRANCE_META_METHODS) continue
                if (method.parameterCount > 1) continue
                val unhook = attemptHook("entrance:${className.substringAfterLast('.')}#${method.name}") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, safeAfter("OPPO-entrance-$className-${method.name}") { param ->
                        if (recording.get() == true) return@safeAfter
                        recording.set(true)
                        try {
                            val card = param.thisObject ?: return@safeAfter
                            val aid = updateEntranceMeta(card) ?: return@safeAfter
                            reportEntrance(aid)
                        } catch (_: Throwable) {
                        } finally {
                            recording.set(false)
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
        } catch (_: Throwable) {
        }
    }
}

/** 观测 EntranceCard#setLocalImgPath，可让原生主题设置/重置立即生效 */
internal fun HookState.hookLocalImgSetters(cl: ClassLoader) {
    for (className in listOf(
        "com.nearme.wallet.db.EntranceCard",
        "com.nearme.wallet.entrance.bean.EntranceCard",
    )) {
        try {
            val cls = Class.forName(className, false, cl)
            for (method in cls.declaredMethods) {
                if (method.name != "setLocalImgPath") continue
                if (method.parameterCount != 1 || method.parameterTypes[0] != String::class.java) continue
                val unhook = attemptHook("localimg:${className.substringAfterLast('.')}#setLocalImgPath") {
                    method.isAccessible = true
                    HookBridge.hookMethod(method, safeAfter("OPPO-localimg-$className") { param ->
                        if (recording.get() == true) return@safeAfter
                        recording.set(true)
                        try {
                            val card = param.thisObject ?: return@safeAfter
                            updateEntranceMeta(card)
                            val identity = identityOf(card, className) ?: return@safeAfter
                            val value = param.args.getOrNull(0) as? String
                            val local = value?.takeIf { it.isNotBlank() && !isHttpUrl(it) }
                            val meta = metaOf(card, className)
                            if (local != null && File(local).isFile) {
                                localCustomFace[identity.fileKey] = local
                                aliasUrl(local, identity)
                                recordCard(identity, local, meta.name, meta.balance)
                                handleFaceSource(identity, local)
                            } else {
                                if (localCustomFace.remove(identity.fileKey) != null) {
                                    OppoBridge.invalidateOriginal(identity.type, identity.id)
                                    FaceCapture.invalidate(identity.type, identity.id)
                                }
                                val remote = firstGetter(card, "getCardImgUrl")
                                    ?: firstGetter(card, "getCardImg")
                                recordCard(identity, sanitizedFaceUrl(remote), meta.name, meta.balance)
                            }
                        } catch (_: Throwable) {
                        } finally {
                            recording.set(false)
                        }
                    })
                }
                if (unhook != null) handles.add(unhook)
            }
        } catch (_: Throwable) {
        }
    }
}

internal fun HookState.metaOf(card: Any?, className: String): FaceMeta {
    // 门禁重命名保存在 EntranceCard.cardName
    // NfcCard.displayName 仍是默认值
    val joinedName = firstGetter(card, "getAid")?.let { entranceMeta[it]?.cardName }?.ifBlank { null }
    val name = joinedName ?: NAME_GETTERS.firstNotNullOfOrNull { g -> firstGetter(card, g) } ?: ""
    val type = cardTypeOf(card, className)
    val balance = WalletBalanceExtractors.forWalletPackage(walletPackage)?.extract(card)
    return FaceMeta(name, type, balance)
}

/**
 * cardType 映射复刻钱包自身的 NfcCardPageFactory 路由
 *
 * 1/10/12/15 -> bank
 * 5/33 -> transit
 * 6 -> door
 * 9 -> carkey
 * 14 -> campus
 * 21 -> ebike【带 ebike 标记的门禁族记录是两轮车钥匙而非门禁卡】
 *
 * 回退规则：
 *   appCode 为门禁 -> access
 *   aid 以 A000000632/D156 开头，或 appCode 以 kw_/tft_/含 _bus -> transit
 *   否则用类名提示 / typeHint
 */
internal fun HookState.cardTypeOf(card: Any?, className: String, typeHint: String? = null): String? {
    when (firstGetter(card, "getCardType")) {
        "1", "10", "12", "15" -> return "bank"
        "5", "33" -> return "transit"
        "6" -> return if (ebikeMarker(card)) "ebike" else "access"
        "21" -> return "ebike"
        "14" -> return "campus"
        "9" -> return "carkey"
    }
    if (ebikeMarker(card)) return "ebike"
    val appCode = firstGetter(card, "getAppCode")?.lowercase().orEmpty()
    if (appCode.startsWith("oppodoor") || appCode.contains("door")) return "access"
    val aid = firstGetter(card, "getAid")?.uppercase().orEmpty()
    if (aid.startsWith("A000000632") || aid.startsWith("D156")) return "transit"
    if (appCode.startsWith("kw_") || appCode.startsWith("tft_") || appCode.contains("_bus")) {
        return "transit"
    }
    return typeFallbackForClass(className) ?: typeHint
}

internal fun HookState.identityOf(card: Any?, className: String, typeHint: String? = null): CardIdentity? {
    card ?: return null
    return try {
        val type = cardTypeOf(card, className, typeHint) ?: return null
        // 部分 OPPO model 会在真实卡号/AID 之前暴露 -1/0 占位值，需沿既定链路查找取第一个有意义的值
        val chain = listOf(
            "getAid", "getAppCode", "getCardNo", "getBizId",
            "getCardId", "getRecordId", "getId",
        )
        var id: String? = null
        for (getter in chain) {
            val value = firstGetter(card, getter)?.trim()
            if (value.isNullOrEmpty() || value == "-1" || value == "0" || value == "-1.0") continue
            id = value
            break
        }
        if (id == null) return null
        CardIdentity(
            type = type,
            id = id,
            name = NAME_GETTERS.firstNotNullOfOrNull { g -> firstGetter(card, g) } ?: id,
        )
    } catch (_: Throwable) {
        null
    }
}

private fun typeFallbackForClass(className: String): String? = when {
    className.contains("PayCardInfo") -> "bank"
    className.contains("CardDetailRspVo") || className.contains("CardDetailRsp") -> "bank"
    className.contains("CarInfo") || className.contains("DigitalKey") ||
        className.contains("VerifyIssuer") -> "carkey"
    className.contains("NfcCardDetail") || className.contains("NfcCard") -> "transit"
    className.contains("EntranceCard") -> "access"
    className.contains("UidInfoDTO") -> "transit"
    else -> null
}
