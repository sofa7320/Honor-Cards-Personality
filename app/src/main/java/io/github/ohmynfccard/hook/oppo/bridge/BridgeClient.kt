package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.hook.BridgeCodec
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.oppo.sha256Hex
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

// ===== 生命周期 =====

internal fun BridgeState.start(walletPackage: String, stateSupplier: () -> String) {
    this.walletPackage = walletPackage
    this.engineStateSupplier = stateSupplier
    loadLocalConfig()
    if (!STARTED.compareAndSet(false, true)) return
    HLog.i("OPPO bridge: starting loopback client wallet=$walletPackage ports=${PORTS.joinToString(",")}")
    worker.execute { connectLoop() }
}

/** 引擎注入 */
internal fun BridgeState.setConfigListener(listener: () -> Unit) {
    configListener = listener
}

/** socket 重连成功后回调 */
internal fun BridgeState.setConnectedListener(listener: () -> Unit) {
    connectedListener = listener
}

/** 应答面板 REQ_CARDS 的全量已检测卡片快照 */
internal fun BridgeState.setCardSnapshotSupplier(supplier: () -> String) {
    cardSnapshotSupplier = supplier
}

/** 全量卡片快照是否已就绪 */
internal fun BridgeState.setCardSnapshotReadySupplier(supplier: () -> Boolean) {
    cardSnapshotReadySupplier = supplier
}

internal fun BridgeState.setOriginalInvalidatedListener(listener: (String, String) -> Unit) {
    originalInvalidatedListener = listener
}

internal fun BridgeState.pendingCardCount(): Int = synchronized(pendingCards) { pendingCards.size }

internal fun BridgeState.pendingOplogCount(): Int = synchronized(pendingOplogs) { pendingOplogs.size }

internal fun BridgeState.isConnected(): Boolean = connected

private fun BridgeState.connectLoop() {
    val hosts = listOf("127.0.0.1", "::1") // 优先 IPv4 字面量：面板显式绑定该地址
    while (true) {
        if (!connected) {
            for (host in hosts) {
                if (connected) break
                for (port in PORTS) {
                    if (connected) break
                    try {
                        val candidate = Socket()
                        candidate.tcpNoDelay = true
                        candidate.soTimeout = 0
                        candidate.connect(
                            InetSocketAddress(InetAddress.getByName(host), port),
                            1_500,
                        )
                        socket = candidate
                        writer = OutputStreamWriter(candidate.getOutputStream(), Charsets.UTF_8)
                        connected = true
                        bridgeHost = host
                        bridgePort = port
                        HLog.i("OPPO bridge: connected to $host:$port")
                        sendHello("connected")
                        downstream.execute { readLoop(candidate) }
                        flushPending()
                        try {
                            connectedListener?.invoke()
                        } catch (_: Throwable) {
                        }
                    } catch (_: Throwable) {
                        connected = false
                    }
                }
            }
        }
        try {
            Thread.sleep(RECONNECT_MS)
        } catch (_: Throwable) {
        }
    }
}

private fun BridgeState.readLoop(client: Socket) {
    try {
        BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8)).use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) continue
                try {
                    handleDownstream(line)
                } catch (_: Throwable) {
                }
            }
        }
    } catch (_: Throwable) {
    } finally {
        connected = false
        try {
            client.close()
        } catch (_: Throwable) {
        }
    }
}

// ===== 上行帧 =====

