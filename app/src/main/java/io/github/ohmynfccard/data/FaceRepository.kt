package io.github.ohmynfccard.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.ohmynfccard.FaceImageLoader
import io.github.ohmynfccard.FaceRenderer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local config & reported-card repository for 药做卡面.
 *
 * Layout under `<filesDir>`:
 *  - config.json                      [ConfigStore] JSON (global version + cards + type defaults)
 *  - report.json                      cards reported by the hook: {"updatedAt":n,"cards":[...]}
 *  - exports/<sha256hex(key)>.jpg     rendered JPEG served through the provider / loopback bridge
 *  - images/img_*.jpg, stk_*.png      imported source images / image stickers ([CardAssetStore])
 *  - fonts/font_*.ttf|otf             imported custom fonts ([CardAssetStore])
 *
 * v0.2.32 architecture & performance upgrades:
 *  - Decomposed media/snapshot IO into [CardAssetStore] and ZIP/PNG archive IO into
 *    [CardArchiveManager] while preserving all public facades on [FaceRepository].
 *  - Separate fine-grained locks ([storeLock] vs [reportLock]); heavy bitmap rendering and
 *    loopback bridge pushes run outside [storeLock] so provider IPC never stalls during saves.
 *  - `(lastModified, length)`-validated in-memory caches for BOTH `config.json` and `report.json`
 *    ([ReportSnapshot]), eliminating redundant disk reads and JSON parsing on Home/Editor/Diagnostics.
 *  - Automatic [FaceImageLoader.evict] on export render and card clear so cached thumbnails refresh
 *    deterministically without forcing full cache wipes on every UI resume.
 */
object FaceRepository {

    const val AUTHORITY = "io.github.ohmynfccard.face"

    /** Broadcast action consumed by the hook inside the wallet process (v3+ live refresh). */
    const val ACTION_CONFIG_CHANGED = "io.github.ohmynfccard.CONFIG_CHANGED"

    const val WALLET_PACKAGE = "com.hihonor.wallet"

    const val CONFIG_FILE = "config.json"
    const val REPORT_FILE = "report.json"
    const val EXPORT_DIR = "exports"
    const val IMAGE_DIR = "images"
    const val FONT_DIR = "fonts"
    const val ORIGINALS_DIR = "originals"
    const val CACHE_ORIGINAL_DIR = "cache/original"
    const val DOWNLOAD_EXPORT_DIR = "ohmynfccard"

    /** Result of importing a user image/font or exporting an archive: exactly one of [path]/[error] is set. */
    data class ImportResult(val path: String?, val error: String? = null) {
        val ok: Boolean get() = path != null
    }

    /** Result of [importCardZip]: the imported config (absolute runtime paths) or an error. */
    data class CardZipImport(val config: CardFaceConfig?, val error: String? = null) {
        val ok: Boolean get() = config != null
    }

    /** Immutable snapshot of `report.json` cached in memory and validated by `(lastModified, length)`. */
    data class ReportSnapshot(
        val updatedAt: Long,
        val cards: List<CardInfo>,
        val rawJson: String,
    )

    /** Final exported face: 3x of the 336x208dp wallet canvas. */
    const val EXPORT_WIDTH = FaceRenderer.EXPORT_WIDTH
    const val EXPORT_HEIGHT = FaceRenderer.EXPORT_HEIGHT

    private val storeLock = Any()
    private val reportLock = Any()

    @Volatile private var cachedStoreFile: File? = null
    @Volatile private var cachedStoreStamp: Long = -1L
    @Volatile private var cachedStoreLength: Long = -1L
    @Volatile private var cachedStore: ConfigStore? = null

    @Volatile private var cachedReportFile: File? = null
    @Volatile private var cachedReportStamp: Long = -1L
    @Volatile private var cachedReportLength: Long = -1L
    @Volatile private var cachedReport: ReportSnapshot? = null

    // ------------------------------------------------------------------ store IO

    fun storeVersion(ctx: Context): Int = store(ctx).version

    fun store(ctx: Context): ConfigStore {
        val file = configFile(ctx)
        val exists = file.isFile
        val stamp = if (exists) file.lastModified() else 0L
        val length = if (exists) file.length() else 0L
        val fast = cachedStore
        if (fast != null && cachedStoreFile == file && stamp == cachedStoreStamp && length == cachedStoreLength) {
            return fast
        }
        return synchronized(storeLock) {
            val recheck = cachedStore
            val curExists = file.isFile
            val curStamp = if (curExists) file.lastModified() else 0L
            val curLength = if (curExists) file.length() else 0L
            if (recheck != null && cachedStoreFile == file && curStamp == cachedStoreStamp && curLength == cachedStoreLength) {
                return@synchronized recheck
            }
            val parsed = if (curExists) {
                try {
                    ConfigStore.fromJson(JSONObject(file.readText(Charsets.UTF_8)))
                } catch (_: Throwable) {
                    ConfigStore()
                }
            } else {
                ConfigStore()
            }
            val resolved = parsed.copy(
                cards = parsed.cards.mapValues { (_, cfg) -> absolutize(ctx, cfg) },
                types = parsed.types.mapValues { (_, cfg) -> absolutize(ctx, cfg) },
            )
            cachedStoreFile = file
            cachedStoreStamp = curStamp
            cachedStoreLength = curLength
            cachedStore = resolved
            resolved
        }
    }

