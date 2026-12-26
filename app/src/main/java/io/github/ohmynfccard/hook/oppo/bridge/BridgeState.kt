package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.hook.oppo.OppoFaceHookEngine
import java.io.File
import java.io.OutputStreamWriter
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * OPPO 钱包侧回环桥的共享状态
 *
 * 所有跨文件使用的常量、连接状态、待发队列、监听器与本地卡面缓存
 * 各职责文件以本对象的扩展函数实现，保持原有线程语义与初始化时机
 */
internal object BridgeState {
    /** 回环端口起点，与 PanelBridgeServer 一致 */
    const val BASE_PORT = 47131

    /** 统一的显式回环端口列表，与 PanelBridgeServer 一致 */
    val PORTS = intArrayOf(47131, 47132, 47133, 47134, 47135)

    /** 诊断用字面量 */
    const val PORTS_LABEL = "47131,47132,47133,47134,47135"
    const val RECONNECT_MS = 2_000L

    // 避免原 512KB 截断会破坏 ORIGINAL 快照以及较大的 PUT 卡面帧
    const val MAX_LINE = 2 * 1024 * 1024

    val STARTED = AtomicBoolean(false)
    val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ohmynfccard-oppo-bridge").apply { isDaemon = true }
    }
    val downstream = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ohmynfccard-oppo-bridge-rx").apply { isDaemon = true }
    }

    @Volatile var walletPackage: String = OppoFaceHookEngine.WALLET_PACKAGE
    @Volatile var engineStateSupplier: (() -> String)? = null
    @Volatile var configListener: (() -> Unit)? = null
    @Volatile var connectedListener: (() -> Unit)? = null
    @Volatile var cardSnapshotSupplier: (() -> String)? = null
    @Volatile var cardSnapshotReadySupplier: (() -> Boolean)? = null
    @Volatile var originalInvalidatedListener: ((String, String) -> Unit)? = null

    // 面板未运行时产生的 CARD/OPLOG 帧先入队，重连后统一 flush
    const val MAX_PENDING_CARDS = 500
    const val MAX_PENDING_OPLOGS = 200
    val pendingCards = LinkedHashMap<String, String>()
    val pendingOplogs = ArrayDeque<String>()

    @Volatile var connected = false
    @Volatile var bridgeHost: String = ""
    @Volatile var bridgePort: Int = 0
    @Volatile var socket: Socket? = null
    @Volatile var writer: OutputStreamWriter? = null

    // 内存中的配置快照
    @Volatile var configJson: String = "{}"
    val faceFiles = ConcurrentHashMap<String, File>()
    // 按 fileKey 解析的版本号
    val faceVersions = ConcurrentHashMap<String, Int>()

    /** 钱包原始卡面 URL 到渲染结果文件的映射 */
    val urlFaces = ConcurrentHashMap<String, File>()
    val urlFaceKeys = ConcurrentHashMap<String, String>()
    val urlHitCount = AtomicLong(0L)
    val urlMissCount = AtomicLong(0L)
    val putOkCount = AtomicLong(0L)
    val putFailCount = AtomicLong(0L)
    val configOkCount = AtomicLong(0L)

    val localConfigHits = AtomicLong(0L)
    val localConfigMisses = AtomicLong(0L)
}
