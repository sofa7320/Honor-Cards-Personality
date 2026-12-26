package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.oppo.sha256Hex
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder

// ===== 本地解析 =====

/** 身份对应的候选存储键 */
private fun BridgeState.candidateKeys(type: String, id: String): List<String> {
    val legacyExact = "$type:$id"
    val legacyType = "type:$type"
    val out = ArrayList<String>(4)
    out.add("$walletPackage|$legacyExact")
    out.add("$walletPackage|$legacyType")
    out.add(legacyExact)
    out.add(legacyType)
    return out
}

/** 按身份完整解析本地卡面 */
internal fun BridgeState.resolveFace(identity: CardIdentity): OppoBridge.Face? {
    for (key in candidateKeys(identity.type, identity.id)) {
        val cached = faceFiles[key]
        if (cached != null && cached.isFile && cached.length() > 0L) {
            return OppoBridge.Face(key, faceVersions[key] ?: 0, cached)
        }
        val prefix = sha256Hex(key).take(24) + "_v"
        dirFaces().listFiles()?.forEach { f ->
            if (f.name.startsWith(prefix) && f.isFile && f.length() > 0L) {
                val version = f.name.removePrefix(prefix).substringBefore('.').toIntOrNull() ?: 0
                faceFiles[key] = f
                faceVersions[key] = version
                val n = localConfigHits.incrementAndGet()
                if (n <= 12) oplog("oppo", "local-config-hit", "${maskKeyForLog(key)} v=$version")
                return OppoBridge.Face(key, version, f)
            }
        }
    }
    val n = localConfigMisses.incrementAndGet()
    if (n <= 12) oplog("oppo", "local-config-miss", maskKeyForLog("${identity.type}:${identity.id}"))
    return null
}

/** 删除并使当前卡面快照失效 */
internal fun BridgeState.invalidateOriginal(type: String, id: String) {
    try {
        originalFile(type, id).delete()
        sendLine("ORIGINAL_INVALID\t$type\t$id")
    } catch (_: Throwable) {
    }
}

/** 模块给该卡片渲染的 file:// 路径 */
internal fun BridgeState.faceUri(identity: CardIdentity): String? {
    val file = faceFileForRead(identity) ?: return null
    return "file://" + file.absolutePath
}

/** 按原始来源 URL 精确查找 */
internal fun BridgeState.resolveFaceByUrl(rawUrl: String?): OppoBridge.Face? {
    for (alias in urlAliases(rawUrl)) {
        val mapped = urlFaces[alias]
        if (mapped != null && mapped.isFile && mapped.length() > 0L) {
            val key = urlFaceKeys[alias] ?: alias
            val n = urlHitCount.incrementAndGet()
            if (n <= 20) oplog("oppo", "replace-hit", "url=${maskUrlForLog(rawUrl)}")
            return OppoBridge.Face(key, faceVersions[key] ?: 0, mapped)
        }
        // 同时检查确定性的 URL 哈希文件
        // 使钱包卡面服务端进程写入的卡面在其他钱包进程中也可见
        val hashed = urlHashedFile(alias)
        if (hashed.isFile && hashed.length() > 0L) {
            urlFaces[alias] = hashed
            val n = urlHitCount.incrementAndGet()
            if (n <= 20) oplog("oppo", "replace-hit", "url=${maskUrlForLog(rawUrl)}")
            return OppoBridge.Face(alias, 0, hashed)
        }
    }
    val m = urlMissCount.incrementAndGet()
    if (m <= 20) oplog("oppo", "replace-miss", "url=${maskUrlForLog(rawUrl)}")
    return null
}

/** 钱包卡面服务端 PUT 路径 */
internal fun BridgeState.storeFaceForUrl(rawUrl: String, bytes: ByteArray): Boolean {
    return try {
        if (rawUrl.isBlank() || bytes.isEmpty()) return false
        val file = urlHashedFile(rawUrl)
        file.parentFile?.mkdirs()
        val tmp = File(file.absolutePath + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) return false
        }
        registerUrlFace(rawUrl, file, "url:" + canonicalUrl(rawUrl))
        val n = putOkCount.incrementAndGet()
        if (n <= 20) oplog("oppo", "put-ok", "url=${maskUrlForLog(rawUrl)} bytes=${bytes.size}")
        HLog.i("OPPO face server: stored url face ${file.name} ${bytes.size}B")
        true
    } catch (t: Throwable) {
        val n = putFailCount.incrementAndGet()
        if (n <= 20) oplog("oppo", "put-fail", "${maskUrlForLog(rawUrl)} :: ${t.javaClass.simpleName}")
        false
    }
}