    private fun writeStoreLocked(ctx: Context, store: ConfigStore) {
        val file = configFile(ctx)
        val stored = store.copy(
            cards = store.cards.mapValues { (_, cfg) -> relativize(ctx, cfg) },
            types = store.types.mapValues { (_, cfg) -> relativize(ctx, cfg) },
        )
        AtomicFiles.writeText(file, stored.toJson().toString())
        cachedStoreFile = file
        cachedStoreStamp = if (file.isFile) file.lastModified() else System.currentTimeMillis()
        cachedStoreLength = if (file.isFile) file.length() else 0L
        cachedStore = store
    }

    // ------------------------------------------------------------------ config resolution

    /** A config plus the storage key it was resolved from (export file name uses this key). */
    data class Resolved(
        val key: CardKey,
        val config: CardFaceConfig,
        /** Exact storage key including an optional wallet package prefix. */
        val fileKey: String = key.fileKey,
    )

    /**
     * Resolution order: exact card config with a custom image -> per-type default config with a
     * custom image -> exact/type config without image (elements only, used for 元素组件 toggles).
     */
    fun effective(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): Resolved? = effectiveFromStore(store(ctx), type, id, walletPackage)

    /** Pure in-memory resolution against an already-loaded [ConfigStore] (zero IO/locking). */
    fun effectiveFromStore(
        store: ConfigStore,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): Resolved? {
        val wallet = WalletScope.normalize(walletPackage)
        val exactKey = CardKey(type, id)
        val scopedExactKey = WalletScope.configFileKey(exactKey, wallet)
        val exact = store.cards[scopedExactKey]
            ?: if (WalletScope.isHonor(wallet)) store.cards[exactKey.fileKey] else null
        val exactStorageKey = if (store.cards.containsKey(scopedExactKey)) scopedExactKey else exactKey.fileKey
        if (exact != null && exact.hasCustomFace) return Resolved(exactKey, exact, exactStorageKey)

        val typeKey = CardKey.typeDefault(type)
        val scopedTypeKey = WalletScope.configFileKey(typeKey, wallet)
        val typeCfg = store.types[scopedTypeKey]
            ?: if (WalletScope.isHonor(wallet)) store.types[type] else null
        val typeStorageKey = if (store.types.containsKey(scopedTypeKey)) scopedTypeKey else typeKey.fileKey
        if (typeCfg != null && typeCfg.hasCustomFace) return Resolved(typeKey, typeCfg, typeStorageKey)

        val fallback = exact ?: typeCfg
        return fallback?.let {
            Resolved(exactKey, it, if (exact != null) exactStorageKey else typeStorageKey)
        }
    }

    fun resolveConfig(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): CardFaceConfig? = effective(ctx, type, id, walletPackage)?.config

    fun hasCustomFace(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): Boolean = effective(ctx, type, id, walletPackage)?.config?.hasCustomFace == true

    /** Version of the config that actually feeds the wallet (exact or type default). */
    fun cardVersion(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): Int = effective(ctx, type, id, walletPackage)?.config?.version ?: 0

    /** Hidden wallet element ids = exact config ∪ type default config (wallet-scoped). */
    fun hiddenAppElements(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): List<String> {
        val store = store(ctx)
        val wallet = WalletScope.normalize(walletPackage)
        val scopedExact = WalletScope.configFileKey(CardKey(type, id), wallet)
        val scopedType = WalletScope.configFileKey(CardKey.typeDefault(type), wallet)
        val exact = (store.cards[scopedExact]?.hiddenAppElements.orEmpty() +
            if (WalletScope.isHonor(wallet)) store.cards[CardKey(type, id).fileKey]?.hiddenAppElements.orEmpty() else emptyList())
        val typeCfg = (store.types[scopedType]?.hiddenAppElements.orEmpty() +
            if (WalletScope.isHonor(wallet)) store.types[type]?.hiddenAppElements.orEmpty() else emptyList())
        return (exact + typeCfg).distinct()
    }