internal fun BridgeState.sendHello(reason: String) {
    try {
        val engine = try {
            engineStateSupplier?.invoke() ?: "{}"
        } catch (_: Throwable) {
            "{}"
        }
        val hello = JSONObject(engine)
        hello.put("reason", reason)
        hello.put("walletPackage", walletPackage)
        hello.put("bridgeHost", bridgeHost)
        hello.put("bridgePort", bridgePort)
        hello.put("portsHint", PORTS_LABEL)
        hello.put("connectedAt", System.currentTimeMillis())
        sendLine("HELLO\t$hello")
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.sendCard(cardJson: String) {
    val key = cardDedupKey(cardJson)
    if (connected) {
        sendLine("CARD\t$cardJson")
        return
    }
    synchronized(pendingCards) {
        // 使重复卡片移到队尾
        pendingCards.remove(key)
        pendingCards[key] = cardJson
        while (pendingCards.size > MAX_PENDING_CARDS) {
            val eldest = pendingCards.keys.firstOrNull() ?: break
            pendingCards.remove(eldest)
        }
    }
}

/**
 * 发送带替换语义的全量卡片快照
 * 面板收到后按本次集合替换该钱包的全部卡片；未连接时丢弃，重连回调会重新发送最新快照
 */
internal fun BridgeState.sendCardsFull(jsonArray: String) {
    if (!connected) return
    try {
        sendLine("CARDS_FULL\t$walletPackage\t$jsonArray")
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.sendCards(jsonArray: String) {
    try {
        val arr = org.json.JSONArray(jsonArray)
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { sendCard(it.toString()) }
        }
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.oplog(source: String, action: String, detail: String = "") {
    val safeDetail = detail.replace('\t', ' ').replace('\n', ' ').take(400)
    val line = "OPLOG\t$source\t$action\t$safeDetail"
    if (connected) {
        sendLine(line)
        return
    }
    synchronized(pendingOplogs) {
        pendingOplogs.addLast(line)
        while (pendingOplogs.size > MAX_PENDING_OPLOGS) pendingOplogs.removeFirst()
    }
}

internal fun BridgeState.maskKeyForLog(fileKey: String): String {
    val bar = fileKey.indexOf('|')
    val wallet = if (bar > 0) fileKey.substring(0, bar) else ""
    val inner = if (bar > 0) fileKey.substring(bar + 1) else fileKey
    val colon = inner.indexOf(':')
    val type = if (colon > 0) inner.substring(0, colon) else ""
    val id = (if (colon > 0) inner.substring(colon + 1) else inner).trim()
    val maskedId = when {
        id.isEmpty() -> "-"
        id.length <= 4 -> "****"
        else -> "****" + id.takeLast(4)
    }
    val core = if (type.isEmpty()) maskedId else "$type:$maskedId"
    return if (wallet.isEmpty()) core else "$wallet|$core"
}

/** 日志安全 URL */
internal fun BridgeState.maskUrlForLog(raw: String?): String {
    if (raw.isNullOrBlank()) return "-"
    return try {
        val host = android.net.Uri.parse(raw).host ?: ""
        "len=${raw.length} host=$host sha=${sha256Hex(raw).take(10)}"
    } catch (_: Throwable) {
        "len=${raw.length}"
    }
}

/** socket 建立后 flush 队列中尚未发送的 CARD/OPLOG 帧 */
private fun BridgeState.flushPending() {
    try {
        val cards = synchronized(pendingCards) {
            val copy = pendingCards.values.toList()
            pendingCards.clear()
            copy
        }
        for (json in cards) sendLine("CARD\t$json")
        val logs = synchronized(pendingOplogs) {
            val copy = pendingOplogs.toList()
            pendingOplogs.clear()
            copy
        }
        for (line in logs) sendLine(line)
        if (cards.isNotEmpty() || logs.isNotEmpty()) {
            HLog.i("OPPO bridge: flushed queued cards=${cards.size} oplogs=${logs.size}")
        }
    } catch (_: Throwable) {
    }
}

private fun BridgeState.cardDedupKey(cardJson: String): String {
    return try {
        val o = JSONObject(cardJson)
        val type = o.optString("type")
        val identity = o.optString("identity")
        val wallet = o.optString("wallet", walletPackage)
        "$wallet|$type:$identity"
    } catch (_: Throwable) {
        Integer.toHexString(cardJson.hashCode())
    }
}

/** 自行采集的 LSPosed/模块日志快照 */
internal fun BridgeState.sendLspLog(process: String, text: String) {
    try {
        sendLine("LSPLOG\t$process\t${BridgeCodec.encode(text.toByteArray(Charsets.UTF_8))}")
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.sendOriginal(type: String, id: String, jpeg: ByteArray) {
    try {
        writeLocalOriginal(type, id, jpeg)
        sendLine("ORIGINAL\t$type\t$id\t${BridgeCodec.encode(jpeg)}")
    } catch (_: Throwable) {
    }
}

internal fun BridgeState.sendLine(line: String) {
    if (!connected) return
    try {
        val w = writer ?: return
        val payload = if (line.length > MAX_LINE) line.substring(0, MAX_LINE) else line
        // 串行化并发写帧避免帧交错
        synchronized(this) {
            w.write(payload)
            w.write("\n")
            w.flush()
        }
    } catch (_: Throwable) {
        connected = false
        try {
            socket?.close()
        } catch (_: Throwable) {
        }
    }
}
