package com.cardpersonality.honor.ui
import com.cardpersonality.honor.ui.miuix.HomeScreen

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.data.Contract
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.data.bridge.PanelBridgeServer
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import com.cardpersonality.honor.ui.util.OppoEngineProbe
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import com.cardpersonality.honor.ui.util.OriginalSnapshotRefresh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Snapshot of Home data kept by AppRoot so returning from Editor or switching tabs never flashes. */
data class HomeSnapshot(
    val cards: List<CardInfo>,
    val reportUpdatedAt: Long,
    val storeVersion: Int,
    val cardConfigs: Map<String, CardFaceConfig> = emptyMap(),
    val typeConfigs: Map<String, CardFaceConfig> = emptyMap(),
)

/**
 * Shared state + IO controller used by BOTH Miuix [HomeScreen] and COUI [com.cardpersonality.honor.ui.coui.CouiHomeScreen].
 *
 * v0.2.32 architecture upgrade:
 *  - Consolidates all Home IO (`FaceRepository`, `WalletProbe`, `OppoEngineProbe`, `CALL_PING`)
 *    into a single [Dispatchers.IO] pass.
 *  - Precomputes [cardConfigs], [typeConfigs], and [customCardCount] off the main thread from one
 *    immutable [com.cardpersonality.honor.data.ConfigStore] snapshot (zero main-thread disk IO).
 */