    fun loadCard(
        ctx: Context,
        key: CardKey,
        walletPackage: String? = null,
    ): CardFaceConfig? = loadCardFromStore(store(ctx), key, walletPackage)

    /** Pure in-memory lookup against an already-loaded [ConfigStore] (zero IO/locking). */
    fun loadCardFromStore(
        store: ConfigStore,
        key: CardKey,
        walletPackage: String? = null,
    ): CardFaceConfig? {
        val wallet = WalletScope.normalize(walletPackage)
        val scoped = WalletScope.configFileKey(key, wallet)
        val legacy = if (WalletScope.isHonor(wallet)) key.fileKey else null
        val honorTypeConfig = if (WalletScope.isHonor(wallet)) store.types[key.type] else null
        return if (key.id == CardKey.TYPE_DEFAULT_ID) {
            store.types[scoped]
                ?: honorTypeConfig
                ?: legacy?.let { store.types[it] }
        } else {
            store.cards[scoped]
                ?: legacy?.let { store.cards[it] }
                ?: store.types[scoped]
                ?: honorTypeConfig
        }
    }

    // ------------------------------------------------------------------ saving

    /**
     * Persists one card (or type default) config:
     *  - bumps the global version and this card's version under [storeLock],
     *  - rewrites `config.json` atomically,
     *  - renders `exports/<sha256(key)>.jpg` and pushes to loopback bridge OUTSIDE [storeLock]
     *    so concurrent provider reads never stall during high-res rendering.
     */
    fun saveCard(
        ctx: Context,
        key: CardKey,
        config: CardFaceConfig,
        walletPackage: String? = null,
    ): CardFaceConfig {
        val wallet = WalletScope.normalize(walletPackage)
        val fileKey = WalletScope.configFileKey(key, wallet)
        val saved: CardFaceConfig
        val updatedStore: ConfigStore
        synchronized(storeLock) {
            val current = store(ctx)
            val previous = if (key.id == CardKey.TYPE_DEFAULT_ID) {
                current.types[fileKey]
            } else {
                current.cards[fileKey]
            }
            val cardVersion = (previous?.version ?: 0) + 1
            val globalVersion = current.version + 1
            val now = System.currentTimeMillis()
            val hasFace = config.imagePath != null
            saved = config.copy(
                version = cardVersion,
                updatedAt = now,
                hasCustomFace = hasFace,
            )
            val cards = HashMap(current.cards)
            val types = HashMap(current.types)
            if (key.id == CardKey.TYPE_DEFAULT_ID) {
                types[fileKey] = saved
            } else {
                cards[fileKey] = saved
            }
            updatedStore = ConfigStore(globalVersion, now, cards, types)
            writeStoreLocked(ctx, updatedStore)
        }

        renderExportConfig(ctx, fileKey, saved, wallet)
        pushToWalletBridge(ctx, key, wallet, saved, updatedStore)
        OpLog.record(
            ctx,
            "config",
            if (saved.hasCustomFace) "save" else "save-elements",
            "${OpLog.maskKey(fileKey)} wallet=$wallet v=${saved.version}",
        )
        notifyWalletConfigChanged(ctx)
        return saved
    }

    fun clearCard(ctx: Context, key: CardKey, walletPackage: String? = null) {
        val wallet = WalletScope.normalize(walletPackage)
        val fileKey = WalletScope.configFileKey(key, wallet)
        val updatedStore: ConfigStore
        synchronized(storeLock) {
            val current = store(ctx)
            val cards = HashMap(current.cards)
            val types = HashMap(current.types)
            if (key.id == CardKey.TYPE_DEFAULT_ID) {
                types.remove(fileKey)
            } else {
                cards.remove(fileKey)
            }
            if (WalletScope.isHonor(wallet)) {
                if (key.id == CardKey.TYPE_DEFAULT_ID) types.remove(key.type) else cards.remove(key.fileKey)
            }
            updatedStore = current.copy(
                version = current.version + 1,
                updatedAt = System.currentTimeMillis(),
                cards = cards,
                types = types,
            )
            writeStoreLocked(ctx, updatedStore)
        }
        val scopedOut = exportFile(ctx, fileKey)
        scopedOut.delete()
        FaceImageLoader.evict(scopedOut.absolutePath)
        if (WalletScope.isHonor(wallet)) {
            val legacyOut = exportFile(ctx, key.fileKey)
            if (legacyOut != scopedOut) {
                legacyOut.delete()
                FaceImageLoader.evict(legacyOut.absolutePath)
            }
        }
        notifyWalletConfigChanged(ctx)
        if (WalletScope.usesLoopbackBridge(wallet)) {
            try {
                io.github.ohmynfccard.data.bridge.PanelBridgeServer.ensureStarted(ctx)
                io.github.ohmynfccard.data.bridge.PanelBridgeServer.pushConfig(ctx, updatedStore.toJson().toString())
                io.github.ohmynfccard.data.bridge.PanelBridgeServer.pushFaceDelete(ctx, fileKey)
            } catch (_: Throwable) {
            }
        }
        OpLog.record(ctx, "config", "clear", "${OpLog.maskKey(fileKey)} wallet=$wallet")
    }

