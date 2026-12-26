package io.github.ohmynfccard.hook.xiaomi

import android.net.Uri
import android.os.Handler
import android.os.Looper
import io.github.ohmynfccard.data.CardTypes
import io.github.ohmynfccard.data.Hashing
import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.BuildConfig
import io.github.ohmynfccard.hook.LspLogCollector
import io.github.ohmynfccard.hook.ProviderClient
import io.github.ohmynfccard.hook.Wallets
import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.api.MethodHook
import io.github.ohmynfccard.hook.balance.WalletBalanceExtractors
import io.github.ohmynfccard.hook.hookLogged
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.net.URLDecoder
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Xiaomi smart-card (小米智能卡, `com.miui.tsmclient`) card-face engine — reworked in 0.2.31.
 *
 * ## Why this rework
 *
 * The shipped wallet (26.10.09.4.f) is fully name-obfuscated: `CustomGlideUrl` is
 * `com.miui.tsmclient.util.o0` (DEX `source_file = CustomGlideUrl.java`), `RequestManager` is
 * `com.bumptech.glide.l` (`t(Object) -> com.bumptech.glide.k`) and `RequestBuilder` is
 * `com.bumptech.glide.k`. The previous "look classes up by their English name" discovery therefore
 * missed everything; and a `file://` **String** replacement cannot be loaded by Glide's String model
 * (`UrlUriLoader` only accepts http/https, `StringLoader` only asset paths).
 *
 * ## Discovery (all via [DexClassIndex], which reads the wallet's own `source_file` debug strings)
 *
 *  1. `source == "CustomGlideUrl.java"` → the class whose super has `source == "GlideUrl.java"`; hook
 *     its `public static (String) -> Object` factory. This is the primary interception point: every
 *     card-face URL goes through it (`CardInfo.getCardArt()` → `o0.i(url)` → `RequestManager.t(...)`).
 *     Replacement value is a **`java.io.File`** — every one of the 39 call sites in this APK consumes
 *     the result with `move-result-object` + `invoke-virtual l.t(Object)`, i.e. `RequestManager.load(Object)`,
 *     so a `File` model is type-safe there and Glide's `FileLoader` decodes it locally.
 *  2. `source == "RequestManager.java"` → the obfuscated `RequestManager`; hook the single-argument
 *     `load(...)`-shaped method(s) (param String/Object/Uri/File, return type is a Glide class such as
 *     `k`). Argument is replaced with the same `File` (type-safe only for Object/File params).
 *  3. Fallback: any `com.miui.tsmclient.util.*` class with a `static (String) -> Object` method whose
 *     super's `source_file` is `GlideUrl.java`, in case the exact source string differs in another build.
 *  4. `CardInfo` (name is stable) + `subclassesOf("…CardInfo")` → after-hook their zero-arg String
 *     getters (`getCardArt`, `getImageUrl`, `getCarKeyFace`, …) to report the real card id/name/type
 *     and alias the URL identity. Return value is never modified here.
 *
 * Everything is fail-open: any failure leaves the wallet's original URL untouched; the discovery runs
 * on a worker thread only (index build budget < 400 ms, see [DexClassIndex.Stats]).
 *
 * ## r3 (real-device feedback after r2 shipped)
 *
 * r2's getter-only evidence missed bank/transit cards because the list adapters read artwork from
 * fields (`BankCardInfo.mCardArt` + ImageUtil, `CardUIInfo.getBackground()`), and its null→transit
 * default mislabelled a `MifareCardInfo` ("MIFARE_ENTRANCE") as transit. r3 adds:
 *  - ThreadLocal binding contexts on `CleanCardListAdapter`, `ChildCardListAdapter` and
 *    `SlideView.bindCard(CardInfo)`; the first factory call inside the binder attributes the exact
 *    URL it receives to the live `CardInfo` (positive evidence, no URL-shape guessing);
 *  - [XiaomiCardClassifier]: live predicates → entity class → raw `mCardType`; unknown types are
 *    never reported as transit;
 *  - live `CardInfo.getCardId()` preferred for identity (`m_…`) over the normalized-URL hash.
 *
 * Diagnostic state (all surfaced in [engineStateJson]): discovery stats, the discovered
 * `CustomGlideUrl` class / super source / factory method, the RequestManager method, the hooked
 * CardInfo classes, installed hook labels, missed targets with reasons, the last replacement
 * (`src` / masked URL / file path / time) and the last 20 observed URLs (values masked).
 */
object XiaomiFaceHookEngine {
    const val WALLET_PACKAGE = "com.miui.tsmclient"

    private const val MAX_LOG_LINES = 24
    private const val MAX_HOOK_LABELS = 30
    private const val MAX_URL_SAMPLES = 20

    /** DEX `source_file` anchors (stable across rename obfuscation). */
    private const val CUSTOM_GLIDE_URL_SOURCE = "CustomGlideUrl.java"
    private const val GLIDE_URL_SOURCE = "GlideUrl.java"
    private const val REQUEST_MANAGER_SOURCE = "RequestManager.java"

    /**
     * Card list surfaces whose binders read the artwork URL from entity FIELDS instead of calling a
     * hooked getter (r3):
     *  - `CleanCardListAdapter` (z7.a) binds bank art from `BankCardInfo.mCardArt` (through
     *    ImageUtil thumbnail URL), transit art from `CardUIInfo.getBackground()` and door art from
     *    `MifareCardInfo.getImageUrl()`; bank/transit never reached the r2 getter hooks.
     *  - `SlideView` (wallet home / card stack) selects the face URL per card type and loads it via
     *    its `c(...)` / `d(...)` helpers → `CustomGlideUrl` factory.
     * Both binders call the `CustomGlideUrl` factory synchronously on the same thread, so a
     * ThreadLocal binding context lets the factory attribute the exact URL it receives to the live
     * `CardInfo` being bound — no URL reconstruction/regex heuristics.
     */
    private const val CLEAN_CARD_LIST_ADAPTER_SOURCE = "CleanCardListAdapter.java"
    private const val CHILD_CARD_LIST_ADAPTER_SOURCE = "ChildCardListAdapter.java"
    private const val SLIDE_VIEW_SOURCE = "SlideView.java"

    /** CardInfo entity class name (not obfuscated in this APK). */
    private const val CARD_INFO_CLASS = "com.miui.tsmclient.entity.CardInfo"

    /** Car-key product entity: `CarKeyCardInfo.getProduct().getCardArt()` is its face URL. */
    private const val PRODUCT_CLASS = "com.miui.tsmclient.entity.Product"

    /** Known card-art getters on `CardInfo` / its subclasses (see work/re/xiaomi dumps). */
    private val CARD_ART_GETTERS = setOf(
        "getCardArt", "getImageUrl", "getCarKeyFace", "getCardFace", "getFaceUrl",
    )

    private const val MAX_CARD_INFO_CLASSES = 12

