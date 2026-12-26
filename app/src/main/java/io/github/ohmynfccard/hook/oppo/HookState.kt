package io.github.ohmynfccard.hook.oppo

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.View
import io.github.ohmynfccard.data.CardBalance
import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.api.MethodHook
import org.json.JSONObject
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** 
 * 按卡面 URL 观测到的元数据
 * 名称、类型、余额
 */
internal data class FaceMeta(val name: String, val type: String?, val balance: CardBalance?)

/**
 * 门禁卡的真实元数据
 */
internal data class EntranceMeta(
    val cardName: String,
    val cardImgUrl: String,
    val localImgPath: String,
    val localImgSelPath: String,
    val appCode: String,
)

/** OPPO 卡面 Hook 引擎的共享可变状态与静态配置表 */
internal object HookState {
    val handles = CopyOnWriteArrayList<MethodHook.Unhook>()
    @Volatile var installed = false
    @Volatile var armed = false
    @Volatile var configReceiverRegistered = false
    @Volatile var walletPackage: String = OppoFaceHookEngine.WALLET_PACKAGE

    val mainHandler = Handler(Looper.getMainLooper())
    val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ohmynfccard-oppo-worker").apply { isDaemon = true }
    }

    val viewToIdentity = Collections.synchronizedMap(WeakHashMap<View, CardIdentity>())
    val viewToLastUrl = Collections.synchronizedMap(WeakHashMap<View, String>())
    val urlToIdentity = ConcurrentHashMap<String, CardIdentity>()

    /** 每个卡面 URL 对应观测到的元数据 */
    val urlMeta = ConcurrentHashMap<String, FaceMeta>()

    val entranceMeta = ConcurrentHashMap<String, EntranceMeta>()
    val aidType = ConcurrentHashMap<String, String>()

    val bitmapCache = ConcurrentHashMap<String, Bitmap>()

    val detected = ConcurrentHashMap<String, JSONObject>()

    /** 
     * 是否已观测到过至少一张卡
     * 未就绪时的空快照表示未知，不能用来清空面板卡片
     */
    @Volatile var cardsSnapshotReady: Boolean = false

    val lastReportAt = AtomicLong(0L)
    val pairCount = AtomicLong(0L)
    val captureCount = AtomicLong(0L)
    val widgetHits = AtomicLong(0L)
    val fileReplacements = AtomicLong(0L)
    val recordedModels = AtomicLong(0L)
    val replaceCount = AtomicLong(0L)
    val attemptedHooks = AtomicLong(0L)
    val installedHooks = AtomicLong(0L)
    val missedTargets = CopyOnWriteArrayList<String>()
    val faceSource = ConcurrentHashMap<String, AtomicLong>()
    val hitLogged = ConcurrentHashMap<String, AtomicBoolean>()

    // heartbeat & 计数器
    // 用于让区分未注入和未没观测到卡片
    @Volatile var processName: String = ""
    @Volatile var isMainProcess: Boolean = false
    @Volatile var classLoaderName: String = ""
    val observedModels = AtomicLong(0L)
    val reportedCards = AtomicLong(0L)
    val sentCardKeys = ConcurrentHashMap.newKeySet<String>()
    val installedLabels = ConcurrentHashMap.newKeySet<String>()
    val skippedNoIdentity = AtomicLong(0L)
    val skipPlaceholder = AtomicLong(0L)
    val lastFaceSource = ConcurrentHashMap<String, String>()
    @Volatile var lastHookReportAt: Long = 0L
    @Volatile var heartbeatSent = false
    @Volatile var heartbeatContext: Context? = null
    @Volatile var applicationHookInstalled = false

    const val CONFIG_CHANGED_ACTION = "io.github.ohmynfccard.CONFIG_CHANGED"

    const val MAX_URL_LOGS = 20
    const val MAX_DEOPTIMIZE = 400
    val lspLogTick = AtomicLong(0L)
    const val MAX_LOCAL_BYTES = 3 * 1024 * 1024
    const val MAX_FACE_BYTES = 700 * 1024
    const val MAX_FACE_LONG_SIDE = 1600

    val CARD_FACE_CONTAINERS = setOf(
        "com.finshell.finui.widget.atomic.FinBigCardFaceView",
        "com.finshell.finui.widget.atomic.card.FinCustomCardView",
        "com.finshell.finui.widget.atomic.FinSmallCardFaceView",
        "com.finshell.finui.widget.atomic.card.FinUINfcCardFaceView",
    )

    /** 按显式方法名 Hook 的 CNIV String 加载方法 */
    val CNIV_NAMES = setOf(
        "setImageUrl", "setImageBitmap", "setImageUrlByTemp", "setSvgUrl",
        "A0", "x0", "y0", "d1", "e1", "g1", "h1", "i1", "j1", "k1",
        "a1", "b1",
    )

    /** CONFIG/PUT 时主动重载已注册视图 */
    const val ACTIVE_REFRESH_ENABLED = false

    /** H-E 亮度 loadBitmapSync 返回值覆盖 */
    const val BRIGHTNESS_SYNC_HOOK_ENABLED = false

    val CONTAINER_METHODS = mapOf(
        "com.finshell.finui.widget.atomic.FinBigCardFaceView" to setOf("setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.card.FinCustomCardView" to setOf("setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.FinSmallCardFaceView" to setOf("setImageBitmap", "setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.card.FinUINfcCardFaceView" to setOf("showCardImg"),
    )

    /** 卡片模型 getter */
    val CARD_MODEL_GETTERS = linkedMapOf(
        // 键为 5.52+/5.53.0 已对 dex 核对过的类位置
        "com.nearme.wallet.db.NfcCard" to setOf("getCardImg", "getNewCardImg", "getLocalImgPath"),
        "com.nearme.wallet.db.NfcCardDetail" to setOf("getCardImg", "getCardImgUrl", "getLocalImgPath"),
        "com.nearme.nfc.domain.transit.rsp.CardDetailRsp" to setOf("getCardImg", "getNewCardImg"),
        "com.nearme.pay.domain.rsp.CardDetailRspVo" to setOf("getCardImg"),
        "com.nearme.common.domain.rsp.PayCardInfo" to setOf("getCardImg"),
        "com.nearme.pay.domain.rsp.PayCardInfoExtra" to setOf("getCardImg"),
        "com.finshell.wallet.supercard.net.rsp.CardInfo" to setOf("getCardImg"),
        "com.nearme.wallet.db.CarInfo" to setOf("getCardImg"),
        "com.nearme.wallet.db.EntranceCard" to setOf("getCardImg", "getCardImgUrl", "getLocalImgPath"),
        "com.finshell.wallet.iccoa.net.VerifyIssuerCardRsp" to setOf("getCardImg"),
        "com.finshell.wallet.nfc.bus.net.BackupCard" to setOf("getCardImg"),
    )

    /** 5.52 之前被移动模型类的旧位置，用于目标类不存在时尝试 */
    val MODEL_CLASS_ALIASES = mapOf(
        "com.nearme.common.domain.rsp.PayCardInfo" to listOf("com.nearme.pay.domain.rsp.PayCardInfo"),
        "com.nearme.wallet.db.EntranceCard" to listOf("com.nearme.wallet.entrance.bean.EntranceCard"),
        "com.finshell.wallet.iccoa.net.VerifyIssuerCardRsp" to listOf("com.nearme.iccoa.net.VerifyIssuerCardRsp"),
        "com.finshell.wallet.nfc.bus.net.BackupCard" to listOf("com.nearme.wallet.nfc.bus.net.BackupCard"),
    )

    val NAME_GETTERS = listOf(
        "getCardName", "getDisplayName", "getName", "getNickName", "getCardNickName",
    )

    /** 用于按 aid 关联的 EntranceCard 成员 */
    val ENTRANCE_META_METHODS = setOf(
        "getCardName", "getCardThumbUrl", "getLocalImgSelPath",
        "setCardName", "setLocalImgSelPath",
    )

    val BALANCE_GETTERS = listOf("getAcctAmount", "getBalance")

    /** 钱包原生自定义卡面 */
    val localCustomFace = ConcurrentHashMap<String, String>()

    /** 卡面抓取哈希/次数与根视图抓取落空计数 */
    val viewCapturedHash = ConcurrentHashMap<String, Int>()
    val viewCaptureAttempts = AtomicLong(0L)
    val rootCaptureMiss = AtomicLong(0L)

    /** 模型/setter 观测的线程级重入保护 */
    val recording = ThreadLocal.withInitial { false }
}