    fun notifyWalletConfigChanged(ctx: Context) {
        OpLog.record(ctx, "wallet", "refresh", "CONFIG_CHANGED broadcast")
        try {
            val intent = Intent(ACTION_CONFIG_CHANGED).setPackage(WALLET_PACKAGE)
            ctx.sendBroadcast(intent)
        } catch (_: Throwable) {
        }
        try {
            ctx.contentResolver.notifyChange(Uri.parse("content://$AUTHORITY/config"), null)
        } catch (_: Throwable) {
        }
    }

    // ------------------------------------------------------------------ wallet-first recovery

    /** 钱包端回传的一张已渲染卡面 */
    data class RestoredFace(
        val fileKey: String,
        val version: Int,
        val bytes: ByteArray,
    )

    private fun storeNeedsWalletRestore(current: ConfigStore, wallet: String): Boolean {
        val prefix = "$wallet${WalletScope.SEPARATOR}"
        return current.cards.none { (k, v) -> k.startsWith(prefix) && v.hasCustomFace } &&
            current.types.none { (k, v) -> k.startsWith(prefix) && v.hasCustomFace }
    }

    /** 模块中还没有该钱包的自定义卡面时，需要向钱包请求本地缓存状态 */
    fun needsWalletRestore(ctx: Context, walletPackage: String): Boolean {
        val wallet = WalletScope.normalize(walletPackage)
        return storeNeedsWalletRestore(store(ctx), wallet)
    }

    private fun restoredAssetsAvailable(ctx: Context, cfg: CardFaceConfig): Boolean {
        val image = toAbsolute(ctx, cfg.imagePath) ?: return false
        if (!File(image).isFile) return false
        for (st in cfg.stickers) {
            st.imagePath?.let { p ->
                val a = toAbsolute(ctx, p)
                if (a == null || !File(a).isFile) return false
            }
            st.customFontPath?.let { p ->
                val a = toAbsolute(ctx, p)
                if (a == null || !File(a).isFile) return false
            }
        }
        return true
    }

    /**
     * 以钱包端缓存为准恢复模块配置与导出卡面
     *
     * 钱包尚无自定义配置时，若原始素材路径已随卸载丢失，则把钱包里已渲染的卡面作为平铺底图恢复
     */
    fun restoreFromWalletState(
        ctx: Context,
        walletPackage: String,
        configJson: String,
        faces: List<RestoredFace>,
    ): Boolean {
        val wallet = WalletScope.normalize(walletPackage)
        if (configJson.isBlank()) return false
        if (!needsWalletRestore(ctx, wallet)) return false
        val parsed = try {
            ConfigStore.fromJson(JSONObject(configJson))
        } catch (_: Throwable) {
            return false
        }
        val prefix = "$wallet${WalletScope.SEPARATOR}"
        val faceByKey = faces.associateBy { it.fileKey }
        val now = System.currentTimeMillis()

        fun prepare(key: String, remote: CardFaceConfig): CardFaceConfig? {
            val abs = absolutize(ctx, remote)
            if (!abs.hasCustomFace) return abs
            val bytes = faceByKey[key]?.bytes
            if (bytes == null || bytes.isEmpty()) return null
            return try {
                val export = exportFile(ctx, key)
                if (!AtomicFiles.writeBytes(export, bytes)) return null
                FaceImageLoader.evict(export.absolutePath)
                if (restoredAssetsAvailable(ctx, abs)) return abs
                val img = File(
                    File(ctx.filesDir, IMAGE_DIR),
                    "restored_${Hashing.sha256Hex(key).take(24)}.jpg",
                )
                if (!AtomicFiles.writeBytes(img, bytes)) return null
                abs.copy(
                    imagePath = img.absolutePath,
                    scale = 1f,
                    offsetX = 0f,
                    offsetY = 0f,
                    rotate = 0f,
                    flipX = false,
                    flipY = false,
                    bgBlurEnabled = false,
                    bgBlurRadius = 10f,
                    stickers = emptyList(),
                    updatedAt = now,
                    hasCustomFace = true,
                )
            } catch (_: Throwable) {
                null
            }
        }

        val restoredCards = LinkedHashMap<String, CardFaceConfig>()
        val restoredTypes = LinkedHashMap<String, CardFaceConfig>()
        for ((key, cfg) in parsed.cards) {
            if (!key.startsWith(prefix)) continue
            prepare(key, cfg)?.let { restoredCards[key] = it }
        }
        for ((key, cfg) in parsed.types) {
            if (!key.startsWith(prefix)) continue
            prepare(key, cfg)?.let { restoredTypes[key] = it }
        }
        if (restoredCards.isEmpty() && restoredTypes.isEmpty()) return false

        synchronized(storeLock) {
            val current = store(ctx)
            if (!storeNeedsWalletRestore(current, wallet)) return false
            val cards = HashMap(current.cards).apply { putAll(restoredCards) }
            val types = HashMap(current.types).apply { putAll(restoredTypes) }
            val updated = ConfigStore(
                version = maxOf(current.version, parsed.version) + 1,
                updatedAt = now,
                cards = cards,
                types = types,
            )
            writeStoreLocked(ctx, updated)
        }
        return true
    }

