package com.cardpersonality.honor.hook.oppo
import com.cardpersonality.honor.hook.api.HookBridge
import com.cardpersonality.honor.hook.api.MethodHook

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.cardpersonality.honor.hook.CardIdentity
import com.cardpersonality.honor.hook.FaceCapture
import com.cardpersonality.honor.hook.HLog
import com.cardpersonality.honor.hook.LspLogCollector
import com.cardpersonality.honor.hook.ProviderClient
import com.cardpersonality.honor.hook.Wallets
import com.cardpersonality.honor.hook.hookLogged
import com.cardpersonality.honor.hook.safeAfter
import org.json.JSONArray
import org.json.JSONObject
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.matchers.MethodMatcher
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * OPPO / 欧加钱包 ("com.finshell.wallet") card-face engine — r17h3 (5.53.0 adaptation + crash/black-screen hotfix).
 *
 * Ports the friend module's (com.crrashh.opcardcustomizer) OPPO capability onto our legacy
 * XposedBridge + provider architecture:
 *  - widget hooks: CircleNetworkImageView String-loading methods by explicit name ([CNIV_NAMES],
 *    the r16-proven set, covers the 5.53.0 consume-page loader i1) + 4 Fin* container setters;
 *    every String argument that resolves to a configured card is replaced with a **file:// path
 *    inside the wallet private filesDir** so the wallet's own Glide loads it (rounded corners kept);
 *  - model getters (after, read-only): record url -> (aid/appCode/cardType/cardNo, name, balance)
 *    and report cards; 5.52+ moved PayCardInfo/EntranceCard/VerifyIssuerCardRsp/BackupCard to new
 *    packages — both locations are tried ([MODEL_CLASS_ALIASES]);
 *  - brightness: CardCoverSettingUtil#loadBitmapSync grew from (Context,String) to
 *    (Context,String,int,int) in 5.53.0 — matched by name+String arg+Bitmap return, not arity;
 *  - native custom face: EntranceCard.localImgPath precedence + setLocalImgPath observation;
 *  - DAO fallback ([DAO_FALLBACK_ENABLED]): DISABLED in r17h — hooking Room query methods during
 *    DB-init crashed the wallet main process natively; model getters already cover card reporting;
 *  - diagnostics: engine_state widgetHits/fileReplacements/recordedModels/bridgeMode + OpLog;
 *  - CONFIG_CHANGED: clear caches and reload registered (WeakReference) views on the main thread.
 *
 * Fail-open, all wallet processes install, Honor engine untouched; no OPPO device for validation
 * (static only, verified against 欧加钱包_5.53.0.apk dex facts).
 */
object OppoFaceHookEngine {
    const val WALLET_PACKAGE = "com.finshell.wallet"