internal fun BridgeState.removeFaceForUrl(rawUrl: String) {
    try {
        urlHashedFile(rawUrl).delete()
        val aliases = urlAliases(rawUrl).toSet()
        urlFaces.keys.filter { it in aliases }.forEach { urlFaces.remove(it) }
        urlFaceKeys.keys.filter { it in aliases }.forEach { urlFaceKeys.remove(it) }
        oplog("oppo", "del-ok", "url=${maskUrlForLog(rawUrl)}")
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.clearAllFaces() {
    try {
        dirFaces().listFiles()?.forEach { it.delete() }
        faceFiles.clear()
        faceVersions.clear()
        urlFaces.clear()
        urlFaceKeys.clear()
        oplog("oppo", "clear-ok", "faces cleared")
        configListener?.invoke()
    } catch (_: Throwable) {
    }
}

private fun BridgeState.canonicalUrl(rawUrl: String): String {
    return try {
        URLDecoder.decode(rawUrl.trim(), "UTF-8")
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("file://")
    } catch (_: Throwable) {
        rawUrl.trim()
    }
}

private fun BridgeState.urlHashedFile(rawUrl: String): File =
    File(dirFaces(), "url_" + sha256Hex(canonicalUrl(rawUrl)) + ".jpg")

internal fun BridgeState.registerUrlFace(rawUrl: String, file: File, fileKey: String) {
    for (alias in urlAliases(rawUrl)) {
        urlFaces[alias] = file
        urlFaceKeys[alias] = fileKey
    }
}

/** 归一化别名 */
private fun BridgeState.urlAliases(rawUrl: String?): List<String> {
    if (rawUrl.isNullOrBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    val decoded = try {
        URLDecoder.decode(rawUrl.trim(), "UTF-8")
    } catch (_: Throwable) {
        rawUrl.trim()
    }
    fun addVariants(v: String) {
        if (v.isBlank()) return
        out.add(v)
        val noQuery = v.substringBefore('?').substringBefore('#')
        out.add(noQuery)
        out.add(noQuery.removePrefix("file://"))
        out.add(noQuery.removePrefix("https://").removePrefix("http://"))
        out.add(noQuery.substringAfterLast('/'))
    }
    addVariants(rawUrl.trim())
    addVariants(decoded)
    out.add(decoded.substringBefore('?').substringBefore('#'))
    return out.filter { it.isNotBlank() }
}

internal fun BridgeState.logPutOk(fileKey: String, faceUrl: String?) {
    val n = putOkCount.incrementAndGet()
    if (n <= 20) oplog("oppo", "put-ok", "${maskKeyForLog(fileKey)} url=${maskUrlForLog(faceUrl)}")
}

internal fun BridgeState.logConfigOk() {
    val n = configOkCount.incrementAndGet()
    if (n <= 20) oplog("oppo", "config-ok", "urls=${urlFaces.size}")
}

private fun BridgeState.faceFileForRead(identity: CardIdentity): File? {
    for (key in candidateKeys(identity.type, identity.id)) {
        val cached = faceFiles[key]
        if (cached != null && cached.isFile && cached.length() > 0L) return cached
        val version = faceVersions[key]
        if (version != null) {
            val f = faceFileForWrite(key, version)
            if (f.isFile && f.length() > 0L) {
                faceFiles[key] = f
                return f
            }
        }
        // 兜底
        val prefix = sha256Hex(key).take(24) + "_v"
        dirFaces().listFiles()?.forEach { f ->
            if (f.name.startsWith(prefix) && f.isFile && f.length() > 0L) {
                faceFiles[key] = f
                return f
            }
        }
    }
    return null
}

/** 面板下发配置中的隐藏钱包控件 id */
internal fun BridgeState.hiddenElements(type: String, id: String): List<String> {
    return try {
        val obj = JSONObject(configJson)
        val out = ArrayList<String>()
        val hidden = obj.optJSONObject("hidden")
        if (hidden != null) {
            for (key in candidateKeys(type, id)) {
                hidden.optJSONArray(key)?.let { arr ->
                    for (i in 0 until arr.length()) out.add(arr.optString(i))
                }
            }
        }
        val typeHidden = obj.optJSONObject("typeHidden")
        if (typeHidden != null) {
            for (key in candidateKeys(type, CardKeyDefault.ID)) {
                typeHidden.optJSONArray(key)?.let { arr ->
                    for (i in 0 until arr.length()) out.add(arr.optString(i))
                }
            }
        }
        out.distinct()
    } catch (_: Throwable) {
        emptyList()
    }
}

private object CardKeyDefault {
    const val ID = "*"
}

// ===== 本地原始卡面 =====

internal fun BridgeState.originalNeeded(type: String, id: String): Boolean {
    val f = originalFile(type, id)
    return !f.isFile || f.length() <= 0L
}

internal fun BridgeState.saveOriginal(type: String, id: String, jpeg: ByteArray): Boolean {
    return try {
        writeLocalOriginal(type, id, jpeg)
        true
    } catch (_: Throwable) {
        false
    }
}

internal fun BridgeState.readLocalOriginal(type: String, id: String): ByteArray? {
    return try {
        val f = originalFile(type, id)
        if (f.isFile && f.length() > 0L) f.readBytes() else null
    } catch (_: Throwable) {
        null
    }
}

internal fun BridgeState.originalFile(type: String, id: String): File =
    File(dirOriginals(), sha256Hex("$type:$id") + ".jpg")

internal fun BridgeState.writeLocalOriginal(type: String, id: String, jpeg: ByteArray) {
    val f = originalFile(type, id)
    f.parentFile?.mkdirs()
    val tmp = File(f.absolutePath + ".tmp")
    tmp.writeBytes(jpeg)
    if (!tmp.renameTo(f)) {
        f.delete()
        tmp.renameTo(f)
    }
}

// ===== 本地文件 =====

private fun BridgeState.rootDir(): File = File("/data/user/0/$walletPackage/files/ohmynfccard")

internal fun BridgeState.dirFaces(): File = File(rootDir(), "faces")

private fun BridgeState.dirOriginals(): File = File(rootDir(), "originals")

private fun BridgeState.configFile(): File = File(rootDir(), "config.json")

internal fun BridgeState.faceFileForWrite(fileKey: String, version: Int): File =
    File(dirFaces(), sha256Hex(fileKey).take(24) + "_v" + version + ".jpg")

/** 读取钱包侧缓存的最后一份配置 JSON */
internal fun BridgeState.localConfigJson(): String {
    val cached = configJson
    if (cached.isNotBlank() && cached != "{}") return cached
    return try {
        val f = configFile()
        if (f.isFile) f.readText(Charsets.UTF_8) else cached
    } catch (_: Throwable) {
        cached
    }
}

/** 查找某个配置键对应的已渲染卡面文件 */
internal fun BridgeState.walletFaceFileForKey(fileKey: String, version: Int): File? {
    faceFiles[fileKey]?.takeIf { it.isFile && it.length() > 0L }?.let { return it }
    val direct = faceFileForWrite(fileKey, version)
    if (direct.isFile && direct.length() > 0L) return direct
    val prefix = sha256Hex(fileKey).take(24) + "_v"
    return dirFaces().listFiles()?.firstOrNull {
        it.name.startsWith(prefix) && it.isFile && it.length() > 0L
    }
}

internal fun BridgeState.loadLocalConfig() {
    try {
        val f = configFile()
        if (f.isFile) {
            configJson = f.readText(Charsets.UTF_8)
            val obj = JSONObject(configJson)
            obj.optJSONObject("cards")?.let { cards ->
                for (key in cards.keys()) {
                    faceVersions[key] = cards.optJSONObject(key)?.optInt("version", 0) ?: 0
                }
            }
            obj.optJSONObject("types")?.let { types ->
                for (key in types.keys()) {
                    faceVersions[key] = types.optJSONObject(key)?.optInt("version", 0) ?: 0
                }
            }
        }
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.persistConfig(json: String) {
    try {
        val f = configFile()
        f.parentFile?.mkdirs()
        val tmp = File(f.absolutePath + ".tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(f)) {
            f.delete()
            tmp.renameTo(f)
        }
    } catch (_: Throwable) {
    }
}