    // ------------------------------------------------------------------ exports

    fun exportFile(ctx: Context, fileKey: String): File =
        File(File(ctx.filesDir, EXPORT_DIR), Hashing.sha256Hex(fileKey) + ".jpg")

    /** Existing export file for the effective config, or null when the card has no custom face. */
    fun exportFileFor(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): File? {
        val resolved = effective(ctx, type, id, walletPackage) ?: return null
        if (!resolved.config.hasCustomFace) return null
        val file = exportFile(ctx, resolved.fileKey)
        return if (file.isFile) file else null
    }

    /** Ensures the exported JPEG exists (re-renders from config when missing). */
    fun ensureExport(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): File? {
        val resolved = effective(ctx, type, id, walletPackage) ?: return null
        if (!resolved.config.hasCustomFace) return null
        val file = exportFile(ctx, resolved.fileKey)
        if (file.isFile && file.length() > 0L) return file
        return if (renderExport(ctx, resolved.key, walletPackage)) file else null
    }

    fun renderExport(ctx: Context, key: CardKey, walletPackage: String? = null): Boolean {
        val current = store(ctx)
        val wallet = WalletScope.normalize(walletPackage)
        val fileKey = WalletScope.configFileKey(key, wallet)
        val cfg = if (key.id == CardKey.TYPE_DEFAULT_ID) {
            current.types[fileKey] ?: if (WalletScope.isHonor(wallet)) current.types[key.type] else null
        } else {
            current.cards[fileKey] ?: if (WalletScope.isHonor(wallet)) current.cards[key.fileKey] else null
        } ?: return false
        return renderExportConfig(ctx, fileKey, cfg, wallet)
    }

    private fun renderExportConfig(
        ctx: Context,
        fileKey: String,
        cfg: CardFaceConfig,
        wallet: String,
    ): Boolean {
        if (!cfg.hasCustomFace) return false
        val out = exportFile(ctx, fileKey)
        val ok = FaceRenderer.renderToFile(ctx, cfg, out, walletPackage = wallet)
        if (ok) {
            FaceImageLoader.evict(out.absolutePath)
        }
        OpLog.record(
            ctx,
            "render",
            if (ok) "export-ok" else "export-fail",
            "${OpLog.maskKey(fileKey)} wallet=$wallet ${out.length()}B",
        )
        return ok
    }

    // ------------------------------------------------------------------ provider helpers

    fun configJson(
        ctx: Context,
        type: String,
        id: String,
        walletPackage: String? = null,
    ): String {
        val resolved = effective(ctx, type, id, walletPackage) ?: return "{}"
        return resolved.config.toJson().toString()
    }

    // ------------------------------------------------------------------ reports