    private val handles = CopyOnWriteArrayList<MethodHook.Unhook>()
    @Volatile private var installed = false
    @Volatile private var armed = false
    @Volatile private var walletPackage: String = WALLET_PACKAGE

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ohmynfccard-xiaomi-worker").apply { isDaemon = true }
    }

    // detected cards: "<pkg>|<type>:<identity>" -> report JSON object
    private val detected = ConcurrentHashMap<String, JSONObject>()
    /**
     * A URL may be the default artwork of several cards (e.g. two transit cards sharing one
     * background), so each raw/normalized URL maps to a LIST of positively observed identities.
     * Replacement for a bound card uses the live binding identity; the URL list is only used when
     * it is unambiguous (single identity) or for reporting dedupe.
     */
    private val artworkIndex = XiaomiArtworkIndex()
    private val metaById = ConcurrentHashMap<String, CardMeta>()

    /**
     * URLs (exact + normalized) that were returned by a hooked card-art getter — the ONLY positive
     * card evidence for the generic `CustomGlideUrl` funnel. Written exclusively by
     * [reportCardInfo]; a URL that merely passed through the factory never lands here (review P1:
     * no self-reinforcing "known").
     */
    private val cardArtObserved = ConcurrentHashMap.newKeySet<String>()

    private val observedUrls = AtomicLong(0L)
    private val recordedCards = AtomicLong(0L)
    private val replacedUrls = AtomicLong(0L)
    private val factoryHooks = AtomicLong(0L)
    private val requestManagerHooks = AtomicLong(0L)
    private val cardInfoHooks = AtomicLong(0L)
    private val cardArtUrls = AtomicLong(0L)
    private val skippedNonFace = AtomicLong(0L)
    private val lastReportAt = AtomicLong(0L)
    private val attemptedHooks = AtomicLong(0L)
    private val installedHooks = AtomicLong(0L)
    private val bindingHooks = AtomicLong(0L)
    private val bindingHits = AtomicLong(0L)
    private val bindingAdopted = AtomicLong(0L)
    private val missedTargets = CopyOnWriteArrayList<String>()
    private val hitLogged = ConcurrentHashMap<String, AtomicBoolean>()

    /** labels of installed hooks (diagnostics), bounded by [MAX_HOOK_LABELS]. */
    private val hookLabels = CopyOnWriteArrayList<String>()

    /** Recent observed URLs (masked), newest last, bounded by [MAX_URL_SAMPLES]. */
    private val urlSamples = ArrayDeque<String>()

    @Volatile private var discovery: DexClassIndex.Stats? = null
    @Volatile private var customGlideUrlClass: String = "miss"
    @Volatile private var customGlideUrlSuperSource: String = "miss"
    @Volatile private var customGlideUrlFactory: String = "miss"
    @Volatile private var requestManagerClass: String = "miss"
    @Volatile private var requestManagerMethod: String = "miss"
    private val cardInfoClasses = CopyOnWriteArrayList<String>()

    @Volatile private var cardListAdapterClass: String = "miss"
    @Volatile private var cardListBindMethod: String = "miss"
    private val cardListAdapterClasses = CopyOnWriteArrayList<String>()
    @Volatile private var slideViewClass: String = "miss"
    @Volatile private var slideViewBindMethod: String = "miss"

    @Volatile private var lastReplacement: JSONObject? = null

    @Volatile private var processName: String = ""
    private val lspLogTick = AtomicLong(0L)
    @Volatile private var isMainProcess: Boolean = false
    @Volatile private var classLoaderName: String = ""
    @Volatile private var lastHookReportAt: Long = 0L
    @Volatile private var heartbeatSent: Boolean = false

    private data class CardMeta(val name: String, val type: String?)

    /** Live card currently being bound by a UI adapter; consumed by the first factory call inside it. */
    private data class BindingContext(val card: Any, val via: String)

    private val bindingContext = ThreadLocal<BindingContext?>()

    // ================================================================ install

    fun install(classLoader: ClassLoader, processName: String?, pkg: String = WALLET_PACKAGE) {
        if (installed) return
        installed = true
        walletPackage = pkg
        this.processName = processName ?: ""
        classLoaderName = classLoader.toString()
        classLoaderRef = classLoader
        isMainProcess = this.processName.isEmpty() ||
            this.processName == walletPackage ||
            this.processName == "$walletPackage:main"
        try {
            ProviderClient.walletPackage = walletPackage
            XiaomiBridge.start(walletPackage) { engineStateJson() }
            XiaomiBridge.setConfigListener { onConfigChanged() }
            XiaomiBridge.setConnectedListener { forceReportNow() }
            XiaomiBridge.setCardSnapshotSupplier { cardsJson() }
            XiaomiBridge.setOriginalInvalidatedListener { _, _ -> /* no bitmap cache in this engine */ }
        } catch (_: Throwable) {
        }
        try {
            sendHeartbeat("install")
        } catch (_: Throwable) {
        }
        // Discovery is deliberately worker-only: building the DEX index costs far too much for the
        // wallet's startup thread (see DexClassIndex docs). Retry once when the class loader's dex
        // elements were not readable yet.
        worker.execute {
            try {
                // No warm-up sleep: onPackageReady runs before the wallet builds its card list, and the
                // replacement only wins if the factory is hooked before Glide is asked for a face.
                var index = buildIndex(classLoader)
                if (index.classCount == 0) {
                    Thread.sleep(1_500L)
                    index = buildIndex(classLoader)
                }
                discovery = index.stats
                hookCustomGlideUrlFactory(index)
                hookRequestManager(index)
                if (factoryHooks.get() == 0L) hookFactoryFallback(index)
                hookCardArtGetters(index)
                hookCardBindingPaths(index)
                armed = handles.isNotEmpty()
                val summary = "discovery dex=${index.dexCount} classes=${index.classCount} " +
                    "ms=${index.stats.elapsedMs} failed=${index.stats.failedSources.size} " +
                    "factory=${customGlideUrlFactory} requestManager=${requestManagerClass} " +
                    "cardInfo=${cardInfoHooks.get()} binders=${bindingHooks.get()} hooks=${handles.size}"
                HLog.i("Xiaomi engine r3: $summary")
                XiaomiBridge.oplog("armed", summary)
                if (factoryHooks.get() == 0L && requestManagerHooks.get() == 0L) {
                    recordMiss(
                        "discovery",
                        "no factory and no RequestManager hook; customGlideUrlClass=$customGlideUrlClass " +
                            "factory=$customGlideUrlFactory",
                    )
                }
            } catch (t: Throwable) {
                HLog.e("Xiaomi discovery failed (fail-open)", t)
                recordMiss("discovery", t.javaClass.simpleName + ": " + t.message)
            } finally {
                armed = handles.isNotEmpty()
            }
        }
        startHeartbeatLoop()
    }

    fun isArmed(): Boolean = armed

    /**
     * Builds the DEX index from the wallet class loader, with one extra fallback.
     *
     * The class-loader route reads hidden `BaseDexClassLoader.pathList → dexElements`; those fields
     * exist on every ART build we target, but if a future build renames them the index comes back
     * empty. In that case ask the wallet's own [android.content.pm.ApplicationInfo] for its APK /
     * split paths (available in the wallet's main process, which is where the card UI lives).
     */
    private fun buildIndex(classLoader: ClassLoader): DexClassIndex {
        var index = DexClassIndex.fromClassLoader(classLoader)
        if (index.classCount > 0) return index
        try {
            val ctx = ProviderClient.appContext()
            val info = ctx?.applicationInfo ?: return index
            val files = ArrayList<java.io.File>(2)
            info.sourceDir?.takeIf { it.isNotBlank() }?.let { files.add(java.io.File(it)) }
            info.splitSourceDirs?.forEach { path ->
                if (path.isNotBlank()) files.add(java.io.File(path))
            }
            files.removeAll { !it.isFile }
            if (files.isNotEmpty()) {
                HLog.i("Xiaomi discovery: dexElements unreadable, falling back to sourceDir (${files.size} apk)")
                index = DexClassIndex.fromFiles(files)
            }
        } catch (_: Throwable) {
        }
        return index
    }

    // ================================================================ 1) CustomGlideUrl factory

    /**
     * Primary hook: `CustomGlideUrl`'s static `Object x(String)` factory. Located by DEX source file
     * and verified as `static (String) -> Object` by reflection before hooking.
     */
    private fun hookCustomGlideUrlFactory(index: DexClassIndex) {
        val candidates = index.bySource { it == CUSTOM_GLIDE_URL_SOURCE }
        if (candidates.isEmpty()) {
            recordMiss("factory:bySource", "no class with source_file=$CUSTOM_GLIDE_URL_SOURCE")
            return
        }
        var hooked = 0
        for (ref in candidates) {
            val superSource = ref.superDescriptor?.let { index.byName(it)?.sourceFile }
            if (customGlideUrlClass == "miss") {
                customGlideUrlClass = ref.binaryName()
                customGlideUrlSuperSource = superSource ?: "unknown"
            }
            val cls = loadClass(ref) ?: continue
            for (method in cls.declaredMethods) {
                if (!isFactoryShape(method)) continue
                if (hookFactoryMethod(method, cls, "factory")) hooked++
            }
        }
        if (hooked == 0) {
            recordMiss(
                "factory:shape",
                "CustomGlideUrl classes=${candidates.size} but no static (String)->Object method",
            )
        }
    }

    /**
     * Fallback (spec B3): scan `com.miui.tsmclient.util.*` for a `static (String) -> Object` method on
     * a class whose super's `source_file` is `GlideUrl.java` — protects against a build where the
     * `CustomGlideUrl.java` source string is missing/renamed.
     */
    private fun hookFactoryFallback(index: DexClassIndex) {
        if (factoryHooks.get() > 0L) return
        val utilPrefix = "Lcom/miui/tsmclient/util/"
        var examined = 0
        for (ref in index.classes) {
            if (factoryHooks.get() > 0L) break
            if (!ref.descriptor.startsWith(utilPrefix)) continue
            val superSource = ref.superDescriptor?.let { index.byName(it)?.sourceFile }
            if (superSource != GLIDE_URL_SOURCE) continue
            examined++
            val cls = loadClass(ref) ?: continue
            for (method in cls.declaredMethods) {
                if (!isFactoryShape(method)) continue
                if (hookFactoryMethod(method, cls, "factory-fallback")) {
                    if (customGlideUrlClass == "miss") customGlideUrlClass = ref.binaryName()
                    if (customGlideUrlSuperSource == "miss") customGlideUrlSuperSource = superSource
                    break
                }
            }
        }
        if (factoryHooks.get() == 0L) {
            recordMiss("factory:fallback", "util classes with GlideUrl super examined=$examined, none hooked")
        }
    }

    /** Reference signature: `static (String) -> Object` (the reference module's slot 0). */
    private fun isFactoryShape(method: Method): Boolean {
        if (!Modifier.isStatic(method.modifiers)) return false
        if (method.isSynthetic || method.name.startsWith("<")) return false
        if (method.parameterCount != 1) return false
        if (method.parameterTypes[0] != String::class.java) return false
        // Must return Object: returning a java.io.File from a narrower declared type would break the
        // verifier at the call site (the reference relies on the Object-typed factory as well).
        return method.returnType == Any::class.java
    }

    private fun hookFactoryMethod(method: Method, owner: Class<*>, labelPrefix: String): Boolean {
        val label = "$labelPrefix:${owner.name.substringAfterLast('.')}#${method.name}(String)->Object"
        if (!hookedTargets.add(label)) return false
        val unhook = attemptHook(label) {
            method.isAccessible = true
            HookBridge.hookMethod(method, object : MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam?) {
                    try {
                        param ?: return
                        val url = param.args.firstOrNull() as? String ?: return
                        if (!isHttpUrl(url)) return
                        // r3: the adapter/home binder placed the live CardInfo in this thread's
                        // context. Consume it on the first factory call so an unconsumed context can
                        // never leak onto a later unrelated image load.
                        val boundIdentity = adoptPendingCard(url)
                        val face = resolveFaceFor(url, "factory", boundIdentity) ?: return
                        // Replacement MUST be a java.io.File: every call site passes the result to
                        // RequestManager.load(Object), and Glide's FileLoader decodes File models.
                        param.setResult(face.file)
                        noteReplacement("factory", url, face)
                    } catch (_: Throwable) {
                    }
                }
            })
        }
        if (unhook == null) return false
        handles.add(unhook)
        factoryHooks.incrementAndGet()
        customGlideUrlFactory = "${owner.name}#${method.name}"
        addHookLabel(label)
        HLog.i("Xiaomi factory hook: ${owner.name}#${method.name} (${owner.superclass?.name})")
        return true
    }

    // ================================================================ 2) RequestManager fallback

    /**
     * Fallback hook (spec B2): the obfuscated `RequestManager`'s single-argument `load(...)` overloads.
     * Shape: one parameter of String/Object/Uri/File whose return type is a Glide class (`k` /
     * `com.bumptech.glide.*`). The argument is replaced with a `java.io.File` when the face exists and
     * the parameter is Object/File (type-safe); String/Uri overloads are only recorded.
     */
    private fun hookRequestManager(index: DexClassIndex) {
        val candidates = index.bySource { it == REQUEST_MANAGER_SOURCE }
        if (candidates.isEmpty()) {
            recordMiss("requestManager:bySource", "no class with source_file=$REQUEST_MANAGER_SOURCE")
            return
        }
        var hooked = 0
        for (ref in candidates) {
            val cls = loadClass(ref) ?: continue
            for (method in cls.declaredMethods) {
                if (!isRequestManagerLoadShape(method)) continue
                if (hookRequestManagerMethod(method, cls, ref)) hooked++
            }
        }
        if (hooked == 0) {
            recordMiss(
                "requestManager:shape",
                "RequestManager classes=${candidates.size} but no load-shaped method",
            )
        }
    }

    private fun isRequestManagerLoadShape(method: Method): Boolean {
        if (method.isSynthetic || method.name.startsWith("<")) return false
        if (method.parameterCount != 1) return false
        val param = method.parameterTypes[0]
        val paramOk = param == Any::class.java || param == String::class.java ||
            param == Uri::class.java || param == File::class.java
        if (!paramOk) return false
        val ret = method.returnType
        if (ret == Void.TYPE || ret.isPrimitive) return false
        val retName = ret.name
        return retName.contains("bumptech.glide") || ret.simpleName == "k"
    }

    private fun hookRequestManagerMethod(
        method: Method,
        owner: Class<*>,
        ref: DexClassIndex.ClassRef,
    ): Boolean {
        val paramType = method.parameterTypes[0]
        val label = "requestManager:${owner.name.substringAfterLast('.')}#${method.name}" +
            "(${paramType.simpleName})->${method.returnType.simpleName}"
        if (!hookedTargets.add(label)) return false
        val allowsFile = paramType == Any::class.java || paramType == File::class.java
        val typeSafe = allowsFile || paramType == String::class.java || paramType == Uri::class.java
        val unhook = attemptHook(label) {
            method.isAccessible = true
            HookBridge.hookMethod(method, object : MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam?) {
                    try {
                        param ?: return
                        val args = param.args
                        if (args.isEmpty()) return
                        val raw = args[0] ?: return
                        val url = when (raw) {
                            is String -> raw
                            is Uri -> raw.toString()
                            is File -> raw.absolutePath
                            else -> modelUrl(raw)
                        } ?: return
                        if (!isHttpUrl(url)) return
                        val face = resolveFaceFor(url, "requestManager") ?: return
                        if (allowsFile) {
                            args[0] = face.file
                            noteReplacement("requestManager", url, face)
                        } else {
                            // `load(String)` / `load(Uri)` cannot carry a File model without breaking
                            // the declared parameter type; URL was still recorded above.
                            HLog.lim("xiaomi_rm_skip_${paramType.simpleName}", 5) {
                                "Xiaomi RequestManager ${method.name}(${paramType.simpleName}) recorded " +
                                    "but not replaced (type-safe replacement requires Object/File param)"
                            }
                        }
                    } catch (_: Throwable) {
                    }
                }
            })
        }
        if (unhook == null) return false
        handles.add(unhook)
        requestManagerHooks.incrementAndGet()
        requestManagerClass = ref.binaryName()
        requestManagerMethod = "${owner.name}#${method.name}(${paramType.simpleName})"
        addHookLabel(label)
        if (!typeSafe) {
            recordMiss(label, "unexpected parameter type " + paramType.name)
        }
        HLog.i("Xiaomi RequestManager hook: ${owner.name}#${method.name}(${paramType.simpleName})")
        return true
    }

    /** Best-effort URL extraction from a custom Glide model object (e.g. a GlideUrl wrapper). */
    private fun modelUrl(model: Any): String? {
        return try {
            if (model is CharSequence) return model.toString()
            val cls = model.javaClass
            val name = cls.name
            val plausible = name.contains("glide", ignoreCase = true) ||
                name.contains("url", ignoreCase = true) ||
                name.contains("image", ignoreCase = true)
            if (!plausible) return null
            for (candidate in listOf("getUrl", "getURL", "getUri", "getFile")) {
                try {
                    val m = cls.getMethod(candidate)
                    if (m.parameterCount != 0) continue
                    val value = m.invoke(model)
                    val url = when (value) {
                        is String -> value
                        is Uri -> value.toString()
                        is File -> value.absolutePath
                        is java.net.URL -> value.toString()
                        else -> null
                    }
                    if (!url.isNullOrBlank()) return url
                } catch (_: Throwable) {
                }
            }
            model.toString().takeIf { isHttpUrl(it) }
        } catch (_: Throwable) {
            null
        }
    }

    // ================================================================ 3) CardInfo getters

    /**
     * Reports real card names/types: hooks zero-arg String card-art getters on `CardInfo` and up to
     * [MAX_CARD_INFO_CLASSES] of its subclasses, then reads `getCardId/getCardName/getCardType` off the
     * receiver. The getter's return value is never modified (the factory hook does the replacement).
     */
    private fun hookCardArtGetters(index: DexClassIndex) {
        val targets = ArrayList<DexClassIndex.ClassRef>()
        index.byName(CARD_INFO_CLASS)?.let { targets.add(it) }
        targets.addAll(index.subclassesOf(CARD_INFO_CLASS))
        // Car-key cards use `CarKeyCardInfo.getProduct().getCardArt()`; `Product` is not a CardInfo
        // subclass, so without this entry their faces would have no positive identity evidence.
        index.byName(PRODUCT_CLASS)?.let { targets.add(it) }
        if (targets.isEmpty()) {
            recordMiss("cardInfo:byName", "no $CARD_INFO_CLASS in index")
            return
        }
        var hookedClasses = 0
        for (ref in targets) {
            if (hookedClasses >= MAX_CARD_INFO_CLASSES) break
            val cls = loadClass(ref) ?: continue
            var hookedHere = 0
            for (method in cls.declaredMethods) {
                if (!isCardArtGetterShape(method)) continue
                if (hookedHere >= CARD_ART_GETTERS.size) break
                if (hookCardArtGetter(method, cls)) hookedHere++
            }
            if (hookedHere > 0) {
                hookedClasses++
                cardInfoClasses.add(cls.name)
            }
        }
        if (cardInfoClasses.isEmpty()) {
            recordMiss("cardInfo:getters", "CardInfo classes=${targets.size} but no card-art getter hooked")
        }
    }

    private fun isCardArtGetterShape(method: Method): Boolean {
        if (method.isSynthetic || method.name.startsWith("<")) return false
        if (method.parameterCount != 0) return false
        if (method.returnType != String::class.java) return false
        return method.name in CARD_ART_GETTERS
    }

    private fun hookCardArtGetter(method: Method, owner: Class<*>): Boolean {
        val label = "cardArt:${owner.name.substringAfterLast('.')}#${method.name}"
        if (!hookedTargets.add(label)) return false
        val unhook = attemptHook(label) {
            method.isAccessible = true
            HookBridge.hookMethod(method, object : MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam?) {
                    try {
                        param ?: return
                        val url = param.getResult() as? String ?: return
                        if (!isHttpUrl(url)) return
                        val card = param.thisObject ?: return
                        reportCardInfo(card, url, "getter:${owner.simpleName}#${method.name}")
                    } catch (_: Throwable) {
                    }
                }
            })
        }
        if (unhook == null) return false
        handles.add(unhook)
        cardInfoHooks.incrementAndGet()
        addHookLabel(label)
        HLog.i("Xiaomi CardInfo getter hook: ${owner.name}#${method.name}")
        return true
    }

    // ================================================================ 3b) UI binding context (r3)

    /**
     * Hooks the two Xiaomi card-list surfaces that load card artwork without going through the r2
     * getter hooks. The hook itself only records "this CardInfo is being bound on this thread";
     * the factory hook consumes it together with the exact URL the wallet passes to Glide.
     */
    private fun hookCardBindingPaths(index: DexClassIndex) {
        hookCleanCardListAdapter(index)
        hookSlideView(index)
    }

    private fun hookCleanCardListAdapter(index: DexClassIndex) {
        // Both list adapters load artwork straight from CardInfo / CardUIInfo fields and end in the
        // same `void (ViewHolder, int)` onBindViewHolder shape (r3 static verification):
        //   CleanCardListAdapter (z7.a)  – CleanSeData.getCardInfo()
        //   ChildCardListAdapter (r3)    – list items are CardInfo directly
        val sources = setOf(CLEAN_CARD_LIST_ADAPTER_SOURCE, CHILD_CARD_LIST_ADAPTER_SOURCE)
        val refs = index.classes.filter { it.sourceFile in sources }
        if (refs.isEmpty()) {
            recordMiss("binding:adapter", "no class with source_file in $sources")
            return
        }
        var hooked = 0
        for (ref in refs) {
            val cls = loadClass(ref) ?: continue
            for (method in cls.declaredMethods) {
                if (!isRecyclerBindShape(method)) continue
                if (hookCardBinder(method, cls, "adapter")) {
                    hooked++
                    if (cardListAdapterClass == "miss") cardListAdapterClass = ref.binaryName()
                    if (!cardListAdapterClasses.contains(ref.binaryName())) {
                        cardListAdapterClasses.add(ref.binaryName())
                    }
                    cardListBindMethod = "${cls.name}#${method.name}"
                }
            }
        }
        if (hooked == 0) {
            recordMiss(
                "binding:adapter:shape",
                "adapter classes=${refs.size} but no void (ViewHolder,int) method",
            )
        }
    }

    private fun hookSlideView(index: DexClassIndex) {
        val refs = index.bySource { it == SLIDE_VIEW_SOURCE }
        if (refs.isEmpty()) {
            recordMiss("binding:slide", "no class with source_file=$SLIDE_VIEW_SOURCE")
            return
        }
        var hooked = 0
        for (ref in refs) {
            val cls = loadClass(ref) ?: continue
            for (method in cls.declaredMethods) {
                if (!isSlideBindShape(method)) continue
                if (hookCardBinder(method, cls, "slide")) {
                    hooked++
                    slideViewClass = ref.binaryName()
                    slideViewBindMethod = "${cls.name}#${method.name}"
                }
            }
        }
        if (hooked == 0) {
            recordMiss(
                "binding:slide:shape",
                "SlideView classes=${refs.size} but no void (CardInfo) method",
            )
        }
    }

    /**
     * `CleanCardListAdapter.onBindViewHolder`: non-static, void, two parameters and the second is a
     * primitive int (position). The first is the obfuscated ViewHolder class (`z7.a$c` here).
     */
    private fun isRecyclerBindShape(method: Method): Boolean {
        if (Modifier.isStatic(method.modifiers)) return false
        if (method.isSynthetic || method.isBridge || method.name.startsWith("<")) return false
        if (method.returnType != Void.TYPE) return false
        if (method.parameterCount != 2) return false
        if (method.parameterTypes[1] != Integer.TYPE) return false
        return !method.parameterTypes[0].isPrimitive
    }

    /** `SlideView.bindCard(CardInfo)`: non-static, void, exactly one CardInfo parameter. */
    private fun isSlideBindShape(method: Method): Boolean {
        if (Modifier.isStatic(method.modifiers)) return false
        if (method.isSynthetic || method.isBridge || method.name.startsWith("<")) return false
        if (method.returnType != Void.TYPE) return false
        if (method.parameterCount != 1) return false
        return method.parameterTypes[0].name == CARD_INFO_CLASS
    }

    private fun hookCardBinder(method: Method, owner: Class<*>, source: String): Boolean {
        val shortOwner = owner.name.substringAfterLast('.')
        val label = "binding:$source:$shortOwner#${method.name}"
        if (!hookedTargets.add(label)) return false
        val unhook = attemptHook(label) {
            method.isAccessible = true
            HookBridge.hookMethod(method, object : MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam?) {
                    try {
                        param ?: return
                        val card = when (source) {
                            "adapter" -> cardFromAdapterBinding(param.thisObject, param.args)
                            "slide" -> cardFromSlideBinding(param.args)
                            else -> null
                        }
                        if (card != null) {
                            bindingHits.incrementAndGet()
                            bindingContext.set(BindingContext(card, source))
                        } else {
                            bindingContext.remove()
                        }
                    } catch (_: Throwable) {
                        bindingContext.remove()
                    }
                }

                override fun afterHookedMethod(param: MethodHookParam?) {
                    // Fail-open hygiene: never leave a card context behind on this thread.
                    try {
                        bindingContext.remove()
                    } catch (_: Throwable) {
                    }
                }
            })
        }
        if (unhook == null) return false
        handles.add(unhook)
        bindingHooks.incrementAndGet()
        addHookLabel(label)
        HLog.i("Xiaomi card binder hook ($source): ${owner.name}#${method.name}")
        return true
    }

    private fun cardFromSlideBinding(args: Array<Any?>?): Any? {
        val card = args?.firstOrNull() ?: return null
        return card.takeIf { isCardInfo(it) }
    }

    /**
     * Reads the live card behind `CleanCardListAdapter.onBindViewHolder(holder, position)`:
     * walks the adapter's superclass chain for List-typed fields (the shipped class stores the
     * CleanSeData list in inherited `g0.l`), takes `[position]`, then calls `getCardInfo()`.
     * Read-only reflection; any mismatch fails closed (no context → factory leaves the URL alone).
     */
    private fun cardFromAdapterBinding(adapter: Any?, args: Array<Any?>?): Any? {
        adapter ?: return null
        val position = args?.getOrNull(1) as? Int ?: return null
        val list = adapterList(adapter, position) ?: return null
        val item = try {
            list.getOrNull(position)
        } catch (_: Throwable) {
            null
        } ?: return null
        if (isCardInfo(item)) return item
        val getter = findNoArgMethod(item.javaClass, "getCardInfo") ?: return null
        return try {
            getter.invoke(item)?.takeIf { isCardInfo(it) }
        } catch (_: Throwable) {
            null
        }
    }

    private val adapterListFields = ConcurrentHashMap<Class<*>, List<Field>>()

    private fun adapterList(adapter: Any, position: Int): List<*>? {
        val fields = adapterListFields.getOrPut(adapter.javaClass) {
            val out = ArrayList<Field>()
            var c: Class<*>? = adapter.javaClass
            var depth = 0
            while (c != null && c != Any::class.java && depth < 8) {
                for (f in c.declaredFields) {
                    if (Modifier.isStatic(f.modifiers)) continue
                    if (!List::class.java.isAssignableFrom(f.type)) continue
                    try {
                        f.isAccessible = true
                        out.add(f)
                    } catch (_: Throwable) {
                    }
                }
                c = c.superclass
                depth++
            }
            // The shipped field is `l`; other List fields (if any in a future build) follow.
            out.sortedBy { if (it.name == "l") 0 else 1 }
        }
        for (field in fields) {
            val list = try {
                field.get(adapter) as? List<*>
            } catch (_: Throwable) {
                null
            } ?: continue
            if (position in list.indices) return list
        }
        return null
    }

    private fun isCardInfo(value: Any): Boolean {
        var c: Class<*>? = value.javaClass
        var depth = 0
        while (c != null && depth < 8) {
            if (c.name == CARD_INFO_CLASS) return true
            c = c.superclass
            depth++
        }
        return false
    }

    private fun findNoArgMethod(cls: Class<*>, name: String): Method? {
        var c: Class<*>? = cls
        var depth = 0
        while (c != null && depth < 8) {
            val method = c.declaredMethods.firstOrNull {
                it.name == name && it.parameterCount == 0 && !it.isSynthetic && !it.isBridge
            }
            if (method != null) {
                try {
                    method.isAccessible = true
                } catch (_: Throwable) {
                }
                return method
            }
            c = c.superclass
            depth++
        }
        return null
    }

    /**
     * Factory-side half: attribute [url] to the card placed in this thread's binding context.
     *
     * The live bound card is ALWAYS reported, even when this URL was already seen for another card:
     * a shared default artwork URL must not collapse multiple cards into one. Returns the bound
     * identity so the factory can resolve the face for that exact card rather than guessing from a
     * single URL→card entry.
     */
    private fun adoptPendingCard(url: String): CardIdentity? {
        val ctx = bindingContext.get() ?: return null
        bindingContext.remove()
        val identity = reportCardInfo(ctx.card, url, ctx.via) ?: return null
        bindingAdopted.incrementAndGet()
        return identity
    }

    // ================================================================ 3c) card reporting

    /**
     * Reads id/name/type off a live CardInfo receiver (or car-key Product), records that card and
     * appends its identity to the URL's alias list. Returns the identity, or null for unknown
     * families. Safe to call repeatedly: counters/log only fire for a NEW (card, URL) evidence pair,
     * while every distinct card sharing the URL is recorded in [detected].
     */
    private fun reportCardInfo(card: Any, url: String, source: String): CardIdentity? {
        val isProduct = card.javaClass.name == PRODUCT_CLASS
        val id = firstGetter(card, ID_GETTERS)
        val rawName = firstGetter(card, NAME_GETTERS) ?: ""
        val rawType = firstGetter(card, TYPE_GETTERS)
        val type = if (isProduct) CardTypes.CARKEY else classifyCard(card, rawType)
        if (type == null) {
            // r3: NEVER default an unrecognised card to transit. Record the raw evidence so the
            // next diagnostic report can extend the classifier if users hit such a card.
            val n = cardArtUrls.incrementAndGet()
            if (n <= MAX_LOG_LINES) {
                XiaomiBridge.oplog(
                    "card-unknown",
                    "#$n src=$source class=${card.javaClass.simpleName} rawType=${rawType?.take(40) ?: "?"} " +
                        "name=${rawName.take(24)} url=${mask(url)}",
                )
            }
            return null
        }
        // r4: BankCardInfo.getCardName() is the generic server title ("Mi Pay"). Mirror the wallet's
        // own TSMCardFunctions.resolveCardName(): prefer the public mBankName field, then the bank
        // product name, and only then the generic title. Other card families keep rawName.
        val name = if (type == CardTypes.BANK) {
            XiaomiCardNaming.displayName(
                type = type,
                rawCardName = rawName,
                bankName = stringField(card, "mBankName"),
                bankProductName = stringField(card, "mCardProductName"),
            )
        } else {
            rawName
        }
        // POSITIVE evidence, recorded before the card is stored: this exact URL came out of the
        // wallet's real card-art getter OR was passed to Glide while the wallet was binding this
        // live CardInfo in a known card-list surface. A generic image load has no context/evidence.
        val normalizedKey = normalizedUrl(url)
        // r3: prefer the live card's own stable id (CardInfo.getCardId() → mAid). The old URL-hash
        // identity collapsed two cards that share one default art URL into a single entry. URL hash
        // remains only as a fallback when the entity has no usable id.
        val identity = identityForCard(id, url, type, name)
        val alreadyForThisCard = identitiesForUrl(url).any { it.type == type && it.id == identity.id }
        if (!alreadyForThisCard) sampleUrl(url)
        cardArtObserved.add(url)
        normalizedKey?.let { cardArtObserved.add(it) }
        // A URL-hash `u_…` record was only a provisional stand-in created before a live CardInfo
        // was available. When the same URL now yields a real `m_<id>` of the same family, drop just
        // that provisional record. Other real `m_…` cards sharing the URL are preserved.
        pruneProvisionalForRealCard(url, identity)
        recordCard(identity, url, name, identity.type, model = card)
        aliasUrl(url, identity)
        if (!id.isNullOrBlank() && name.isNotBlank()) {
            val meta = CardMeta(name, type)
            metaById[id] = meta
            metaById[id.lowercase()] = meta
        }
        if (!alreadyForThisCard) {
            val n = cardArtUrls.incrementAndGet()
            if (n <= MAX_LOG_LINES) {
                XiaomiBridge.oplog(
                    "cardinfo",
                    "#$n src=$source class=${card.javaClass.simpleName} id=${maskIdentityForLog(id ?: "")} " +
                        "name=${name.take(24)} rawType=${rawType?.take(40) ?: "?"} type=$type url=${mask(url)}",
                )
            }
        }
        return identity
    }

    /**
     * Removes URL-hash (`u_…`) provisional records of the SAME family for [url] when a real live id
     * (`m_…`) is now known. Never touches `m_…` aliases or other families: multiple real cards may
     * legitimately share one default artwork URL.
     */
    private fun pruneProvisionalForRealCard(url: String, identity: CardIdentity) {
        for (old in artworkIndex.pruneProvisional(aliasKeys(url), identity)) {
            detected.remove(Wallets.configKey(walletPackage, old.fileKey))
        }
    }

    /** Maps the live wallet card to a CardTypes family using its predicates, class and raw type. */
    private fun classifyCard(card: Any, rawType: String?): String? {
        val isBank = booleanGetter(card, "isBankCard")
        val isMifare = booleanGetter(card, "isMiFareCard")
        val isTransit = booleanGetter(card, "isTransCard")
        val isCarKey = booleanGetter(card, "isDigitalCarKeyCard") ||
            booleanGetter(card, "isBLECarKeyCard") ||
            booleanGetter(card, "isICCOACarKeyCard") ||
            booleanGetter(card, "isTraditionalCarKeyCard")
        return XiaomiCardClassifier.classify(
            rawType = rawType,
            className = card.javaClass.name,
            isBankCard = isBank,
            isMifare = isMifare,
            isTransit = isTransit,
            isCarKey = isCarKey,
        )
    }

    private fun booleanGetter(target: Any, name: String): Boolean {
        return try {
            val method = findZeroArgGetter(target.javaClass, name) ?: return false
            (method.invoke(target) as? Boolean) ?: false
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Reads a public/private String field from the live entity or its superclasses (r4: Xiaomi
     * exposes bank metadata as fields rather than getters, as the wallet's own UI does). Returns
     * null for absent/non-string/blank values; fail-open.
     */
    private fun stringField(target: Any, name: String): String? {
        return try {
            var c: Class<*>? = target.javaClass
            var depth = 0
            while (c != null && c != Any::class.java && depth < 8) {
                val field = c.declaredFields.firstOrNull { it.name == name }
                if (field != null) {
                    try {
                        field.isAccessible = true
                    } catch (_: Throwable) {
                    }
                    val value = field.get(target) as? String ?: return null
                    return value.trim().ifEmpty { null }
                }
                c = c.superclass
                depth++
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    // ================================================================ replacement / recording

    /**
     * Records a card-face-looking URL and returns the rendered face when the panel has one.
     * Returns null to leave the wallet's original URL untouched.
     */
    private fun resolveFaceFor(
        url: String,
        source: String,
        boundIdentity: CardIdentity? = null,
    ): XiaomiBridge.Face? {
        if (!isHttpUrl(url)) return null
        observedUrls.incrementAndGet()
        val candidates = identitiesForUrl(url)
        val faceByUrl = XiaomiBridge.resolveFaceByUrl(url)
        val normalized = normalizedUrl(url)
        val observed = cardArtObserved.contains(url) ||
            (normalized != null && cardArtObserved.contains(normalized))
        val recorded = candidates.isNotEmpty()
        // Review P1 (second pass): `CustomGlideUrl` is the wallet's GENERIC image entry (39 call
        // sites: card list, banners, bulletin icons, cashier rows, preference icons, ...). Only
        // POSITIVE evidence admits a URL:
        //   observed   = a hooked card-art getter returned this exact URL, OR the URL was passed to
        //                the factory while a hooked card-list binder was binding a live CardInfo
        //                (r3 binding context) — the only thing that also unlocks type-default faces;
        //   faceByUrl  = the panel pushed a face for exactly this URL (exact/normalized alias);
        //   recorded   = an earlier pass stored it — and only the two positive paths above ever
        //                append to `artworkIndex`, so this cannot escalate an unknown URL.
        // URL-shape heuristics are NOT used: every "*.png" banner passes them, and writing those
        // into `artworkIndex` would make the same banner "known" on its second load. Unknown URLs
        // stay completely untouched: not recorded, not replaced, not aliased.
        if (!XiaomiFacePolicy.isCardCandidate(
                observedFromCardGetter = observed,
                exactPushedFaceUrl = faceByUrl != null,
                previouslyRecorded = recorded,
            )
        ) {
            skippedNonFace.incrementAndGet()
            return null
        }
        val typed = typeForUrl(url)
        val identity: CardIdentity
        if (boundIdentity != null) {
            // r3: the live binding context is authoritative for WHICH card is loading this URL.
            identity = boundIdentity
        } else if (candidates.size == 1) {
            identity = candidates[0]
        } else if (candidates.size > 1) {
            // Several real cards share this artwork URL and no live binding context tells us which
            // one is on screen. Fail open: never paint card A's face onto card B.
            skippedNonFace.incrementAndGet()
            return null
        } else {
            // r3: resolve the family from explicit URL hints or from the pushed face's own key.
            // NEVER default to transit here: a wrong alias would later override the real CardInfo
            // classification in reportCardInfo().
            val resolvedType = typed?.type ?: faceByUrl?.let { typeFromFaceKey(it.fileKey) }
            if (resolvedType == null) {
                skippedNonFace.incrementAndGet()
                return null
            }
            identity = identityFor(url, resolvedType, typed?.name.orEmpty())
        }
        // Only card-admitted URLs reach urlSamples (privacy: generic banners/icons are not sampled).
        sampleUrl(url)
        val meta = metaForUrl(url, identity.id)
        val name = meta?.name ?: typed?.name.orEmpty().ifBlank { identity.name }
        recordCard(identity, url, name, identity.type)
        // "按卡类型默认卡面" is gated on positive card observation only — never on the generic funnel.
        val allowTypeDefault = XiaomiFacePolicy.allowTypeDefault(observedFromCardGetter = observed)
        val byIdentity = XiaomiBridge.resolveFace(
            identity,
            allowTypeDefault = allowTypeDefault,
        )
        val face = when {
            // Bound/shared URL: resolve strictly for the card being painted. The generic URL→face
            // map is single-valued and may belong to a different card that shares the artwork.
            boundIdentity != null -> byIdentity ?: if (candidates.size <= 1) faceByUrl else null
            candidates.size == 1 -> byIdentity ?: faceByUrl
            else -> faceByUrl ?: byIdentity
        }
        if (face == null) {
            val n = observedUrls.get()
            if (n <= MAX_LOG_LINES) {
                XiaomiBridge.oplog(
                    "url-recorded",
                    "src=$source type=${identity.type} id=${maskIdentityForLog(identity.id)}",
                )
            }
        }
        return face
    }

    /** Extracts the CardTypes family embedded in a pushed bridge key: `pkg|bank:u_…` → `bank`. */
    private fun typeFromFaceKey(fileKey: String): String? {
        return try {
            val scoped = fileKey.substringAfterLast('|')
            val type = if (scoped.startsWith("type:")) scoped.removePrefix("type:") else scoped.substringBefore(':')
            if (type in CardTypes.ALL) type else null
        } catch (_: Throwable) {
            null
        }
    }

    /** Unified balance probing (read-only, fail-open); null keeps the previous reported balance. */
    private fun balanceOfModel(model: Any?): io.github.ohmynfccard.data.CardBalance? {
        model ?: return null
        return try {
            WalletBalanceExtractors.forWalletPackage(walletPackage)?.extract(model)
        } catch (_: Throwable) {
            null
        }
    }

    private fun noteReplacement(source: String, url: String, face: XiaomiBridge.Face) {
        val n = replacedUrls.incrementAndGet()
        try {
            lastReplacement = JSONObject()
                .put("src", source)
                .put("url", maskForState(url))
                .put("file", face.file.absolutePath)
                // keyHint is a hash: the raw fileKey embeds "<type>:<card identity>".
                .put("keyHint", sha256Hex(face.fileKey).take(12))
                .put("at", System.currentTimeMillis())
        } catch (_: Throwable) {
        }
        if (n <= MAX_LOG_LINES) {
            XiaomiBridge.oplog(
                "replace",
                "#$n src=$source file=${face.file.name} url=${mask(url)}",
            )
        }
    }

    private fun recordCard(
        identity: CardIdentity,
        faceUrl: String,
        name: String,
        type: String?,
        model: Any? = null,
    ) {
        val finalType = type ?: identity.type
        val finalIdentity = identity.copy(type = finalType, name = name.ifBlank { identity.name })
        if (isPlaceholder(finalIdentity, name)) return
        val key = Wallets.configKey(walletPackage, finalIdentity.fileKey)
        try {
            val previous = detected[key]
            val balanceJson = balanceOfModel(model)?.toJson() ?: previous?.optJSONObject("balance")
            val prevName = previous?.optString("name").orEmpty()
            val displayName = name.ifBlank {
                finalIdentity.name.ifBlank {
                    if (prevName.isNotBlank() && prevName != defaultName(finalType)) {
                        prevName
                    } else {
                        defaultName(finalType)
                    }
                }
            }
            val o = JSONObject()
                .put("type", finalType)
                .put("identity", finalIdentity.id)
                .put("name", displayName)
                .put("subtitle", "")
                .put("lastSeen", System.currentTimeMillis())
                .put("appElementIds", JSONArray())
                .put("wallet", walletPackage)
                .put("walletKind", Wallets.kindOf(walletPackage))
                .put("walletLabel", Wallets.labelOf(walletPackage))
                .put("faceUrl", faceUrl)
            if (balanceJson != null) o.put("balance", balanceJson)
            detected[key] = o
            aliasUrl(faceUrl, finalIdentity)
            if (previous == null) {
                val n = recordedCards.incrementAndGet()
                if (n <= MAX_LOG_LINES) {
                    XiaomiBridge.oplog(
                        "card",
                        "#$n type=$finalType id=${maskIdentityForLog(finalIdentity.id)} " +
                            "name=${displayName.take(24)}",
                    )
                }
            }
            reportIfDue()
        } catch (_: Throwable) {
        }
    }

    /** Finds a CardInfo meta entry by identity id, then by "url contains the id" (bounded map). */
    private fun metaForUrl(url: String, identity: String?): CardMeta? {
        if (identity != null) {
            metaById[identity]?.let { return it }
            if (identity.startsWith("m_")) metaById[identity.removePrefix("m_")]?.let { return it }
        }
        val lower = url.lowercase()
        for ((id, meta) in metaById) {
            if (id.length >= 4 && lower.contains(id.lowercase())) return meta
        }
        return null
    }

    private fun isPlaceholder(identity: CardIdentity, name: String): Boolean {
        val id = identity.id.trim()
        if (id.isEmpty() || id == "-1" || id == "0" || id == "null") return true
        val label = name.ifBlank { identity.name }.trim()
        return label.contains("添加")
    }

    /** Raw URL plus its normalized form (when different): every alias slot for one artwork URL. */
    private fun aliasKeys(url: String): List<String> {
        val normalized = normalizedUrl(url)
        return if (normalized != null && normalized != url) listOf(url, normalized) else listOf(url)
    }

    /** All distinct positively observed identities mapped to [url] (raw + normalized aliases). */
    private fun identitiesForUrl(url: String): List<CardIdentity> = artworkIndex.owners(aliasKeys(url))

    /**
     * Appends [identity] to every alias slot of [url]. Existing alias entries of the same card are
     * refreshed (name may improve over time); entries of OTHER cards are never overwritten.
     */
    private fun aliasUrl(url: String, identity: CardIdentity) = artworkIndex.add(aliasKeys(url), identity)

    // ================================================================ URL identity / type / name

    private data class TypedUrl(val type: String, val name: String)

    /**
     * Type derived from explicit URL hints only (query values first, then path keywords).
     * r3: returns null when the URL carries no hint — there is NO default transit fallback. The
     * authoritative family always comes from the live CardInfo (getter or binding context).
     */
    private fun typeForUrl(url: String): TypedUrl? {
        val query = queryOf(url)
        for (key in TYPE_QUERY_KEYS) {
            val value = query[key]?.lowercase() ?: continue
            when {
                value == "1" -> return TypedUrl(CardTypes.BANK, "")
                value == "5" || value == "33" -> return TypedUrl(CardTypes.TRANSIT, "")
                value == "6" -> return TypedUrl(CardTypes.ACCESS, "")
                value.contains("door") || value.contains("access") ->
                    return TypedUrl(CardTypes.ACCESS, "")
                value.contains("bank") || value.contains("credit") ->
                    return TypedUrl(CardTypes.BANK, "")
                value.contains("campus") || value.contains("school") ->
                    return TypedUrl(CardTypes.CAMPUS, "")
                value.contains("bus") || value.contains("transit") || value.contains("metro") ->
                    return TypedUrl(CardTypes.TRANSIT, "")
            }
        }
        val path = pathOf(url).lowercase()
        return when {
            path.contains("door") || path.contains("access") -> TypedUrl(CardTypes.ACCESS, "")
            path.contains("bank") || path.contains("credit") -> TypedUrl(CardTypes.BANK, "")
            path.contains("campus") || path.contains("school") -> TypedUrl(CardTypes.CAMPUS, "")
            path.contains("ebike") -> TypedUrl(CardTypes.EBIKE, "")
            else -> null
        }
    }

    /**
     * Fallback identity for a card with no usable live id: stable `cardId`-style query parameter,
     * else a hash of the normalized URL. It is derived only from [url]/[type], never reused from
     * another card's alias (two cards can share one URL).
     */
    private fun identityFor(url: String, type: String, name: String): CardIdentity {
        val normalized = normalizedUrl(url)
        val query = queryOf(url)
        var id = ""
        for (key in ID_QUERY_KEYS) {
            val value = query[key]?.trim() ?: continue
            if (isUsableId(value)) {
                id = value
                break
            }
        }
        val identity = if (id.isNotEmpty()) {
            "m_$id"
        } else {
            "u_" + sha256Hex(normalized ?: url).take(16)
        }
        return CardIdentity(
            type = type,
            id = identity,
            name = name.ifBlank { readableName(url) },
        )
    }

    /** Stable identity from the live CardInfo id when present, else the normalized-URL hash. */
    private fun identityForCard(cardId: String?, url: String, type: String, name: String): CardIdentity {
        val value = cardId?.trim().orEmpty()
        if (isUsableId(value)) {
            return CardIdentity(type = type, id = "m_$value", name = name.ifBlank { readableName(url) })
        }
        return identityFor(url, type, name)
    }

    private fun isUsableId(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return false
        if (trimmed == "0" || trimmed == "-1" || trimmed == "null") return false
        if (trimmed.all { it.isDigit() }) return (trimmed.toLongOrNull() ?: 0L) > 0L
        return trimmed.any { it.isLetterOrDigit() }
    }

    private fun readableName(url: String): String {
        val base = pathOf(url).trimEnd('/').substringAfterLast('/')
        val decoded = try {
            URLDecoder.decode(base, "UTF-8")
        } catch (_: Throwable) {
            base
        }
        val withoutExt = decoded.substringBefore('.').trim()
        if (withoutExt.isEmpty() || withoutExt.length > 24) return ""
        if (withoutExt.matches(Regex("^[0-9a-fA-F]{16,}$"))) return ""
        if (!withoutExt.any { it.isLetter() }) return ""
        return withoutExt
    }

    private fun defaultName(type: String): String = "小米" + CardTypes.displayName(type)

    /**
     * Reference `UrlMapper.normalizedUrl`: drop the fragment, resize/thumbnail path segments and
     * cache/signature query keys so a re-signed or re-sized URL still maps to the same card.
     */
    private fun normalizedUrl(url: String): String? {
        return try {
            val withoutFragment = url.substringBefore('#')
            val path = withoutFragment.substringBefore('?')
            val query = withoutFragment.substringAfter('?', "")
            var normalizedPath = SIZE_SEGMENT.replace(path, "")
            normalizedPath = UUID_SEGMENT.replace(normalizedPath, "")
            normalizedPath = HASH_SEGMENT.replace(normalizedPath, "")
            normalizedPath = normalizedPath.trimEnd('/')
            val kept = query.split('&')
                .filter { it.isNotBlank() }
                .filterNot { RESIZE_QUERY_KEYS.contains(it.substringBefore('=').lowercase()) }
                .sorted()
            if (kept.isEmpty()) normalizedPath else normalizedPath + "?" + kept.joinToString("&")
        } catch (_: Throwable) {
            null
        }
    }

    private fun pathOf(url: String): String = try {
        Uri.parse(url).path ?: url
    } catch (_: Throwable) {
        url.substringAfter("://").substringAfter('/', "")
    }

    private fun queryOf(url: String): Map<String, String> {
        val out = HashMap<String, String>()
        try {
            val query = url.substringBefore('#').substringAfter('?', "")
            if (query.isEmpty()) return out
            for (pair in query.split('&')) {
                if (pair.isBlank()) continue
                val key = pair.substringBefore('=').lowercase()
                val value = pair.substringAfter('=', "")
                val decoded = try {
                    URLDecoder.decode(value, "UTF-8")
                } catch (_: Throwable) {
                    value
                }
                if (key.isNotEmpty() && decoded.isNotEmpty() && !out.containsKey(key)) out[key] = decoded
            }
        } catch (_: Throwable) {
        }
        return out
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    /** Compact log form: length + host + short hash (no URL content). */
    private fun mask(value: String): String {
        return try {
            val host = try {
                Uri.parse(value).host ?: ""
            } catch (_: Throwable) {
                ""
            }
            "len=${value.length} host=$host sha=${sha256Hex(value).take(10)}"
        } catch (_: Throwable) {
            "len=${value.length}"
        }
    }

    /** Journal form of a card identity: last 4 characters only (card numbers are cardholder data). */
    private fun maskIdentityForLog(value: String): String {
        val v = value.trim()
        if (v.isEmpty()) return "-"
        return if (v.length <= 4) "****" else "****" + v.takeLast(4)
    }

    /**
     * Diagnostic form for `urlSamples` / `lastReplacement`: host + path + query **keys** only, so user
     * identifiers and signature values never reach the panel's diagnostic report.
     */
    private fun maskForState(url: String): String {
        return try {
            val uri = Uri.parse(url)
            val host = uri.host ?: ""
            val path = maskPathSegments((uri.path ?: "").take(80))
            val keys = try {
                uri.queryParameterNames?.sorted()?.joinToString(",").orEmpty()
            } catch (_: Throwable) {
                ""
            }
            val text = "host=$host path=$path" + (if (keys.isNotEmpty()) " qkeys=$keys" else "")
            text.take(200)
        } catch (_: Throwable) {
            "len=${url.length}"
        }
    }

    /** Long digit runs / hex segments in a path may be card numbers or tokens: replace with ***. */
    private fun maskPathSegments(path: String): String = path.split('/').joinToString("/") { seg ->
        val digits = seg.isNotEmpty() && seg.all { it.isDigit() }
        val hex = seg.length >= 12 && seg.all { it in "0123456789abcdefABCDEF" }
        if ((digits && seg.length >= 6) || hex) "***" else seg
    }

    private fun sampleUrl(url: String) {
        try {
            val sample = maskForState(url)
            synchronized(urlSamples) {
                urlSamples.addLast(sample)
                while (urlSamples.size > MAX_URL_SAMPLES) urlSamples.removeFirst()
            }
        } catch (_: Throwable) {
        }
    }

    // ================================================================ CardInfo reflection

    private val ID_GETTERS = listOf(
        "getCardId", "getInstanceId", "getCardNo", "getCardNumber", "getSerialNumber",
        "getAid", "getRecordId", "getUid", "getBizId", "getId",
    )
    private val NAME_GETTERS = listOf(
        "getCardName", "getCustomName", "getNickName", "getDisplayName", "getName",
        "getCardNickName", "getTitle", "getProductName",
    )
    private val TYPE_GETTERS = listOf(
        "getCardType", "getCardCategory", "getBizType", "getType", "getCategory", "getCardKind",
    )

    private val TYPE_QUERY_KEYS = listOf("cardtype", "card_type", "type", "biztype", "biz_type")
    private val ID_QUERY_KEYS = listOf(
        "cardid", "card_id", "cardno", "card_no", "instanceid", "instance_id",
        "recordid", "record_id", "bizid", "biz_id", "id",
    )
    private val RESIZE_QUERY_KEYS = setOf(
        "w", "h", "width", "height", "size", "q", "quality", "format", "fmt",
        "thumbnail", "thumb", "resize", "scale", "x-oss-process", "imageview2",
        "ts", "t", "v", "_", "sign", "signature", "expires", "expire",
    )
    private val SIZE_SEGMENT = Regex("/w\\d+h\\d+(?=[/?#]|$)")
    private val HASH_SEGMENT = Regex("(^|/)[0-9a-fA-F]{12,}(?=/)")
    private val UUID_SEGMENT = Regex(
        "(^|/)[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}(?=/)",
    )
    /** Reflection caches for CardInfo getters: class#getter -> found method / known-absent. */
    private val getterCache = ConcurrentHashMap<String, Method>()
    private val getterAbsent = ConcurrentHashMap.newKeySet<String>()

    /** Labels already hooked (delayed discovery must not double-hook a method). */
    private val hookedTargets = ConcurrentHashMap.newKeySet<String>()

    private fun firstGetter(target: Any, names: List<String>): String? {
        val cls = target.javaClass
        for (name in names) {
            val key = cls.name + "#" + name
            if (getterAbsent.contains(key)) continue
            var method = getterCache[key]
            if (method == null) {
                method = findZeroArgGetter(cls, name)
                if (method == null) {
                    getterAbsent.add(key)
                    continue
                }
                getterCache[key] = method
            }
            val value = invokeGetter(target, method) ?: continue
            if (value.isNotBlank()) return value
        }
        return null
    }

    private fun findZeroArgGetter(cls: Class<*>, name: String): Method? {
        var c: Class<*>? = cls
        var depth = 0
        while (c != null && depth < 8) {
            val method = c.declaredMethods.firstOrNull {
                it.name == name && it.parameterCount == 0 && !it.isSynthetic
            }
            if (method != null) {
                try {
                    method.isAccessible = true
                } catch (_: Throwable) {
                }
                return method
            }
            c = c.superclass
            depth++
        }
        return null
    }

    private fun invokeGetter(target: Any, method: Method): String? {
        return try {
            when (val value = method.invoke(target)) {
                null -> null
                is String -> value.trim().ifEmpty { null }
                is Number -> value.toString()
                is CharSequence -> value.toString().trim().ifEmpty { null }
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    // ================================================================ reporting / diagnostics

    private fun reportIfDue() {
        val now = System.currentTimeMillis()
        val last = lastReportAt.get()
        if (now - last < 10_000L) return
        if (!lastReportAt.compareAndSet(last, now)) return
        if (detected.isEmpty()) return
        try {
            XiaomiBridge.sendCards(cardsJson())
            lastHookReportAt = System.currentTimeMillis()
            sendHeartbeat("hook-report")
        } catch (_: Throwable) {
        }
    }

    fun forceReportNow() {
        try {
            lastReportAt.set(0L)
            XiaomiBridge.sendCards(cardsJson())
            lastHookReportAt = System.currentTimeMillis()
        } catch (_: Throwable) {
        }
    }

    fun cardsJson(): String {
        return try {
            val arr = JSONArray()
            for (o in detected.values) arr.put(o)
            arr.toString()
        } catch (_: Throwable) {
            "[]"
        }
    }

    private fun onConfigChanged() {
        XiaomiBridge.oplog("config", "cards=${detected.size} urls=${artworkIndex.aliasSlotCount()}")
    }

    private fun sendHeartbeat(reason: String) {
        try {
            heartbeatSent = true
            XiaomiBridge.sendHello(reason)
        } catch (_: Throwable) {
        }
    }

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
                                if (text.isNotBlank()) XiaomiBridge.sendLspLog(processName, text)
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

    fun engineStateJson(): String {
        return try {
            JSONObject()
                .put("walletPackage", walletPackage)
                .put("walletKind", Wallets.KIND_XIAOMI)
                .put("walletLabel", Wallets.labelOf(walletPackage))
                .put("installed", installed)
                .put("armed", armed)
                .put("installedCount", installedHooks.get())
                .put("attemptedCount", attemptedHooks.get())
                .put("cardCount", detected.size)
                .put("observedUrls", observedUrls.get())
                .put("recordedCards", recordedCards.get())
                .put("replaceCount", replacedUrls.get())
                .put("glideHooks", requestManagerHooks.get())
                .put("requestManagerHooks", requestManagerHooks.get())
                .put("factoryHooks", factoryHooks.get())
                .put("cardInfoHooks", cardInfoHooks.get())
                .put("cardArtUrls", cardArtUrls.get())
                .put("skippedNonFace", skippedNonFace.get())
                .put("urlCount", artworkIndex.aliasSlotCount())
                .put("bridgeConnected", XiaomiBridge.isConnected())
                .put("bridgePort", XiaomiBridge.port())
                .put("pendingCards", XiaomiBridge.pendingCardCount())
                .put("pendingOplogs", XiaomiBridge.pendingOplogCount())
                .put("lastHookReportAt", lastHookReportAt)
                .put("processName", processName)
                .put("isMainProcess", isMainProcess)
                .put("classLoaderName", classLoaderName)
                .put("heartbeatSent", heartbeatSent)
                .put("missedCount", missedTargets.size)
                .put("engineVersion", "xiaomi-r3")
                .put("moduleVersion", BuildConfig.VERSION_NAME)
                .put("discovery", discoveryJson())
                .put("customGlideUrlClass", customGlideUrlClass)
                .put("customGlideUrlSuperSource", customGlideUrlSuperSource)
                .put("customGlideUrlFactory", customGlideUrlFactory)
                .put("requestManagerClass", requestManagerClass)
                .put("requestManagerMethod", requestManagerMethod)
                .put("cardInfoClasses", JSONArray(cardInfoClasses.toList()))
                .put("cardListAdapterClass", cardListAdapterClass)
                .put("cardListAdapterClasses", JSONArray(cardListAdapterClasses.toList()))
                .put("cardListBindMethod", cardListBindMethod)
                .put("slideViewClass", slideViewClass)
                .put("slideViewBindMethod", slideViewBindMethod)
                .put("bindingHooks", bindingHooks.get())
                .put("bindingHits", bindingHits.get())
                .put("bindingAdopted", bindingAdopted.get())
                .put("hookLabels", JSONArray(hookLabels.toList().take(MAX_HOOK_LABELS)))
                .put("lastReplacement", lastReplacement ?: "none")
                .put("urlSamples", urlSamplesJson())
                .put("missed", JSONArray(missedTargets.toList()))
                .toString()
        } catch (_: Throwable) {
            "{}"
        }
    }

    private fun discoveryJson(): JSONObject {
        val s = discovery ?: return JSONObject().put("status", "pending")
        return try {
            JSONObject()
                .put("dexCount", s.dexCount)
                .put("classCount", s.classCount)
                .put("elapsedMs", s.elapsedMs)
                .put("failed", JSONArray(s.failedSources))
        } catch (_: Throwable) {
            JSONObject().put("status", "error")
        }
    }

    private fun urlSamplesJson(): JSONArray {
        return try {
            synchronized(urlSamples) { JSONArray(urlSamples.toList()) }
        } catch (_: Throwable) {
            JSONArray()
        }
    }

    // ================================================================ hook bookkeeping

    private fun loadClass(ref: DexClassIndex.ClassRef): Class<*>? {
        return try {
            Class.forName(ref.binaryName(), false, classLoaderRef)
        } catch (t: Throwable) {
            recordMiss("class:${ref.binaryName()}", t.javaClass.simpleName + ": " + t.message)
            null
        }
    }

    /** Class loader captured at install (needed by the worker discovery). */
    @Volatile private var classLoaderRef: ClassLoader? = null

    private fun attemptHook(label: String, block: () -> MethodHook.Unhook?): MethodHook.Unhook? {
        attemptedHooks.incrementAndGet()
        val unhook = try {
            hookLogged(label) { block() }
        } catch (_: Throwable) {
            null
        }
        if (unhook != null) {
            installedHooks.incrementAndGet()
        } else {
            recordMiss(label, "hook returned null (framework refused the target)")
        }
        return unhook
    }

    private fun addHookLabel(label: String) {
        try {
            if (hookLabels.size < MAX_HOOK_LABELS) hookLabels.add(label)
        } catch (_: Throwable) {
        }
    }

    private fun recordMiss(target: String, reason: String?) {
        val detail = if (reason.isNullOrBlank()) target else "$target :: $reason"
        if (missedTargets.size < 60 && !missedTargets.contains(detail)) missedTargets.add(detail)
        HLog.lim("xiaomi_miss", 40) { "Xiaomi target missing: $detail" }
        XiaomiBridge.oplog("hook-miss", detail)
    }

    private fun recordMiss(target: String, t: Throwable?) {
        recordMiss(target, t?.let { it.javaClass.simpleName + ": " + it.message })
    }

    private fun sha256Hex(text: String): String = try {
        Hashing.sha256Hex(text)
    } catch (_: Throwable) {
        Integer.toHexString(text.hashCode())
    }
}