    private val handles = CopyOnWriteArrayList<MethodHook.Unhook>()
    @Volatile private var installed = false
    @Volatile private var armed = false
    @Volatile private var configReceiverRegistered = false
    @Volatile private var walletPackage: String = WALLET_PACKAGE

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "cardpersonality-oppo-worker").apply { isDaemon = true }
    }

    private val viewToIdentity = Collections.synchronizedMap(WeakHashMap<View, CardIdentity>())
    private val viewToLastUrl = Collections.synchronizedMap(WeakHashMap<View, String>())
    private val urlToIdentity = ConcurrentHashMap<String, CardIdentity>()

    /** friend module metadata per face URL: name/type/balance (read-only observation). */
    private val urlMeta = ConcurrentHashMap<String, FaceMeta>()

    /**
     * r18: the door-card authority is EntranceCard (cardName / localImgPath / localImgSelPath),
     * while the card-pack list binds NfcCard (displayName / cardImg only). Joining by aid lets a
     * NfcCard observation see the native custom cover and the user-renamed title it cannot read.
     */
    private data class EntranceMeta(
        val cardName: String,
        val cardImgUrl: String,
        val localImgPath: String,
        val localImgSelPath: String,
        val appCode: String,
    )

    private val entranceMeta = ConcurrentHashMap<String, EntranceMeta>()
    private val aidType = ConcurrentHashMap<String, String>()

    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val hiddenViews = Collections.synchronizedMap(WeakHashMap<View, String>())

    private val detected = ConcurrentHashMap<String, JSONObject>()
    private val lastReportAt = AtomicLong(0L)
    private val observedLogCount = AtomicLong(0L)
    private val pairCount = AtomicLong(0L)
    private val captureCount = AtomicLong(0L)
    private val widgetHits = AtomicLong(0L)
    private val fileReplacements = AtomicLong(0L)
    private val recordedModels = AtomicLong(0L)
    private val replaceCount = AtomicLong(0L)
    private val attemptedHooks = AtomicLong(0L)
    private val installedHooks = AtomicLong(0L)
    private val missedTargets = CopyOnWriteArrayList<String>()
    private val faceSource = ConcurrentHashMap<String, AtomicLong>()
    private val hitLogged = ConcurrentHashMap<String, AtomicBoolean>()

    // Round-15 diagnostics: heartbeat + counters so the panel can tell "not injected" from
    // "injected but no cards observed".
    @Volatile private var processName: String = ""
    @Volatile private var isMainProcess: Boolean = false
    @Volatile private var classLoaderName: String = ""
    private val observedModels = AtomicLong(0L)
    private val reportedCards = AtomicLong(0L)
    private val sentCardKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val installedLabels = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val skippedNoIdentity = AtomicLong(0L)
    private val skipPlaceholder = AtomicLong(0L)
    private val lastFaceSource = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var lastHookReportAt: Long = 0L
    @Volatile private var heartbeatSent = false
    @Volatile private var daoHooksInstalled = false
    @Volatile private var heartbeatContext: android.content.Context? = null
    @Volatile private var applicationHookInstalled = false
    private val retriesScheduled = AtomicBoolean(false)

    private const val CONFIG_CHANGED_ACTION = "com.cardpersonality.honor.CONFIG_CHANGED"

    private const val MODULE_VERSION = "0.2.35"
    private const val MAX_URL_LOGS = 20
    private const val MAX_DEOPTIMIZE = 400
    private val lspLogTick = AtomicLong(0L)
    private const val MAX_LOCAL_BYTES = 3 * 1024 * 1024
    private const val MAX_FACE_BYTES = 700 * 1024
    private const val MAX_FACE_LONG_SIDE = 1600
    private const val OPPO_FACES_DIR = "oppo_faces"
    private const val OPPO_MAP_FILE = "cardpersonality_oppo_map.json"

    private val CARD_FACE_CONTAINERS = setOf(
        "com.finshell.finui.widget.atomic.FinBigCardFaceView",
        "com.finshell.finui.widget.atomic.card.FinCustomCardView",
        "com.finshell.finui.widget.atomic.FinSmallCardFaceView",
        "com.finshell.finui.widget.atomic.card.FinUINfcCardFaceView",
    )

    /**
     * CNIV String-loading methods hooked by explicit name. Shape-based discovery (hook every
     * String-first void/Glide method) was reverted in the 5.53.0 hotfix: it is re-enableable, but
     * the explicit set below is the one proven stable on-device (r16) and already covers the 5.53.0
     * consume-page loader `i1` (5.52 used `f1`). Names absent in a given wallet simply miss.
     */
    private val CNIV_NAMES = setOf(
        "setImageUrl", "setImageBitmap", "setImageUrlByTemp", "setSvgUrl",
        "A0", "x0", "y0", "d1", "e1", "g1", "h1", "i1", "j1", "k1",
        // r19: deep loaders from the reference module (large bodies, resist ART inlining).
        "a1", "b1",
    )

    /**
     * DAO enumeration fallback. DISABLED in the 5.53.0 hotfix: hooking Room `*_Impl` query methods
     * fired during the wallet's database-init critical path and the main process died silently
     * (native crash, no Java exception) right after `flushed queued cards=1`. Card reporting is
     * fully covered by the model getters, so this fallback is not needed for core functionality.
     * Re-enable only with on-device verification.
     */
    private const val DAO_FALLBACK_ENABLED = false

    /**
     * Active view reload on CONFIG/PUT. DISABLED in r17h2: the loopback bridge reconnects every ~2s
     * (multi-process contention), so reloading every registered card view on each CONFIG made Glide
     * cancel/restart endlessly and the card faces rendered black. The CNIV before-hook already swaps
     * the URL on every natural bind, so faces still apply (rebind/navigate to refresh). Re-enable
     * only with a churn-safe (version-diff) reload + on-device verification.
     */
    private const val ACTIVE_REFRESH_ENABLED = false

    /**
     * H-E brightness `loadBitmapSync` return-override. DISABLED in r17h2: newly matched on 5.53.0
     * (4-arg signature) and overrides a rendering-adjacent return value; suspected in the black-screen
     * regression. The he2 fetchBrightness* URL-arg replacement (r16-proven) stays enabled. Re-enable
     * with on-device verification.
     */
    private const val BRIGHTNESS_SYNC_HOOK_ENABLED = false

    private val CONTAINER_METHODS = mapOf(
        "com.finshell.finui.widget.atomic.FinBigCardFaceView" to setOf("setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.card.FinCustomCardView" to setOf("setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.FinSmallCardFaceView" to setOf("setImageBitmap", "setCardFaceUrl"),
        "com.finshell.finui.widget.atomic.card.FinUINfcCardFaceView" to setOf("showCardImg"),
    )

    /**
     * Card model getters (after, observe only — values never modified). Keys are the 5.52+/5.53.0
     * class locations verified against the shipped dex; [MODEL_CLASS_ALIASES] keeps the older
     * package names so pre-5.52 wallets stay covered. PayCardInfoExtra overrides getCardImg, so it
     * needs its own entry (hooking the base class alone misses the override).
     */
    private val CARD_MODEL_GETTERS = linkedMapOf(
        "com.nearme.wallet.db.NfcCard" to setOf("getCardImg", "getNewCardImg", "getLocalImgPath"),
        "com.nearme.wallet.db.NfcCardDetail" to setOf("getCardImg", "getCardImgUrl", "getLocalImgPath"),
        "com.nearme.nfc.domain.transit.rsp.CardDetailRsp" to setOf("getCardImg", "getNewCardImg"),
        "com.nearme.pay.domain.rsp.CardDetailRspVo" to setOf("getCardImg"),
        "com.nearme.common.domain.rsp.PayCardInfo" to setOf("getCardImg"),
        "com.nearme.pay.domain.rsp.PayCardInfoExtra" to setOf("getCardImg"),
        "com.finshell.wallet.supercard.net.rsp.CardInfo" to setOf("getCardImg"),
        "com.nearme.wallet.db.CarInfo" to setOf("getCardImg"),
        "com.nearme.nfc.domain.door.rsp.CardTheme" to setOf("getCardImg"),
        "com.nearme.wallet.db.EntranceCard" to setOf("getCardImg", "getCardImgUrl", "getLocalImgPath"),
        "com.finshell.wallet.iccoa.net.VerifyIssuerCardRsp" to setOf("getCardImg"),
        "com.finshell.wallet.nfc.bus.net.BackupCard" to setOf("getCardImg"),
    )

    /** Pre-5.52 locations of the moved model classes (tried only when the key class is absent). */
    private val MODEL_CLASS_ALIASES = mapOf(
        "com.nearme.common.domain.rsp.PayCardInfo" to listOf("com.nearme.pay.domain.rsp.PayCardInfo"),
        "com.nearme.wallet.db.EntranceCard" to listOf("com.nearme.wallet.entrance.bean.EntranceCard"),
        "com.finshell.wallet.iccoa.net.VerifyIssuerCardRsp" to listOf("com.nearme.iccoa.net.VerifyIssuerCardRsp"),
        "com.finshell.wallet.nfc.bus.net.BackupCard" to listOf("com.nearme.wallet.nfc.bus.net.BackupCard"),
    )

    private val NAME_GETTERS = listOf(
        "getCardName", "getDisplayName", "getName", "getNickName", "getCardNickName",
    )

    /** r18: EntranceCard members observed for the aid join (url getters/setters hook elsewhere). */
    private val ENTRANCE_META_METHODS = setOf(
        "getCardName", "getCardThumbUrl", "getLocalImgSelPath",
        "setCardName", "setLocalImgSelPath",
    )

    private val BALANCE_GETTERS = listOf("getAcctAmount", "getBalance")

    /** DAO elements are plain Room entities; try every known face-url getter (or its field).
     *  localImgPath precedes the remote URLs, mirroring the wallet's own display precedence. */
    private val FACE_URL_GETTERS_FOR_DAO = listOf(
        "getCardImg", "getNewCardImg", "getLocalImgPath",
        "getCardImgUrl", "getImgUrl", "getImageUrl", "getCardFaceUrl",
    )

    /**
     * Room DAO fallback groups: 5.52+ moved the generated `*_Impl` classes to
     * `com.nearme.wallet.room.dao.*` (stable names); the returned entities are obfuscated
     * public-field beans (`d60.x` in 5.53.0, `f60.x` in 5.52.0 — package shifts per build), so
     * entities are read by field name, never by class name. First present class of each group wins.
     */
    private val DAO_CANDIDATE_GROUPS = listOf(
        listOf(
            "com.nearme.wallet.room.dao.NfcCardRoomDao_Impl",
            "com.nearme.wallet.db.NfcCardRoomDao_Impl",
            "com.nearme.wallet.db.NfcCardDao_Impl",
        ),
        listOf(
            "com.nearme.wallet.room.dao.NfcCardDetailRoomDao_Impl",
            "com.nearme.wallet.db.NfcCardDetailRoomDao_Impl",
            "com.nearme.wallet.db.NfcCardDetailDao_Impl",
        ),
        listOf(
            "com.nearme.wallet.room.dao.EntranceCardRoomDao_Impl",
        ),
        // BankCardRoomDao is deliberately NOT hooked: its entity (d60.c) carries no face URL and
        // keys on virtualCardNo instead of aid, so it would report faceless duplicate bank cards.
        // Bank cards arrive via PayCardInfo/CardDetailRspVo/NfcCard (cardType "1") with real URLs.
    )

    /** Entities without a cardType member need a type hint derived from the DAO that produced them. */
    private fun daoTypeHint(daoClassName: String): String? {
        val simple = daoClassName.substringAfterLast('.')
        return when {
            simple.startsWith("EntranceCard") -> "access"
            simple.startsWith("NfcCardDetail") -> "transit"
            else -> null // NfcCard entities carry their own cardType
        }
    }

    private data class FaceMeta(val name: String, val type: String?, val balance: String)

    private data class MapEntry(val file: String, val fileKey: String, val version: Int)

    /** url -> wallet-side replacement map (memory cache of the JSON on disk). */
    private val urlToFile = ConcurrentHashMap<String, MapEntry>()
    @Volatile private var mapLoaded = false

    /**
     * Active wallet-native custom faces: identity.fileKey -> existing local file path.
     * The wallet (AutoSwitchListAdapter etc.) prefers EntranceCard.localImgPath over the remote
     * default cardImg while the file exists. While such a custom face is active the local path is
     * reported as faceUrl (the panel cannot download it, so the captured original wins) and the
     * default http URL must not invalidate the local original — otherwise the panel re-downloads
     * and prefers the default face.
     */
    private val localCustomFace = ConcurrentHashMap<String, String>()

    /**
     * Per-thread reentrancy guard for model/setter observation. Hooked getters can be re-invoked
     * reflectively from inside an after-hook; without this guard a getter that observes itself
     * recurses to StackOverflowError and breaks the wallet's UI binding (whole-wallet black screen).
     */
    private val recording = ThreadLocal.withInitial { false }

    // ================================================================ install

    fun install(classLoader: ClassLoader, processName: String?, walletPackage: String = WALLET_PACKAGE) {
        if (installed) return
        installed = true
        this.walletPackage = walletPackage
        this.processName = processName ?: ""
        this.classLoaderName = classLoader.toString()
        // Round-16: relaxed default-process detection (OPPO may use pkg or pkg:main).
        this.isMainProcess = this.processName.isEmpty() ||
            this.processName == walletPackage ||
            this.processName == "$walletPackage:main"
        try {
            ProviderClient.walletPackage = walletPackage
            // Round-18: OPPO IPC is the loopback socket bridge (ContentProvider is unreachable
            // because of targetSdk 36 package visibility; non-main processes have no Context).
            OppoBridge.start(walletPackage) { engineStateJson() }
            OppoBridge.setConfigListener { refreshAll() }
            OppoBridge.setConnectedListener { forceReportNow() }
            OppoBridge.setCardSnapshotSupplier { cardsJson() }
            OppoFaceServer.start { OppoFaceServer.urlsFromCards(cardsJson()) }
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
        // Round-16: NO process gate — every process installs the hooks (class lookups simply miss
        // where the classes are absent) and every process proves injection with a heartbeat.
        try {
            sendHeartbeat("install")
        } catch (_: Throwable) {
        }
        try {
            installApplicationHook(classLoader)
        } catch (_: Throwable) {
        }
        try {
            hookModelGetters(classLoader)          // model observation (all processes)
            hookLocalImgSetters(classLoader)       // native theme set/reset observation
            hookEntranceMeta(classLoader)          // r18 door name/cover authority join
            hookNetworkImageViews(classLoader)     // CNIV String loaders (shape-discovered)
            hookContainers(classLoader)            // Fin* containers
            hookBrightnessLoader(classLoader)      // H-E brightness
            hookBrightnessFetch(classLoader)       // H-E2 brightness fetch
            hookDaoQueries(classLoader, "install") // DAO enumeration fallback (all processes)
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
        // r19: break ART inlining of the hooked one-line getters/loaders (async, capped).
        deoptimizeHookCallers(classLoader)
        // Heartbeat retries (also covers the case where the context is unavailable right now).
        startHeartbeatLoop()
        // DAO classes may not be loaded at install time: retry once after 3 s.
        mainHandler.postDelayed({
            try {
                hookDaoQueries(classLoader, "delayed")
            } catch (_: Throwable) {
            }
        }, 3_000L)
        // Round-18: config/faces arrive over the loopback bridge (no provider prewarm needed).
    }
    fun isArmed(): Boolean = armed

    // ================================================================ model getters (read-only)

    private fun hookModelGetters(cl: ClassLoader) {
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

    /** After-hook entry: guarded against reentrancy (hooked getters re-invoked from within). */
    private fun recordModel(card: Any?, url: String, className: String, getterName: String) {
        if (recording.get()) return
        recording.set(true)
        try {
            recordModelInner(card, url, className, getterName)
        } finally {
            recording.set(false)
        }
    }

    /** After-hook body: identity + metadata + report; never modifies the getter value. */
    private fun recordModelInner(card: Any?, url: String, className: String, getterName: String) {
        if (card != null && className.contains("EntranceCard")) updateEntranceMeta(card)
        val meta = metaOf(card, className)
        urlMeta[url] = meta
        observedModels.incrementAndGet()
        val direct = identityOf(card, className)
        if (direct == null) skippedNoIdentity.incrementAndGet()
        var identity = direct ?: fallbackIdentity(url, className, getterName)
        // r18: the door authority row has no cardType; keep the family the NfcCard observation
        // established for this aid (e.g. ebike) instead of splitting one card into two entries.
        if (className.contains("EntranceCard")) {
            aidType[identity.id]?.let { known ->
                if (known != identity.type) identity = identity.copy(type = known)
            }
        }
        aidType[identity.id] = identity.type
        aliasUrl(url, identity)
        var effective = syncLocalCustomFace(identity, card, url)
        // r18: a stale localImgPath (file deleted) must fall back to the remote default exactly
        // like the wallet does; reporting the dead path sanitized to null left the card faceless.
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
                "first $className#$getterName id=${identity.id} type=${identity.type}",
            )
        }
        // While a wallet-native custom face is active, report its local path as faceUrl: the
        // panel cannot download it (other app's private dir), so the captured original wins.
        // Reporting null would keep the stale default URL via the panel merge; reporting the
        // remote default would make the panel download (and possibly prefer) the default face.
        val reportUrl = localCustomFace[identity.fileKey] ?: sanitizedFaceUrl(effective)
        recordCard(identity, reportUrl, meta.name, meta.balance)
        handleFaceSource(identity, effective)
        val n = recordedModels.get()
        if (n <= MAX_URL_LOGS) {
            OppoBridge.oplog(
                "oppo",
                "model-record",
                "#$n src=${className.substringAfterLast('.')}::$getterName " +
                    "id=${identity.id} type=${identity.type} name=${meta.name} balance=${meta.balance}",
            )
        }
    }

    /**
     * Mirrors the wallet's own face precedence (AutoSwitchListAdapter: localImgPath wins while
     * File(path).exists(), else the remote cardImg) and keeps [localCustomFace] in sync. Entities
     * that expose localImgPath but report it empty/gone clear the state, so a native-theme reset
     * lets the remote URL become authoritative again. Returns the effective face source.
     */
    private fun syncLocalCustomFace(identity: CardIdentity, card: Any?, url: String): String {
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
        // Entities without a localImgPath member (e.g. NfcCard) cannot speak for the custom face:
        // the EntranceCard join speaks for them; without a join an active local custom keeps
        // precedence over their remote default URL.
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

    private fun localCustomOf(card: Any): String? {
        // Read the FIELD directly, never invoke getLocalImgPath(): that getter is itself hooked,
        // so calling it here would re-enter recordModel -> syncLocalCustomFace -> localCustomOf
        // infinitely (StackOverflowError -> wallet page binding fails -> whole-wallet black screen).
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

    private fun supportsLocalCustom(card: Any): Boolean {
        return try {
            card.javaClass.methods.any { it.name == "getLocalImgPath" && it.parameterCount == 0 } ||
                fieldByName(card, "localImgPath") != null
        } catch (_: Throwable) {
            false
        }
    }

    /** r18: two-wheeler keys ride the door applet (appCode looks like door) but carry ebike marks. */
    private fun ebikeMarker(card: Any?): Boolean {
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

    private fun extMapValue(card: Any, key: String): String? = try {
        val map = card.javaClass.methods
            .firstOrNull { it.name == "getCardExtDataMap" && it.parameterCount == 0 }
            ?.invoke(card) as? Map<*, *>
        map?.get(key)?.toString()
    } catch (_: Throwable) {
        null
    }

    private fun fileExists(path: String): Boolean = try {
        File(path).isFile
    } catch (_: Throwable) {
        false
    }

    /** Wallet precedence: localImgPath first, then the selected/cropped localImgSelPath. */
    private fun entranceLocalOf(aid: String): String? {
        val meta = entranceMeta[aid] ?: return null
        for (path in listOf(meta.localImgPath, meta.localImgSelPath)) {
            if (path.isNotBlank() && !isHttpUrl(path) && fileExists(path)) return path
        }
        return null
    }

    /** Field-only read (never invokes hooked getters) of the door authority row. */
    private fun updateEntranceMeta(card: Any): String? {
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

    /** Re-report a door card from the joined authority (name/cover reset or rename included). */
    private fun reportEntrance(aid: String) {
        val meta = entranceMeta[aid] ?: return
        val type = aidType[aid] ?: if (ebikeText(meta.appCode)) "ebike" else "access"
        val identity = CardIdentity(type, aid, meta.cardName.ifBlank { aid })
        val face = entranceLocalOf(aid) ?: meta.cardImgUrl.takeIf { isHttpUrl(it) }
        if (face != null) {
            urlMeta[face] = FaceMeta(meta.cardName, type, "")
            aliasUrl(face, identity)
        }
        recordCard(identity, face, meta.cardName)
        if (face != null) handleFaceSource(identity, face)
    }

    /**
     * r18: observe the EntranceCard members the card-pack list never calls (name / selected local
     * cover / thumb). After-hook reads fields only and re-reports; guarded like recordModel so a
     * nested getter observation cannot recurse.
     */
    private fun hookEntranceMeta(cl: ClassLoader) {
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
                            if (recording.get()) return@safeAfter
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

    /**
     * r19, ported from oplus-card-customizer (GPL-3.0, attributed in-app): ART inlines one-line
     * method bodies (model getters, CNIV entry points) into their callers, so a hook on the
     * callee is never invoked from compiled callers. Deoptimizing the callers forces real calls.
     * Without this, per-card observation is partial and unstable (some cards never observed).
     * Data-layer getters first (they feed the card list), then view loaders; capped like the
     * reference module to keep wallet startup fast. Runs on the worker, never blocks install.
     */
    private fun deoptimizeHookCallers(cl: ClassLoader) {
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
            className.contains("CardTheme") || className.contains("CarInfo") ||
            className.contains("CardInfo") || className.contains("VerifyIssuer") ||
            className.contains("BackupCard") -> 0
        className.contains("CircleNetworkImageView") -> 1
        className.contains("Fin") -> 2
        else -> 3
    }

    /**
     * Observe EntranceCard#setLocalImgPath (after, read-only): native theme set/reset takes effect
     * immediately, without waiting for the next getter observation.
     */
    private fun hookLocalImgSetters(cl: ClassLoader) {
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
                            if (recording.get()) return@safeAfter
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

    private fun metaOf(card: Any?, className: String): FaceMeta {
        // r18: door renames live in EntranceCard.cardName; NfcCard.displayName keeps the default
        // ("门禁卡5"), so the joined authority name wins whenever it is present.
        val joinedName = firstGetter(card, "getAid")?.let { entranceMeta[it]?.cardName }?.ifBlank { null }
        val name = joinedName ?: NAME_GETTERS.firstNotNullOfOrNull { g -> firstGetter(card, g) } ?: ""
        val type = cardTypeOf(card, className)
        val balance = balanceOf(card)
        return FaceMeta(name, type, balance)
    }

    /**
     * r18: cardType map mirrors the wallet's own NfcCardPageFactory routing (5.53.0 dex):
     * 1/10/12/15=bank, 5/33=transit, 6=door, 21=ebike, 14=campus, 9=carkey. Door-family rows
     * carrying ebike marks (sceneType/subType/subCardType/appCode, e.g. sceneType "ebike") are
     * two-wheeler keys, not access cards. Fallback: appCode door -> access; aid A000000632/D156
     * or appCode kw_/tft_/_bus -> transit; else class hint / typeHint.
     */
    private fun cardTypeOf(card: Any?, className: String, typeHint: String? = null): String? {
        // r18: cardType map mirrors NfcCardPageFactory.createPageBy (5.53.0 disassembly):
        // 21=EBikeCardPage, 14=SchoolCardPage, 9=CarKeyCardPage, 10/12/15=bank/dcep pages.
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

    private fun balanceOf(card: Any?): String {
        for (getter in BALANCE_GETTERS) {
            try {
                val method = card?.javaClass?.methods?.firstOrNull {
                    it.name == getter && it.parameterCount == 0
                }
                val value = if (method != null) {
                    method.invoke(card)
                } else {
                    card?.let { fieldByName(it, propertyName(getter))?.get(it) }
                }
                when (value) {
                    is Number -> {
                        val cents = value.toLong()
                        if (cents > 0) return formatCents(cents)
                    }
                    is String -> {
                        val trimmed = value.trim()
                        if (trimmed.isEmpty()) continue
                        val asDouble = trimmed.toDoubleOrNull() ?: continue
                        if (asDouble > 0) return String.format(java.util.Locale.US, "%.2f", asDouble)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return ""
    }

    private fun formatCents(cents: Long): String {
        return try {
            String.format(java.util.Locale.US, "%.2f", cents / 100.0)
        } catch (_: Throwable) {
            (cents / 100).toString()
        }
    }

    private fun identityOf(card: Any?, className: String, typeHint: String? = null): CardIdentity? {
        card ?: return null
        return try {
            val type = cardTypeOf(card, className, typeHint) ?: return null
            // Round-25: some OPPO models expose -1/0 placeholders *before* a real card number/AID
            // getter; walk the documented chain and take the first meaningful value.
            // Round-26: AID/appCode are stable identities; a numeric card number is often a
            // *duplicate* row of the same transit card, so prefer the letters-based AID first.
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
        className.contains("CardTheme") -> "transit"
        else -> null
    }

    private fun fallbackIdentity(
        url: String,
        className: String,
        source: String,
        typeHint: String? = null,
    ): CardIdentity {
        val hash = sha256Hex(url).take(24)
        return CardIdentity(
            type = typeFallbackForClass(className) ?: typeHint ?: "transit",
            id = "url:$hash",
            name = metaOf(null, className).name.ifEmpty { "未识别卡（$source）" },
        )
    }

    /** Getter first; 5.52+ Room entities are public-field beans without getters (field fallback). */
    private fun firstGetter(target: Any?, getterName: String): String? {
        target ?: return null
        return try {
            val method = target.javaClass.methods.firstOrNull {
                it.name == getterName && it.parameterCount == 0
            }
            val value = if (method != null) {
                method.invoke(target)
            } else {
                fieldByName(target, propertyName(getterName))?.get(target)
            }
            when (value) {
                null -> null
                is String -> value.trim().ifEmpty { null }
                is Number -> value.toString()
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** `getCardImg` -> `cardImg` (the Room column/field name). */
    private fun propertyName(getterName: String): String =
        if (getterName.startsWith("get") && getterName.length > 3) {
            getterName[3].lowercaseChar() + getterName.substring(4)
        } else {
            getterName
        }

    private fun fieldByName(target: Any, name: String): java.lang.reflect.Field? {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
            try {
                val field = cls.getDeclaredField(name)
                field.isAccessible = true
                return field
            } catch (_: Throwable) {
            }
            cls = cls.superclass
        }
        return null
    }

    // ================================================================ widget hooks

    private fun hookNetworkImageViews(cl: ClassLoader) {
        val cls = try {
            Class.forName("com.finshell.finui.widget.imageview.CircleNetworkImageView", false, cl)
        } catch (t: Throwable) {
            recordMiss("class:CircleNetworkImageView", t)
            return
        }
        var installedMethods = 0
        for (method in cls.declaredMethods) {
            if (method.name !in CNIV_NAMES) continue
            if (method.parameterCount < 1) continue
            if (method.parameterTypes[0] != String::class.java) continue
            installedMethods++
            val unhook = attemptHook("cniv:${method.name}/${method.parameterCount}") {
                method.isAccessible = true
                HookBridge.hookMethod(method, object : MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam?) {
                        try {
                            param ?: return
                            handleWidgetCall(param)
                        } catch (_: Throwable) {
                        }
                    }
                })
            }
            if (unhook != null) handles.add(unhook)
        }
        if (installedMethods == 0) recordMiss("methods:CNIV", null)
        OppoBridge.oplog("oppo", "cniv-hooks", "methods=$installedMethods")
    }

    private fun hookContainers(cl: ClassLoader) {
        for ((className, methodNames) in CONTAINER_METHODS) {
            try {
                val cls = Class.forName(className, false, cl)
                var count = 0
                for (method in cls.declaredMethods) {
                    if (method.name !in methodNames) continue
                    if (method.parameterCount < 1) continue
                    if (method.parameterTypes[0] != String::class.java) continue
                    count++
                    val unhook = attemptHook("container:${className.substringAfterLast('.')}#${method.name}") {
                        method.isAccessible = true
                        HookBridge.hookMethod(method, object : MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam?) {
                                try {
                                    param ?: return
                                    handleWidgetCall(param)
                                } catch (_: Throwable) {
                                }
                            }
                        })
                    }
                    if (unhook != null) handles.add(unhook)
                }
                if (count == 0) recordMiss("methods:$className", null)
            } catch (t: Throwable) {
                recordMiss("container:$className", t)
            }
        }
    }

    /**
     * Friend module `interceptCall` equivalent: for every String argument that resolves to one of
     * our configured OPPO cards, replace it with the wallet-side `file://` face; when the card has
     * no custom face, schedule an original-face snapshot (R2) for real card-face views.
     */
    private fun handleWidgetCall(param: MethodHook.MethodHookParam) {
        val args = param.args ?: return
        if (args.isEmpty()) return
        val host = param.thisObject
        val hostView = host as? View
        val isFace = isCardFace(host, hostView)
        var replacedAny = false
        for (i in args.indices) {
            val url = args[i] as? String ?: continue
            if (url.isEmpty()) continue
            if (url.startsWith("file://")) continue
            val identity = lookupIdentity(hostView, url) ?: continue
            // Register the live view so a CONFIG/PUT arriving while the wallet UI is already
            // showing can reload it (refreshAll) — otherwise the face only appears after the
            // user navigates away and back.
            if (hostView != null) viewToLastUrl[hostView] = url
            val replacement = resolveReplacement(identity, url)
            if (replacement != null) {
                args[i] = replacement
                replacedAny = true
                bumpSource("file")
                fileReplacements.incrementAndGet()
                noteReplace(identity, "widget#${(host?.javaClass?.simpleName ?: "?")}")
                if (isFace) widgetHits.incrementAndGet()
                val reportUrl = localCustomFace[identity.fileKey] ?: sanitizedFaceUrl(url)
                recordCard(identity, reportUrl, urlMeta[url]?.name ?: "", urlMeta[url]?.balance ?: "")
            } else if (isFace) {
                if (OppoBridge.resolveFace(identity) == null) {
                    val captureView = (hostView as? ImageView) ?: innerFaceView(host)
                    if (captureView != null) {
                        scheduleCapture(captureView, identity, "widget")
                        scheduleViewFaceCapture(captureView, identity, "widget")
                    } else {
                        // Round-26: OPPO Fin* containers are self-drawn (not ImageView) — capture
                        // the rendered container/root view instead, or read its bitmap field.
                        scheduleRootCapture(hostView ?: (host as? View), identity, "widget-root")
                    }
                }
            }
        }
        if (replacedAny) {
            if (hostView != null) {
                val identity = lookupIdentity(hostView, "")
                if (identity != null) viewToIdentity[hostView] = identity
            }
        }
    }

    /** Friend module isCardFace: target class is a container, or an ancestor within 8 parents is. */
    private fun isCardFace(target: Any?, view: View?): Boolean {
        if (target != null && target.javaClass.name in CARD_FACE_CONTAINERS) return true
        var current: View? = view
        var depth = 0
        while (current != null && depth < 8) {
            if (current.javaClass.name in CARD_FACE_CONTAINERS) return true
            current = current.parent as? View
            depth++
        }
        return false
    }

    private fun innerFaceView(host: Any?): ImageView? {
        if (host is ImageView) return host
        val view = host as? View ?: return null
        for (name in listOf("card_img", "iv_card_img", "smallCardFaceView", "nfc_consume_card_img")) {
            try {
                val id = view.resources.getIdentifier(name, "id", view.context.packageName)
                if (id != 0) (view.findViewById<View>(id) as? ImageView)?.let { return it }
            } catch (_: Throwable) {
            }
        }
        return findFirstImageView(view)
    }

    private fun findFirstImageView(root: View): ImageView? {
        if (root is ImageView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findFirstImageView(root.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    // ================================================================ face source (R2/R3)

    private fun handleFaceSource(identity: CardIdentity, faceUrl: String) {
        val norm = normalizeUrl(faceUrl) ?: return
        // Round-22: wallet-native face changed (or reset) → drop the stale original snapshot.
        val previous = lastFaceSource.put(identity.fileKey, norm)
        if (previous != null && previous != norm) {
            OppoBridge.invalidateOriginal(identity.type, identity.id)
            FaceCapture.invalidate(identity.type, identity.id)
        }
        if (!isHttpUrl(norm)) {
            worker.execute { readLocalFaceAndSend(identity, norm) }
        }
    }

    private fun readLocalFaceAndSend(identity: CardIdentity, path: String) {
        try {
            if (!OppoBridge.originalNeeded(identity.type, identity.id)) return
            val file = File(path)
            if (!file.isFile) {
                bumpSource("none")
                return
            }
            val raw = file.readBytes()
            if (raw.isEmpty() || raw.size > MAX_LOCAL_BYTES) {
                bumpSource("none")
                return
            }
            // r18: same cap as replacement faces (<=1600 long side, <=700KB): the old 2560/q95
            // encode produced base64 lines beyond the bridge limit and the panel dropped them.
            val bytes = shrink(raw) ?: run {
                val bitmap = BitmapFactory.decodeFile(path) ?: return
                val out = encodeJpeg(bitmap, 85)
                bitmap.recycle()
                out
            }
            if (bytes == null || bytes.isEmpty()) {
                bumpSource("none")
                return
            }
            if (OppoBridge.saveOriginal(identity.type, identity.id, bytes)) {
                captureCount.incrementAndGet()
                bumpSource("file")
                OppoBridge.sendOriginal(identity.type, identity.id, bytes)
                OppoBridge.oplog("oppo", "local-file-captured", "${identity.id} ${bytes.size}B")
            } else {
                bumpSource("none")
            }
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "local-file-fail", t.javaClass.simpleName)
            bumpSource("none")
        }
    }

    private val viewCapturedHash = ConcurrentHashMap<String, Int>()
    private val viewCaptureAttempts = AtomicLong(0L)

    /**
     * Round-25: OPPO captureCount=0 root cause — the OPPO path never captured the wallet's current
     * face from the bound ImageView (Honor's FaceCapture was not wired here). Capture after the
     * hook hit, retrying until the drawable actually changes (native custom face / 3rd-party
     * opluscustomizer), then persist locally + report ORIGINAL so the editor preview works.
     */
    private val rootCaptureMiss = AtomicLong(0L)

    /**
     * Round-26: capture the currently rendered card face from a self-drawn container (Fin*) or any
     * root View via draw(Canvas), with a short pre-draw delay; fall back to a Bitmap field.
     */
    private fun scheduleRootCapture(view: View?, identity: CardIdentity, source: String) {
        view ?: return
        try {
            if (!OppoBridge.originalNeeded(identity.type, identity.id) &&
                viewCapturedHash.containsKey(identity.fileKey)
            ) {
                return
            }
            // 1) self-drawn containers often keep their bitmap in a field — cheapest path
            reflectBitmapField(view)?.let { bmp ->
                persistViewCapture(identity, bmp, "$source-field")
                return
            }
            // 2) draw the container/root after the next couple of frames (layout ready)
            view.postDelayed({
                try {
                    val w = view.width
                    val h = view.height
                    if (w <= 0 || h <= 0 || !view.isAttachedToWindow) {
                        val miss = rootCaptureMiss.incrementAndGet()
                        if (miss <= MAX_URL_LOGS) {
                            OppoBridge.oplog("oppo", "capture-root-miss", "${identity.id} w=$w h=$h")
                        }
                    } else {
                        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(bitmap)
                        view.draw(canvas)
                        persistViewCapture(identity, bitmap, source)
                    }
                } catch (t: Throwable) {
                    val miss = rootCaptureMiss.incrementAndGet()
                    if (miss <= MAX_URL_LOGS) {
                        OppoBridge.oplog("oppo", "capture-root-miss", "${identity.id} ${t.javaClass.simpleName}")
                    }
                }
            }, 48L)
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "capture-root-miss", t.javaClass.simpleName)
        }
    }

    /** Looks for an android.graphics.Bitmap field in the self-drawn container hierarchy. */
    private fun reflectBitmapField(view: View): android.graphics.Bitmap? {
        return try {
            var cls: Class<*>? = view.javaClass
            var depth = 0
            while (cls != null && depth < 8) {
                for (field in cls.declaredFields) {
                    if (field.type != android.graphics.Bitmap::class.java) continue
                    field.isAccessible = true
                    val value = field.get(view) as? android.graphics.Bitmap ?: continue
                    if (!value.isRecycled && value.width > 0 && value.height > 0) return value
                }
                cls = cls.superclass
                depth++
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun scheduleViewFaceCapture(view: ImageView?, identity: CardIdentity, source: String) {
        view ?: return
        try {
            if (!OppoBridge.originalNeeded(identity.type, identity.id) &&
                viewCapturedHash.containsKey(identity.fileKey)
            ) {
                return
            }
            viewCaptureAttempts.incrementAndGet()
            val listener = object : android.view.ViewTreeObserver.OnPreDrawListener {
                private var frames = 0
                override fun onPreDraw(): Boolean {
                    frames++
                    if (frames > 40 || !view.isAttachedToWindow) {
                        remove()
                        return true
                    }
                    val drawable = view.drawable ?: return true
                    val hash = System.identityHashCode(drawable)
                    if (hash == viewCapturedHash[identity.fileKey]) return true
                    view.post {
                        try {
                            val drawableNow = view.drawable ?: return@post
                            val bitmapNow = drawableToBitmapSafe(drawableNow) ?: return@post
                            remove()
                            persistViewCapture(identity, bitmapNow, source)
                        } catch (_: Throwable) {
                        }
                    }
                    return true
                }

                private fun remove() {
                    try {
                        if (view.viewTreeObserver.isAlive) {
                            view.viewTreeObserver.removeOnPreDrawListener(this)
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
            view.viewTreeObserver.addOnPreDrawListener(listener)
            if (viewCaptureAttempts.get() <= MAX_URL_LOGS) {
                OppoBridge.oplog("oppo", "capture-view-scheduled", "${identity.id} src=$source")
            }
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "capture-view-fail", t.javaClass.simpleName)
        }
    }

    private fun persistViewCapture(identity: CardIdentity, bitmap: android.graphics.Bitmap, source: String) {
        try {
            val bytes = encodeJpeg(bitmap, 95) ?: encodeJpeg(bitmap, 85)
            val hash = System.identityHashCode(bitmap)
            viewCapturedHash[identity.fileKey] = hash
            if (bytes == null || bytes.isEmpty()) {
                bitmap.recycle()
                return
            }
            if (OppoBridge.saveOriginal(identity.type, identity.id, bytes)) {
                captureCount.incrementAndGet()
                bumpSource("bitmap")
                OppoBridge.sendOriginal(identity.type, identity.id, bytes)
                if (captureCount.get() <= MAX_URL_LOGS) {
                    OppoBridge.oplog(
                        "oppo",
                        "capture-view-ok",
                        "${identity.id} src=$source bytes=${bytes.size}",
                    )
                }
            }
            bitmap.recycle()
        } catch (_: Throwable) {
            try {
                bitmap.recycle()
            } catch (_: Throwable) {
            }
        }
    }

    private fun drawableToBitmapSafe(drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap? {
        return try {
            val w = drawable.intrinsicWidth
            val h = drawable.intrinsicHeight
            if (w <= 0 || h <= 0) return null
            val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    private fun scheduleCapture(view: ImageView, identity: CardIdentity, source: String) {
        try {
            if (!OppoBridge.originalNeeded(identity.type, identity.id)) return
            FaceCapture.schedule(view, identity)
            captureCount.incrementAndGet()
            bumpSource("bitmap")
            if (captureCount.get() <= MAX_URL_LOGS) {
                OppoBridge.oplog("oppo", "capture-scheduled", "${identity.id} src=$source")
            }
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "capture-fail", t.javaClass.simpleName)
        }
    }

    // ================================================================ wallet-side file replacement

    /**
     * Resolves a face URL to a `file://` path in the wallet's private filesDir:
     *  1. wallet map cache (survives provider outage) when the config version matches;
     *  2. otherwise fetch our rendered JPEG from the provider, re-encode (long side <=1600,
     *     q88 down to <=700KB) and write `files/oppo_faces/card_<md5>.jpg`, updating the map.
     * Returns null on any failure (caller keeps the original URL).
     */
    /**
     * Round-18: pure local replacement — the panel pushes rendered faces over the loopback bridge
     * and the wallet stores them in `files/cardpersonality/faces/`; we only swap the URL argument
     * with that local `file://` path (no provider, no Context, no network).
     */
    private fun resolveReplacement(identity: CardIdentity, url: String): String? {
        return try {
            // identity first; on mismatch fall back to the exact source URL the panel pushed with PUT.
            val face = OppoBridge.resolveFace(identity) ?: OppoBridge.resolveFaceByUrl(url)
            if (face == null) {
            OppoBridge.oplog("oppo", "replace-miss", "id=${sha256Hex(identity.id).take(10)} url=${maskUrl(url)}")
                return null
            }
            bumpSource("file")
            OppoBridge.oplog(
                "oppo",
                "replace-hit",
                "id=${sha256Hex(identity.id).take(10)} keyHash=${sha256Hex(face.fileKey).take(12)}",
            )
            "file://" + face.file.absolutePath
        } catch (t: Throwable) {
            OppoBridge.oplog("oppo", "file-replace-fail", t.javaClass.simpleName)
            null
        }
    }
    /** Friend module constraint: source long side <=1600, JPEG q88 stepping down to <=700KB. */
    private fun shrink(bytes: ByteArray): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_FACE_LONG_SIDE * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val longSide = maxOf(bitmap.width, bitmap.height)
            if (longSide > MAX_FACE_LONG_SIDE) {
                val scale = MAX_FACE_LONG_SIDE.toFloat() / longSide
                val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
            var quality = 88
            var out: ByteArray? = null
            while (quality >= 40) {
                val candidate = encodeJpeg(bitmap, quality) ?: break
                if (candidate.size <= MAX_FACE_BYTES || quality == 40) {
                    out = candidate
                    break
                }
                quality -= 8
            }
            bitmap.recycle()
            out
        } catch (_: Throwable) {
            null
        }
    }

    private fun ensureMapLoaded() {
        if (mapLoaded) return
        synchronized(urlToFile) {
            if (mapLoaded) return
            mapLoaded = true
            try {
                val ctx = ProviderClient.appContext() ?: return
                val file = File(ctx.filesDir, OPPO_MAP_FILE)
                if (!file.isFile) return
                val json = JSONObject(file.readText(Charsets.UTF_8))
                val keys = json.keys()
                while (keys.hasNext()) {
                    val url = keys.next()
                    val o = json.optJSONObject(url) ?: continue
                    val f = o.optString("file", "")
                    if (f.isEmpty()) continue
                    urlToFile[url] = MapEntry(
                        file = f,
                        fileKey = o.optString("fileKey", ""),
                        version = o.optInt("version", 0),
                    )
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun persistMap() {
        try {
            val ctx = ProviderClient.appContext() ?: return
            val json = JSONObject()
            for ((url, entry) in urlToFile) {
                json.put(
                    url,
                    JSONObject()
                        .put("file", entry.file)
                        .put("fileKey", entry.fileKey)
                        .put("version", entry.version),
                )
            }
            val file = File(ctx.filesDir, OPPO_MAP_FILE)
            val tmp = File(file.absolutePath + ".tmp")
            tmp.writeText(json.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (_: Throwable) {
        }
    }

    // ================================================================ H-E brightness

    private fun hookBrightnessLoader(cl: ClassLoader) {
        if (!BRIGHTNESS_SYNC_HOOK_ENABLED) return
        for (className in listOf(
            "com.finshell.finui.utils.CardCoverSettingUtil\$Companion",
            "com.finshell.finui.utils.CardCoverSettingUtil",
        )) {
            try {
                val cls = Class.forName(className, false, cl)
                // 5.52: (Context,String); 5.53: (Context,String,int,int). Match by name + String
                // url arg at index 1 + Bitmap return, never by arity. The synthetic $default
                // wrapper delegates here, so hooking the real method covers both call paths.
                val methods = cls.declaredMethods.filter {
                    it.name == "loadBitmapSync" && it.parameterCount >= 2 &&
                        it.parameterTypes[1] == String::class.java &&
                        it.returnType == Bitmap::class.java
                }
                for (method in methods) {
                    val unhook = attemptHook("he:$className#loadBitmapSync") {
                        method.isAccessible = true
                        HookBridge.hookMethod(method, object : MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam?) {
                                try {
                                    val url = param?.args?.getOrNull(1) as? String ?: return
                                    val bitmap = customBitmap(url) ?: return
                                    param.result = bitmap
                                } catch (_: Throwable) {
                                }
                            }
                        })
                    }
                    if (unhook != null) handles.add(unhook)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun hookBrightnessFetch(cl: ClassLoader) {
        for (className in listOf(
            "com.finshell.finui.utils.CardCoverSettingUtil",
            "com.finshell.finui.utils.CardCoverSettingUtil\$Companion",
        )) {
            try {
                val cls = Class.forName(className, false, cl)
                val methods = cls.declaredMethods.filter { it.name.startsWith("fetchBrightnessUnderTextView") }
                for (method in methods) {
                    val stringIndex = method.parameterTypes.indexOf(String::class.java)
                    if (stringIndex < 0) continue
                    val unhook = attemptHook("he2:$className#${method.name}") {
                        method.isAccessible = true
                        HookBridge.hookMethod(method, object : MethodHook() {
                            override fun beforeHookedMethod(param: MethodHookParam?) {
                                try {
                                    val url = param?.args?.getOrNull(stringIndex) as? String ?: return
                                    val identity = lookupIdentity(null, url) ?: return
                                    val replacement = resolveReplacement(identity, url) ?: return
                                    param.args[stringIndex] = replacement
                                } catch (_: Throwable) {
                                }
                            }
                        })
                    }
                    if (unhook != null) handles.add(unhook)
                }
                if (methods.isNotEmpty()) return
            } catch (_: Throwable) {
            }
        }
    }

    private fun customBitmap(url: String): Bitmap? {
        val identity = lookupIdentity(null, url) ?: return null
        val face = OppoBridge.resolveFace(identity) ?: OppoBridge.resolveFaceByUrl(url) ?: return null
        val key = face.fileKey + "@" + face.version
        bitmapCache[key]?.let { if (!it.isRecycled) return it }
        return try {
            val bytes = face.file.readBytes()
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            bitmapCache[key] = bitmap
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    // ================================================================ identity lookup / refresh

    private fun lookupIdentity(view: View?, url: String): CardIdentity? {
        // URL first: RecyclerView reuses views, so a cached view->identity binding may belong to
        // the previous card. The fresh URL is authoritative whenever it resolves; the view cache
        // is only a fallback for URL variants we have not observed (e.g. brightness fetch).
        val norm = normalizeUrl(url)
        val byUrl = (if (norm != null) urlToIdentity[norm] else null) ?: urlToIdentity[url]
        if (byUrl != null) {
            if (view != null) viewToIdentity[view] = byUrl
            return byUrl
        }
        return if (view != null) viewToIdentity[view] else null
    }

    private fun ensureRefreshReceiver() {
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

    /** CONFIG_CHANGED: invalidate memory caches, then reload every registered view. */
    private fun refreshAll() {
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
        // Config/PUT frames arrive on the bridge RX thread; Glide into(ImageView) and view
        // mutations must run on the main thread.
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
            // CNIV loads directly; Fin* containers are self-drawn wrappers — reload their inner
            // CircleNetworkImageView instead.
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

    // ================================================================ bookkeeping / diagnostics

    private fun attemptHook(label: String, block: () -> MethodHook.Unhook?): MethodHook.Unhook? {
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

    private fun recordMiss(target: String, t: Throwable?) {
        if (missedTargets.size < 80) missedTargets.add(target)
        val detail = if (t != null) "$target (${t.javaClass.simpleName})" else target
        HLog.lim("oppo_miss", 50) { "OPPO target missing: $detail" }
        OppoBridge.oplog("oppo", "hook-miss", detail)
    }

    private fun bumpSource(source: String) {
        faceSource.getOrPut(source) { AtomicLong(0L) }.incrementAndGet()
    }

    private fun noteReplace(identity: CardIdentity, label: String) {
        val n = replaceCount.incrementAndGet()
        HLog.limWithSummary("oppo_replace_${identity.fileKey}", 8) {
            "OPPO face replace $label: ${identity.fileKey} (n=$n)"
        }
        if (n <= MAX_URL_LOGS) {
            OppoBridge.oplog("oppo", "face-applied", "${identity.id} via=$label")
        }
    }

    /**
     * Round-25: filter only real placeholders. Bank/credit-card rows may legitimately report
     * identity=-1 until a card-number/AID is derived (see identityOf), so a bare -1/0 is NOT enough
     * to drop a card anymore — otherwise bank cards disappeared on some OPPO models.
     */
    private fun isPlaceholderCard(identity: CardIdentity, faceUrl: String?, name: String): Boolean {
        val label = name.ifBlank { identity.name }.trim()
        if (label.contains("添加")) return true
        val id = identity.id.trim()
        val idPlaceholder = id.isEmpty() || id == "-1" || id == "0"
        if (!idPlaceholder) return false
        // remaining -1/0/empty ids: transit "add card" tiles and identity-less empty rows only
        if (identity.type == "transit") return true
        return faceUrl.isNullOrBlank() && label.length <= 2
    }

    fun engineStateJson(): String {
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
                .put("daoHooksInstalled", daoHooksInstalled)
                .put("missedCount", missedTargets.size)
                .put("classProbes", probeClasses(null))
                .put("engineVersion", "r19")
                .put("moduleVersion", MODULE_VERSION)
                .put("faceSource", sources)
                .put("missed", JSONArray(missedTargets.toList()))
                .toString()
        } catch (_: Throwable) {
            "{}"
        }
    }

    private fun recordCard(identity: CardIdentity, faceUrl: String?, name: String = "", balance: String = "") {
        // r19 (reference module rule): only the main process may report cards. :temp/:plugin
        // snapshots are stale (their EntranceCard join is empty) and the panel merge overwrites
        // name/faceUrl unconditionally — sub-process reports flipped names back to defaults and
        // replaced local custom paths with remote defaults.
        if (!isMainProcess) return
        if (isPlaceholderCard(identity, faceUrl, name)) {
            skipPlaceholder.incrementAndGet()
            return
        }
        // r18: one physical card must not appear under two families (NfcCard vs EntranceCard view).
        for ((k, v) in detected) {
            if (v.optString("identity") == identity.id && v.optString("type") != identity.type) {
                detected.remove(k)
                OppoBridge.oplog(
                    "oppo", "dedupe-type",
                    "keep=${identity.type} drop=${v.optString("type")} id=${identity.id}",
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
                OppoBridge.oplog("oppo", "dedupe", "keep=${identity.id} drop=$oldIdentity")
            } else {
                // merge into the AID-preferred entry and update its current face/name/balance
                try {
                    duplicate.put("lastSeen", System.currentTimeMillis())
                    if (!name.isBlank()) duplicate.put("name", name)
                    if (faceUrl != null) duplicate.put("faceUrl", faceUrl)
                    if (balance.isNotBlank()) duplicate.put("balance", balance)
                    detected[duplicateKey] = duplicate
                } catch (_: Throwable) {
                }
                OppoBridge.oplog("oppo", "dedupe", "keep=$oldIdentity drop=${identity.id}")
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
            if (balance.isNotBlank()) o.put("balance", balance)
            if (faceUrl != null) o.put("faceUrl", faceUrl) else o.put("faceUrl", JSONObject.NULL)
            detected[key] = o
            reportIfDue()
        } catch (_: Throwable) {
        }
    }

    /** Stable AID-style identity (A0000… / letters+digits), preferred over numeric fallbacks. */
    private fun isAidIdentity(id: String): Boolean {
        val v = id.trim().uppercase()
        if (v.length < 10) return false
        if (v.startsWith("A0000006")) return true
        return v.firstOrNull()?.isLetter() == true && v.count { it.isDigit()} >= 6
    }

    /** URL key for dedupe: decoded, query/fragment stripped, lowercased. */
    private fun dedupeUrl(raw: String?): String? {
        val v = raw?.trim().orEmpty()
        if (v.isEmpty() || v == "null") return null
        return try {
            java.net.URLDecoder.decode(v, "UTF-8")
                .substringBefore('?')
                .substringBefore('#')
                .removePrefix("file://")
                .lowercase()
                .takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            v.lowercase()
        }
    }
    private fun reportIfDue() {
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

    /** Sends the complete detected snapshot and tracks which keys were actually emitted. */
    private fun sendAllDetected() {
        if (!isMainProcess) return
        val arr = JSONArray()
        for (o in detected.values) arr.put(o)
        OppoBridge.sendCards(arr.toString())
        sentCardKeys.addAll(detected.keys)
        reportedCards.set(sentCardKeys.size.toLong())
        lastHookReportAt = System.currentTimeMillis()
        sendHeartbeat("hook-report")
    }

    /** Round-19: bridge (re)connected / panel asked — reset the throttle and push everything now. */
    fun forceReportNow() {
        try {
            lastReportAt.set(0L)
            sendAllDetected()
        } catch (_: Throwable) {
        }
    }

    /** Round-19: full detected-card snapshot for the bridge REQ_CARDS pull protocol. */
    fun cardsJson(): String {
        return try {
            val arr = JSONArray()
            for (o in detected.values) arr.put(o)
            arr.toString()
        } catch (_: Throwable) {
            "[]"
        }
    }

    // ================================================================ heartbeat / DAO fallback

    /**
     * Round-18 reliable heartbeat over the loopback bridge: no Context, no provider; the panel
     * records it per process (HELLO) so injection state and class probes are visible in the UI.
     */
    private fun installApplicationHook(cl: ClassLoader) {
        // Round-18: no Application#onCreate hook needed — the bridge has no Context dependency.
    }

    private fun sendHeartbeat(reason: String) {
        try {
            OppoBridge.sendHello(reason)
        } catch (_: Throwable) {
        }
    }

    /**
     * Round-19: classProbes are derived from the hooks that were actually installed, not from
     * Class.forName at heartbeat time (wallet class loaders/reference paths made raw probes false
     * even though the hooks were live). `probesSource:"hooks"` tells the panel the semantics.
     */
    private fun probeClasses(cl: ClassLoader?): String {
        val probes = JSONObject()
        probes.put("CircleNetworkImageView", installedLabels.any { it.startsWith("cniv:") })
        probes.put("NfcCard", installedLabels.any { it.startsWith("model:") })
        probes.put("NfcCardRoomDao_Impl", daoHooksInstalled || installedLabels.any { it.startsWith("dao:") })
        probes.put("FinBigCardFaceView", installedLabels.any { it.startsWith("container:") })
        probes.put("CardCoverSettingUtil", installedLabels.any { it.startsWith("he:") || it.startsWith("he2:") })
        probes.put("EntranceCard", installedLabels.any { it.startsWith("entrance:") || it.startsWith("localimg:") })
        probes.put("probesSource", "hooks")
        return probes.toString()
    }
    /** Round-18: periodic HELLO over the bridge (also proves injection per process). */
    private fun startHeartbeatLoop() {
        try {
            mainHandler.postDelayed(object : Runnable {
                override fun run() {
                    try {
                        sendHeartbeat("periodic")
                    } catch (_: Throwable) {
                    }
                    try {
                        // r20: push self-collected LSPosed/module logs every 4th tick (~60s).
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
     * DAO enumeration fallback: Room `*_Impl` DAO classes return the full card list (0-arg methods
     * returning List) even when no UI ever calls the model getters — hooking them makes card
     * reporting independent of the card-face screens being visited.
     */
    private fun hookDaoQueries(cl: ClassLoader, phase: String) {
        if (!DAO_FALLBACK_ENABLED) return
        if (daoHooksInstalled && phase == "install") return
        var installedAny = false
        for (group in DAO_CANDIDATE_GROUPS) {
            var cls: Class<*>? = null
            var className = group.first()
            var lastError: Throwable? = null
            for (candidate in group) {
                try {
                    cls = Class.forName(candidate, false, cl)
                    className = candidate
                    break
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            if (cls == null) {
                if (phase == "install") recordMiss("dao:${group.first()}", lastError)
                continue
            }
            val typeHint = daoTypeHint(className)
            val methods = cls.declaredMethods.filter { m ->
                m.parameterCount == 0 && java.util.List::class.java.isAssignableFrom(m.returnType)
            }
            for (method in methods) {
                val label = "dao:${className.substringAfterLast('.')}#${method.name}"
                // The delayed retry must not double-hook methods installed at install time.
                if (label in installedLabels) continue
                val unhook = attemptHook(label) {
                    method.isAccessible = true
                    HookBridge.hookMethod(
                        method,
                        safeAfter("OPPO-dao-$className-${method.name}") { param ->
                            try {
                                val list = param.getResult() as? List<*> ?: return@safeAfter
                                recordDaoCards(list, typeHint)
                            } catch (_: Throwable) {
                            }
                        },
                    )
                }
                if (unhook != null) {
                    handles.add(unhook)
                    installedAny = true
                }
            }
        }
        daoHooksInstalled = daoHooksInstalled || installedAny
        if (installedAny) {
            OppoBridge.oplog("oppo", "dao-hooks", "phase=$phase installed=true")
        } else if (phase != "install") {
            OppoBridge.oplog("oppo", "dao-hooks", "phase=$phase installed=false")
        }
    }

    /** Records every card from a DAO List result (no UI dependency). */
    private fun recordDaoCards(list: List<*>, typeHint: String?) {
        for (item in list) {
            item ?: continue
            try {
                val className = item.javaClass.name
                val url = FACE_URL_GETTERS_FOR_DAO.firstNotNullOfOrNull { g -> firstGetter(item, g) }
                val identity = identityOf(item, className, typeHint)
                if (identity == null) {
                    skippedNoIdentity.incrementAndGet()
                    if (url == null) continue
                }
                val finalIdentity = identity
                    ?: fallbackIdentity(url ?: "dao:$className", className, "dao", typeHint)
                if (url != null) aliasUrl(url, finalIdentity)
                val effective = if (url != null) syncLocalCustomFace(finalIdentity, item, url) else null
                if (effective != null && effective != url) aliasUrl(effective, finalIdentity)
                val meta = url?.let { urlMeta[it] } ?: metaOf(item, className)
                val reportUrl = localCustomFace[finalIdentity.fileKey] ?: sanitizedFaceUrl(effective)
                recordCard(finalIdentity, reportUrl, meta.name, meta.balance)
                if (effective != null) handleFaceSource(finalIdentity, effective) else bumpSource("none")
            } catch (_: Throwable) {
            }
        }
    }

    // ================================================================ URL helpers

    private fun aliasUrl(url: String, identity: CardIdentity) {
        urlToIdentity[url] = identity
        normalizeUrl(url)?.let { urlToIdentity[it] = identity }
    }

    private fun normalizeUrl(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (s.startsWith("file://")) s = s.removePrefix("file://")
        val q = s.indexOf('?')
        if (q > 0) s = s.substring(0, q)
        s = try {
            URLDecoder.decode(s, "UTF-8")
        } catch (_: Throwable) {
            s
        }
        return s.trim().ifEmpty { null }
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun sanitizedFaceUrl(url: String?): String? {
        if (url == null) return null
        val norm = normalizeUrl(url) ?: return null
        return if (isHttpUrl(norm)) norm else null
    }

    private fun maskUrl(url: String): String {
        return try {
            val host = try {
                android.net.Uri.parse(url).host ?: ""
            } catch (_: Throwable) {
                ""
            }
            "len=${url.length} host=$host sha=${sha256Hex(url).take(10)}"
        } catch (_: Throwable) {
            "len=${url.length}"
        }
    }

    private fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray? {
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    private fun sha256Hex(text: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            Integer.toHexString(text.hashCode())
        }
    }
}