    fun reportCards(ctx: Context, json: String?, replaceWallet: String? = null): Boolean {
        if (json.isNullOrBlank()) return false
        val incoming = try {
            parseReport(json)
        } catch (_: Throwable) {
            return false
        }
        // 普通上报为空直接忽略
        // 带替换语义的全量快照为空表示该钱包卡片已全部移除
        if (incoming.isEmpty() && replaceWallet.isNullOrBlank()) return false

        val reclassified = ArrayList<Pair<CardInfo, CardInfo>>()
        val removedKeys: List<String>
        val totalCards: Int
        synchronized(reportLock) {
            val existing = reportSnapshotLocked(ctx).cards.associateBy { it.scopedFileKey() }
            val merged = LinkedHashMap<String, CardInfo>(existing.size + incoming.size)
            existing.forEach { (k, v) -> merged[k] = v }
            val now = System.currentTimeMillis()
            val incomingKeys = HashSet<String>(incoming.size)
            for (card in incoming) {
                val key = card.scopedFileKey()
                incomingKeys.add(key)
                val old = merged[key]
                val stale = merged.values.filter { prev -> XiaomiReportReconciler.isReclassifiedXiaomi(prev, card) }
                for (prev in stale) {
                    merged.remove(prev.scopedFileKey())
                    reclassified.add(prev to card)
                }
                merged[key] = card.copy(
                    lastSeen = if (card.lastSeen > 0L) card.lastSeen else now,
                    appElementIds = if (card.appElementIds.isNotEmpty()) {
                        card.appElementIds
                    } else {
                        old?.appElementIds.orEmpty()
                    },
                    faceUrl = card.faceUrl ?: old?.faceUrl,
                    balance = card.balance ?: old?.balance,
                )
            }
            // 钱包端全量快照
            removedKeys = if (replaceWallet.isNullOrBlank()) {
                emptyList()
            } else {
                removedKeysForFullSnapshot(existing, incomingKeys, replaceWallet).also { keys ->
                    for (key in keys) merged.remove(key)
                }
            }
            val mergedList = ArrayList(merged.values)
            val obj = JSONObject().apply {
                put("updatedAt", now)
                val arr = JSONArray()
                mergedList.forEach { arr.put(it.toJson()) }
                put("cards", arr)
            }
            val raw = obj.toString()
            val file = reportFile(ctx)
            AtomicFiles.writeText(file, raw)
            cachedReportFile = file
            cachedReportStamp = if (file.isFile) file.lastModified() else now
            cachedReportLength = if (file.isFile) file.length() else raw.length.toLong()
            cachedReport = ReportSnapshot(now, mergedList, raw)
            totalCards = mergedList.size
        }

        OpLog.record(ctx, "wallet", "report", "cards=$totalCards")
        if (!replaceWallet.isNullOrBlank()) {
            OpLog.record(
                ctx,
                "wallet",
                "report-replace",
                "wallet=$replaceWallet removed=${removedKeys.size}",
            )
        }
        for ((prev, corrected) in reclassified) {
            try {
                migrateReclassifiedXiaomiConfig(ctx, prev, corrected)
            } catch (_: Throwable) {
                OpLog.record(
                    ctx,
                    "config",
                    "reclassify-migrate-fail",
                    "${OpLog.maskKey(prev.scopedFileKey())} -> ${OpLog.maskKey(corrected.scopedFileKey())}",
                )
            }
        }
        return true
    }

    /**
     * r3 data migration: moves `cards[<wallet>|<oldType>:<identity>]` to the corrected type key,
     * bumps its version, re-renders its export JPEG, removes the stale export and pushes the new
     * scoped config + face to the wallet bridge. Never overwrites an existing config under [newKey].
     */
    private fun migrateReclassifiedXiaomiConfig(ctx: Context, previous: CardInfo, corrected: CardInfo) {
        val wallet = WalletScope.normalize(corrected.walletPackage)
        if (!WalletScope.isXiaomi(wallet)) return
        val oldKey = WalletScope.configFileKey(previous.key, wallet)
        val newKey = WalletScope.configFileKey(corrected.key, wallet)
        if (oldKey == newKey) return

        var movedConfig: CardFaceConfig? = null
        var updatedStore: ConfigStore? = null
        var droppedStale = false
        synchronized(storeLock) {
            val current = store(ctx)
            val oldCfg = current.cards[oldKey] ?: return
            val now = System.currentTimeMillis()
            val cards = HashMap(current.cards)
            cards.remove(oldKey)
            if (current.cards.containsKey(newKey)) {
                writeStoreLocked(ctx, current.copy(version = current.version + 1, updatedAt = now, cards = cards))
                droppedStale = true
            } else {
                val moved = oldCfg.copy(
                    version = oldCfg.version + 1,
                    updatedAt = now,
                    hasCustomFace = oldCfg.imagePath != null,
                )
                cards[newKey] = moved
                val nextStore = current.copy(version = current.version + 1, updatedAt = now, cards = cards)
                writeStoreLocked(ctx, nextStore)
                movedConfig = moved
                updatedStore = nextStore
            }
        }

        val oldExport = exportFile(ctx, oldKey)
        oldExport.delete()
        FaceImageLoader.evict(oldExport.absolutePath)
        if (droppedStale) {
            OpLog.record(
                ctx,
                "config",
                "reclassify-drop-stale",
                "${OpLog.maskKey(oldKey)} -> ${OpLog.maskKey(newKey)} wallet=$wallet",
            )
            return
        }
        val moved = movedConfig ?: return
        renderExportConfig(ctx, newKey, moved, wallet)
        pushToWalletBridge(ctx, corrected.key, wallet, moved, updatedStore)
        OpLog.record(
            ctx,
            "config",
            "reclassify-migrate",
            "${OpLog.maskKey(oldKey)} -> ${OpLog.maskKey(newKey)} wallet=$wallet v=${moved.version}",
        )
    }

