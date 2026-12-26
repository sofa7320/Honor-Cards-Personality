package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.data.CardBalance
import io.github.ohmynfccard.hook.BridgeCodec
import io.github.ohmynfccard.hook.HLog
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 钱包进程内的回环服务端
 *
 * 欧加系由钱包运行一个极简的请求/响应服务端，面板应用作为客户端连接
 *
 *   面板 -> 钱包： URLS / PUT <url>\n<b64 JPEG> / DEL <url> / CLEAR / PING
 *   钱包 -> 面板： 卡片行 + END / OK / ERR ... / PONG
 */
internal object FaceServer {
    val PORTS = intArrayOf(47121, 47122, 47123)

    /** 诊断用字面量 */
    const val PORTS_LABEL = "47121,47122,47123"
    private const val HOST = "127.0.0.1"
    private const val CMD_URLS = "URLS"
    private const val CMD_PUT = "PUT"
    private const val CMD_DEL = "DEL"
    private const val CMD_CLEAR = "CLEAR"
    private const val CMD_PING = "PING"
    private const val END = "END"
    private const val OK = "OK"

    private val started = AtomicBoolean(false)
    @Volatile private var server: ServerSocket? = null
    @Volatile var port: Int = -1
        private set

    /** 钱包侧卡片列表提供者 */
    @Volatile private var urlsSupplier: (() -> String)? = null

    fun start(urlsSupplier: () -> String) {
        this.urlsSupplier = urlsSupplier
        if (!started.compareAndSet(false, true)) return
        Thread({ runServer() }, "ohmynfccard-face-server").apply {
            isDaemon = true
            start()
        }
    }

    private fun runServer() {
        val socket = bindFirstFreePort()
        if (socket == null) {
            started.set(false)
            HLog.w("OPPO face server: no free port (47121..47123)")
            return
        }
        server = socket
        port = socket.localPort
        HLog.i("OPPO face server listening 127.0.0.1:$port")
        BridgeState.oplog("oppo", "server-up", "port=$port ports=$PORTS_LABEL")
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: Throwable) {
                break
            }
            Thread({ handle(client) }, "ohmynfccard-face-conn").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun bindFirstFreePort(): ServerSocket? {
        val loopback = InetAddress.getByName(HOST)
        for (port in PORTS) {
            try {
                return ServerSocket(port, 4, loopback)
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun handle(client: Socket) {
        try {
            client.soTimeout = 8_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            val writer = PrintWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8), false)
            try {
                val line = reader.readLine() ?: return
                when {
                    line == CMD_PING -> writer.println("PONG")

                    line == CMD_URLS -> {
                        val text = try {
                            urlsSupplier?.invoke() ?: ""
                        } catch (_: Throwable) {
                            ""
                        }
                        if (text.isNotBlank()) writer.println(text)
                        writer.println(END)
                    }

                    line == CMD_CLEAR -> {
                        BridgeState.clearAllFaces()
                        writer.println(OK)
                    }

                    line.startsWith("$CMD_PUT ") -> {
                        val url = line.substring(CMD_PUT.length + 1).trim()
                        val b64 = reader.readLine()
                        if (url.isEmpty() || b64.isNullOrEmpty()) {
                            writer.println("ERR bad request")
                        } else {
                            val bytes = BridgeCodec.decode(b64)
                            if (bytes == null || bytes.isEmpty()) {
                                writer.println("ERR bad base64")
                            } else {
                                val ok = BridgeState.storeFaceForUrl(url, bytes)
                                writer.println(if (ok) OK else "ERR write failed")
                            }
                        }
                    }

                    line.startsWith("$CMD_DEL ") -> {
                        val url = line.substring(CMD_DEL.length + 1).trim()
                        BridgeState.removeFaceForUrl(url)
                        writer.println(OK)
                    }

                    else -> writer.println("ERR unknown command")
                }
            } catch (t: Throwable) {
                try {
                    writer.println("ERR ${t.javaClass.simpleName}")
                } catch (_: Throwable) {
                }
            } finally {
                try {
                    writer.flush()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        } finally {
            try {
                client.close()
            } catch (_: Throwable) {
            }
        }
    }

    /** 引擎根据已检测卡片生成 URLS 列表 */
    fun urlsFromCards(cardsJson: String): String {
        return try {
            val arr = JSONArray(cardsJson)
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("faceUrl").ifBlank {
                    o.optString("url").ifBlank { "id:" + o.optString("identity") }
                }
                if (url.isBlank() || url == "null") continue
                val name = o.optString("name").replace('\t', ' ')
                val type = o.optString("type")
                val balance = CardBalance.fromJson(o.optJSONObject("balance"))
                    ?.let { String.format(java.util.Locale.US, "%.2f", it.amountCents / 100.0) }
                    .orEmpty()
                sb.append(url).append('\t').append(name).append('\t').append(type).append('\t')
                    .append(balance).append('\n')
            }
            sb.toString()
        } catch (_: Throwable) {
            ""
        }
    }
}
