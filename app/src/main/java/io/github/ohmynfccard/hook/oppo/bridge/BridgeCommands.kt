package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.hook.BridgeCodec
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.oppo.sha256Hex
import org.json.JSONObject

// ===== 下行命令 =====

internal fun BridgeState.handleDownstream(line: String) {
    val parts = line.split('\t', limit = 5)
    when (parts[0]) {
        "CONFIG" -> {
            if (parts.size >= 2) {
                onConfig(parts[1])
            }
        }
        "PUT" -> {
            if (parts.size >= 4) {
                val faceUrl = if (parts.size >= 5) BridgeCodec.decode(parts[4])?.toString(Charsets.UTF_8) else null
                onPut(parts[1], parts[2].toIntOrNull() ?: 0, BridgeCodec.decode(parts[3]), faceUrl)
            }
        }
        "DEL" -> {
            if (parts.size >= 2) onDel(parts[1])
        }
        "REQ_ORIGINAL" -> {
            if (parts.size >= 3) {
                val bytes = readLocalOriginal(parts[1], parts[2])
                if (bytes != null) sendLine("ORIGINAL\t${parts[1]}\t${parts[2]}\t${BridgeCodec.encode(bytes)}")
            }
        }
        "DEL_ORIGINAL" -> {
            if (parts.size >= 3) {
                try {
                    originalFile(parts[1], parts[2]).delete()
                    originalInvalidatedListener?.invoke(parts[1], parts[2])
                } catch (_: Throwable) {
                }
            }
        }
        "REQ_CARDS" -> {
            val snapshot = cardSnapshotSupplier?.invoke() ?: "[]"
            sendLine("CARDS\t$snapshot")
            // 就绪的全量快照额外发送替换帧
            if (cardSnapshotReadySupplier?.invoke() == true) {
                sendLine("CARDS_FULL\t$walletPackage\t$snapshot")
            }
        }
        "PING" -> sendLine("PONG")
    }
}

private fun BridgeState.onConfig(json: String) {
    try {
        configJson = json
        // 配置切换
        // 清空版本与 URL 映射缓存，但保留 faceFiles 内存缓存
        faceVersions.clear()
        urlFaces.clear()
        urlFaceKeys.clear()
        logConfigOk()
        val obj = JSONObject(json)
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
        persistConfig(json)
        HLog.i("OPPO bridge: config received (${json.length} chars)")
        configListener?.invoke()
    } catch (_: Throwable) {
    }
}

private fun BridgeState.onPut(fileKey: String, version: Int, bytes: ByteArray?, faceUrl: String? = null) {
    if (bytes == null || bytes.isEmpty()) return
    try {
        val file = faceFileForWrite(fileKey, version)
        file.parentFile?.mkdirs()
        val tmp = java.io.File(file.absolutePath + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
        faceFiles[fileKey] = file
        faceVersions[fileKey] = version
        if (!faceUrl.isNullOrBlank()) registerUrlFace(faceUrl, file, fileKey)
        logPutOk(fileKey, faceUrl)
        HLog.i("OPPO bridge: face stored ${maskKeyForLog(fileKey)} v=$version ${bytes.size}B")
        configListener?.invoke()
    } catch (_: Throwable) {
    }
}

private fun BridgeState.onDel(fileKey: String) {
    try {
        val prefix = sha256Hex(fileKey).take(24) + "_v"
        dirFaces().listFiles()?.forEach { f ->
            if (f.name.startsWith(prefix)) f.delete()
        }
        faceFiles.remove(fileKey)
        faceVersions.remove(fileKey)
        val iter = urlFaces.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (urlFaceKeys[entry.key] == fileKey) {
                urlFaceKeys.remove(entry.key)
                iter.remove()
            }
        }
        configListener?.invoke()
    } catch (_: Throwable) {
    }
}