    /** Cached snapshot of `report.json` (single read + parse shared across [cards]/[reportUpdatedAt]/[reportJson]). */
    fun reportSnapshot(ctx: Context): ReportSnapshot {
        val file = reportFile(ctx)
        val exists = file.isFile
        val stamp = if (exists) file.lastModified() else 0L
        val length = if (exists) file.length() else 0L
        val fast = cachedReport
        if (fast != null && cachedReportFile == file && stamp == cachedReportStamp && length == cachedReportLength) {
            return fast
        }
        return synchronized(reportLock) { reportSnapshotLocked(ctx) }
    }

    private fun reportSnapshotLocked(ctx: Context): ReportSnapshot {
        val file = reportFile(ctx)
        val exists = file.isFile
        val stamp = if (exists) file.lastModified() else 0L
        val length = if (exists) file.length() else 0L
        val cached = cachedReport
        if (cached != null && cachedReportFile == file && stamp == cachedReportStamp && length == cachedReportLength) {
            return cached
        }
        val snapshot = if (exists) {
            try {
                val raw = file.readText(Charsets.UTF_8)
                val trimmed = raw.trim()
                val updatedAt = if (trimmed.startsWith("{")) {
                    JSONObject(trimmed).optLong("updatedAt", 0L)
                } else {
                    0L
                }
                ReportSnapshot(updatedAt, parseReport(trimmed), raw)
            } catch (_: Throwable) {
                ReportSnapshot(0L, emptyList(), EMPTY_REPORT)
            }
        } else {
            ReportSnapshot(0L, emptyList(), EMPTY_REPORT)
        }
        cachedReportFile = file
        cachedReportStamp = stamp
        cachedReportLength = length
        cachedReport = snapshot
        return snapshot
    }

    fun cards(ctx: Context): List<CardInfo> = reportSnapshot(ctx).cards

    fun reportUpdatedAt(ctx: Context): Long = reportSnapshot(ctx).updatedAt

    fun reportJson(ctx: Context): String = reportSnapshot(ctx).rawJson