@Stable
internal class HomeDataController(
    private val ctx: Context,
    initialSnapshot: HomeSnapshot?,
    private val onSnapshot: (HomeSnapshot) -> Unit,
    private val minPullRefreshDelayMs: Long,
) {
    var cards by mutableStateOf(initialSnapshot?.cards ?: emptyList())
        private set
    var cardConfigs by mutableStateOf(initialSnapshot?.cardConfigs ?: emptyMap())
        private set
    var typeConfigs by mutableStateOf(initialSnapshot?.typeConfigs ?: emptyMap())
        private set
    var reloadKey by mutableIntStateOf(0)
        private set
    var reportUpdatedAt by mutableStateOf(initialSnapshot?.reportUpdatedAt ?: 0L)
        private set
    var loading by mutableStateOf(initialSnapshot == null)
        private set
    var showPullIndicator by mutableStateOf(false)
        private set
    var moduleConnected by mutableStateOf<Boolean?>(null)
        private set
    var facesReadable by mutableStateOf(false)
        private set
    var storeVersion by mutableIntStateOf(initialSnapshot?.storeVersion ?: 0)
        private set
    var detectedWallets by mutableStateOf<List<WalletPackages.InstalledWallet>>(emptyList())
        private set
    var walletSnapshot by mutableStateOf<WalletsSnapshot?>(null)
        private set
    var oppoEngineStatus by mutableStateOf<OppoEngineStatus?>(null)
        private set
    var exportingDiagnostics by mutableStateOf(false)
        private set

    private var hasLoadedOnce by mutableStateOf(initialSnapshot != null)
    private var manualRefresh by mutableStateOf(false)
    private var refreshOriginalsOnResume by mutableStateOf(false)

    val walletPackagesText: String
        get() {
            val installed = walletSnapshot?.installedPackages?.takeIf { it.isNotEmpty() }
                ?: detectedWallets.map { it.packageName }
            return installed.joinToString(" / ").ifEmpty { "未检测到已安装的受支持钱包" }
        }

    val activeWalletPackage: String?
        get() = walletSnapshot?.activeWalletPackage
            ?: detectedWallets.singleOrNull()?.packageName

    /** 当前宿主钱包的显示名称（荣耀钱包 / 欧加钱包 / 小米智能卡）。 */
    val activeWalletLabel: String
        get() {
            val pkg = activeWalletPackage
                ?: cards.firstOrNull()?.walletPackage?.takeIf { it.isNotBlank() }
                ?: detectedWallets.singleOrNull()?.packageName
                ?: walletSnapshot?.wallets?.firstOrNull { it.installed }?.packageName
            val probed = walletSnapshot?.wallets?.firstOrNull { it.packageName == pkg }
            return probed?.label?.takeIf { it.isNotBlank() }
                ?: detectedWallets.firstOrNull { it.packageName == pkg }?.displayName
                ?: pkg?.let(WalletPackages::displayName)
                ?: "钱包"
        }

    /** 当前宿主钱包的版本号（versionName）；未安装或查询失败时为 null。 */
    val activeWalletVersionName: String?
        get() {
            val pkg = activeWalletPackage
                ?: cards.firstOrNull()?.walletPackage?.takeIf { it.isNotBlank() }
                ?: detectedWallets.singleOrNull()?.packageName
                ?: walletSnapshot?.wallets?.firstOrNull { it.installed }?.packageName
            return walletSnapshot?.wallets
                ?.firstOrNull { it.packageName == pkg && it.installed }
                ?.versionName?.takeIf { it.isNotBlank() }
                ?: walletSnapshot?.wallets
                    ?.firstOrNull { it.packageName == pkg }
                    ?.versionName?.takeIf { it.isNotBlank() }
                ?: detectedWallets.firstOrNull { it.packageName == pkg }?.versionName
                    ?.takeIf { it.isNotBlank() }
        }

    val customCardCount: Int
        get() = cards.count { card -> cardConfigs[card.scopedFileKey()]?.hasCustomFace == true }

    val oppoDetected: Boolean
        get() = walletPackagesText.contains(WalletPackages.OPPO)

    val xiaomiDetected: Boolean
        get() = walletPackagesText.contains(WalletPackages.XIAOMI)

    val oppoNotInjected: Boolean
        get() = oppoDetected && oppoEngineStatus?.injected != true

    fun configFor(card: CardInfo): CardFaceConfig =
        cardConfigs[card.scopedFileKey()] ?: CardFaceConfig()

    fun typeDefaultConfig(type: String): CardFaceConfig =
        typeConfigs[type] ?: CardFaceConfig()

    fun onResume() {
        refreshOriginalsOnResume = true
        reloadKey++
    }

    fun triggerRefresh(fromPull: Boolean = false) {
        if (loading) return
        manualRefresh = true
        if (fromPull) showPullIndicator = true
        reloadKey++
    }

    fun openLsposed() {
        if (!OppoEngineProbe.openLsposedManager(ctx)) {
            Toast.makeText(
                ctx,
                "未找到 LSPosed 管理器，请在 LSPosed 中手动为「欧加钱包」勾选模块作用域",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    suspend fun exportDiagnosticsNow() {
        if (exportingDiagnostics) return
        exportingDiagnostics = true
        val result = DiagnosticExporter.export(ctx)
        exportingDiagnostics = false
        if (result.ok) {
            val suffix = result.error?.let { "（$it）" } ?: ""
            Toast.makeText(ctx, "已导出诊断报告至 ${result.path}$suffix", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(ctx, "导出失败：" + (result.error ?: "未知错误"), Toast.LENGTH_LONG).show()
        }
    }

    suspend fun performLoad() {
        if (!hasLoadedOnce || manualRefresh) loading = true
        manualRefresh = false
        val doRefreshOriginals = refreshOriginalsOnResume
        refreshOriginalsOnResume = false

        val outcome = runCatching {
            withContext(Dispatchers.IO) {
                runCatching { PanelBridgeServer.ensureStarted(ctx) }
                val report = FaceRepository.reportSnapshot(ctx)
                val store = FaceRepository.store(ctx)
                val filteredCards = report.cards.filterNot { isPlaceholderCard(it) }
                val wallets = WalletPackages.installed(ctx)
                val probedWallets = WalletProbe.query(ctx)
                val activeWallet = probedWallets?.activeWalletPackage
                    ?: wallets.singleOrNull()?.packageName

                val resolvedCardConfigs = HashMap<String, CardFaceConfig>(filteredCards.size)
                for (card in filteredCards) {
                    val wallet = card.walletPackage.takeIf { it.isNotBlank() } ?: activeWallet
                    val cfg = FaceRepository.effectiveFromStore(store, card.key.type, card.key.id, wallet)?.config
                        ?: CardFaceConfig()
                    resolvedCardConfigs[card.scopedFileKey()] = cfg
                }

                val resolvedTypeConfigs = HashMap<String, CardFaceConfig>(CardTypes.ALL.size)
                for (type in CardTypes.ALL) {
                    val cfg = FaceRepository.loadCardFromStore(store, CardKey.typeDefault(type), activeWallet)
                        ?: CardFaceConfig()
                    resolvedTypeConfigs[type] = cfg
                }

                val readable = filteredCards.isNotEmpty() && filteredCards.all { card ->
                    !card.faceUrl.isNullOrBlank() ||
                        FaceRepository.originalSnapshotFile(ctx, card.type, card.key.id)?.isFile == true
                }

                if (doRefreshOriginals) {
                    for (card in filteredCards) {
                        if (card.key.id != CardKey.TYPE_DEFAULT_ID &&
                            resolvedCardConfigs[card.scopedFileKey()]?.hasCustomFace != true
                        ) {
                            OriginalSnapshotRefresh.refreshIfNeeded(ctx, card.key.type, card.key.id)
                        }
                    }
                }

                val oppoStatus = OppoEngineProbe.query(ctx)
                val connected = runCatching {
                    ctx.contentResolver.call(
                        Uri.parse("content://" + FaceRepository.AUTHORITY),
                        Contract.CALL_PING,
                        null,
                        null,
                    ) != null
                }.getOrDefault(false)

                LoadPayload(
                    cards = filteredCards,
                    cardConfigs = resolvedCardConfigs,
                    typeConfigs = resolvedTypeConfigs,
                    reportUpdatedAt = report.updatedAt,
                    storeVersion = store.version,
                    facesReadable = readable,
                    detectedWallets = wallets,
                    walletSnapshot = probedWallets,
                    oppoEngineStatus = oppoStatus,
                    moduleConnected = connected,
                )
            }
        }

        outcome.onSuccess { data ->
            cards = data.cards
            cardConfigs = data.cardConfigs
            typeConfigs = data.typeConfigs
            reportUpdatedAt = data.reportUpdatedAt
            storeVersion = data.storeVersion
            facesReadable = data.facesReadable
            detectedWallets = data.detectedWallets
            walletSnapshot = data.walletSnapshot
            oppoEngineStatus = data.oppoEngineStatus
            moduleConnected = data.moduleConnected
            onSnapshot(
                HomeSnapshot(
                    cards = data.cards,
                    reportUpdatedAt = data.reportUpdatedAt,
                    storeVersion = data.storeVersion,
                    cardConfigs = data.cardConfigs,
                    typeConfigs = data.typeConfigs,
                ),
            )
        }
        hasLoadedOnce = true
        if (showPullIndicator && minPullRefreshDelayMs > 0L) {
            delay(minPullRefreshDelayMs)
        }
        loading = false
        showPullIndicator = false
        outcome.exceptionOrNull()?.let { t ->
            if (t is CancellationException) throw t
            Toast.makeText(
                ctx,
                "刷新失败：" + (t.message?.take(80) ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private data class LoadPayload(
        val cards: List<CardInfo>,
        val cardConfigs: Map<String, CardFaceConfig>,
        val typeConfigs: Map<String, CardFaceConfig>,
        val reportUpdatedAt: Long,
        val storeVersion: Int,
        val facesReadable: Boolean,
        val detectedWallets: List<WalletPackages.InstalledWallet>,
        val walletSnapshot: WalletsSnapshot?,
        val oppoEngineStatus: OppoEngineStatus?,
        val moduleConnected: Boolean,
    )
}

@Composable
internal fun rememberHomeDataController(
    ctx: Context,
    initialSnapshot: HomeSnapshot?,
    onSnapshot: (HomeSnapshot) -> Unit,
    allowAutoRefresh: Boolean,
    minPullRefreshDelayMs: Long = 0L,
): HomeDataController {
    val controller = remember(ctx) {
        HomeDataController(
            ctx = ctx,
            initialSnapshot = initialSnapshot,
            onSnapshot = onSnapshot,
            minPullRefreshDelayMs = minPullRefreshDelayMs,
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(controller.reloadKey, allowAutoRefresh) {
        if (!allowAutoRefresh) return@LaunchedEffect
        controller.performLoad()
    }
    return controller
}