    private fun parseReport(json: String): List<CardInfo> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        val parsed = if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { CardInfo.fromJson(it) } }
        } else {
            val obj = JSONObject(trimmed)
            val arr = obj.optJSONArray("cards") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { CardInfo.fromJson(it) } }
        }
        return ReportCardFilter.excludeDisplayOnly(parsed)
    }

    // ------------------------------------------------------------------ delegating facades (media & archive)

    fun importSourceImageOutcome(ctx: Context, uri: Uri): ImportResult =
        CardAssetStore.importSourceImageOutcome(ctx, uri)

    fun importStickerImageOutcome(ctx: Context, uri: Uri): ImportResult =
        CardAssetStore.importStickerImageOutcome(ctx, uri)

    fun importSampleImageOutcome(ctx: Context): ImportResult =
        CardAssetStore.importSampleImageOutcome(ctx)

    fun originalsDir(ctx: Context): File = CardAssetStore.originalsDir(ctx)

    fun cacheOriginalsDir(ctx: Context): File = CardAssetStore.cacheOriginalsDir(ctx)

    fun originalSnapshotFile(ctx: Context, type: String, id: String): File? =
        CardAssetStore.originalSnapshotFile(ctx, type, id)

    fun ensureOriginalFace(ctx: Context, card: CardInfo): File? =
        CardAssetStore.ensureOriginalFace(ctx, card)

    fun useOriginalAsSource(ctx: Context, type: String, id: String): ImportResult =
        CardAssetStore.useOriginalAsSource(ctx, type, id)

    fun refreshOriginalSnapshots(ctx: Context, type: String, id: String) {
        try {
            io.github.ohmynfccard.hook.ProviderClient.refreshOriginal(type, id)
        } catch (_: Throwable) {
        }
        try {
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.ensureStarted(ctx)
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.refreshOriginal(ctx, type, id)
        } catch (_: Throwable) {
        }
        try {
            io.github.ohmynfccard.hook.FaceCapture.invalidate(type, id)
        } catch (_: Throwable) {
        }
    }

    fun restoreOriginalFace(ctx: Context, key: CardKey) {
        clearCard(ctx, key)
    }

    fun fontsDir(ctx: Context): File = CardAssetStore.fontsDir(ctx)

    fun importFontOutcome(ctx: Context, uri: Uri): ImportResult =
        CardAssetStore.importFontOutcome(ctx, uri)

    fun defaultCardZipFileName(key: CardKey, title: String): String =
        CardArchiveManager.defaultCardZipFileName(key, title)

    fun exportCardZipToUri(
        ctx: Context,
        uri: Uri,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
    ): ImportResult = CardArchiveManager.exportCardZipToUri(ctx, uri, key, cfg, title)

    fun exportCardZipToCache(
        ctx: Context,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
    ): ImportResult = CardArchiveManager.exportCardZipToCache(ctx, key, cfg, title)

    fun exportCardPng(
        ctx: Context,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
        walletPackage: String? = null,
    ): ImportResult = CardArchiveManager.exportCardPng(ctx, key, cfg, title, walletPackage)

    fun importCardZip(ctx: Context, uri: Uri): CardZipImport =
        CardArchiveManager.importCardZip(ctx, uri)

    // ------------------------------------------------------------------ paths / serialization helpers

    fun configFile(ctx: Context): File = File(ctx.filesDir, CONFIG_FILE)

    fun reportFile(ctx: Context): File = File(ctx.filesDir, REPORT_FILE)

    fun toRelative(ctx: Context, absolutePath: String?): String? {
        if (absolutePath.isNullOrEmpty()) return null
        val root = ctx.filesDir.absolutePath.trimEnd('/') + "/"
        return if (absolutePath.startsWith(root)) absolutePath.substring(root.length) else absolutePath
    }

    fun toAbsolute(ctx: Context, storedPath: String?): String? {
        if (storedPath.isNullOrEmpty()) return null
        if (storedPath.startsWith("/")) return storedPath
        return File(ctx.filesDir, storedPath).absolutePath
    }

    internal fun absolutize(ctx: Context, cfg: CardFaceConfig): CardFaceConfig = cfg.copy(
        imagePath = toAbsolute(ctx, cfg.imagePath),
        stickers = cfg.stickers.map {
            it.copy(
                imagePath = toAbsolute(ctx, it.imagePath),
                customFontPath = toAbsolute(ctx, it.customFontPath),
            )
        },
    )

    internal fun relativize(ctx: Context, cfg: CardFaceConfig): CardFaceConfig = cfg.copy(
        imagePath = toRelative(ctx, cfg.imagePath),
        stickers = cfg.stickers.map {
            it.copy(
                imagePath = toRelative(ctx, it.imagePath),
                customFontPath = toRelative(ctx, it.customFontPath),
            )
        },
    )

    /**
     * Pushes the scoped config + rendered JPEG over the loopback bridge for OPPO / Xiaomi wallets.
     */
    private fun pushToWalletBridge(
        ctx: Context,
        key: CardKey,
        walletPackage: String?,
        savedCfg: CardFaceConfig? = null,
        snapshotStore: ConfigStore? = null,
    ) {
        val wallet = WalletScope.normalize(walletPackage)
        if (!WalletScope.usesLoopbackBridge(wallet)) return
        try {
            val scoped = WalletScope.configFileKey(key, wallet)
            val export = exportFile(ctx, scoped)
            val currentStore = snapshotStore ?: store(ctx)
            val cfg = savedCfg
                ?: loadCardFromStore(currentStore, key, wallet)
                ?: effectiveFromStore(currentStore, key.type, key.id, wallet)?.config
            if (cfg == null || !cfg.hasCustomFace || !export.isFile) return
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.ensureStarted(ctx)
            val configJson = currentStore.toJson().toString()
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.pushConfig(ctx, configJson)
            OpLog.record(ctx, "bridge", "push-config", "wallet=$wallet keys=${currentStore.cards.size}")
            val faceUrl = try {
                cards(ctx).firstOrNull {
                    it.key.type == key.type && it.key.id == key.id && it.walletPackage == wallet
                }?.faceUrl
            } catch (_: Throwable) {
                null
            }
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.pushFace(
                ctx,
                scoped,
                cfg.version,
                export.readBytes(),
                faceUrl,
                wallet,
            )
            OpLog.record(ctx, "bridge", "push-face", "key=${OpLog.maskKey(scoped)} wallet=$wallet v=${cfg.version}")
        } catch (_: Throwable) {
        }
    }

    internal const val EMPTY_REPORT = "{\"updatedAt\":0,\"cards\":[]}"
}

/**
 * 计算全量快照需要移除的旧卡 key
 *
 * 限定同一钱包，且不在本次快照中，供 OPPO 等全量上报在钱包移除卡片后清理历史条目
 */
internal fun removedKeysForFullSnapshot(
    existing: Map<String, CardInfo>,
    incomingKeys: Set<String>,
    replaceWallet: String,
): List<String> {
    val wallet = WalletScope.normalize(replaceWallet)
    return existing.entries.mapNotNull { (key, card) ->
        val sameWallet = WalletScope.normalize(card.walletPackage) == wallet
        if (sameWallet && key !in incomingKeys) key else null
    }
}
