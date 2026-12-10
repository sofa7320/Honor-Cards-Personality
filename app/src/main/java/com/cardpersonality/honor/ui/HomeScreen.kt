package com.cardpersonality.honor.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator as M3CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider as M3HorizontalDivider
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as M3Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TopAppBar as M3TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.FaceImageLoader
import com.cardpersonality.honor.R
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.data.Contract
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.theme.DesignSystem
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import com.cardpersonality.honor.ui.util.OppoEngineProbe
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Snapshot of Home data kept by AppRoot so returning from the editor does not reload/flash. */
data class HomeSnapshot(
    val cards: List<CardInfo>,
    val reportUpdatedAt: Long,
    val storeVersion: Int,
)

/** Home: cards reported by the hook (grouped by family) + per-type default entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    ctx: Context,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenAbout: () -> Unit = {},
    initialSnapshot: HomeSnapshot? = null,
    onSnapshot: (HomeSnapshot) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    /** Round 31: pause automatic refresh/thumbnail work while a navigation transition runs. */
    allowAutoRefresh: Boolean = true,
    bottomContentPadding: Dp = 0.dp,
) {
    var cards by remember { mutableStateOf(initialSnapshot?.cards ?: emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var reportUpdatedAt by remember { mutableStateOf(initialSnapshot?.reportUpdatedAt ?: 0L) }
    var loading by remember { mutableStateOf(initialSnapshot == null) }
    var showPullIndicator by remember { mutableStateOf(false) }
    var moduleConnected by remember { mutableStateOf<Boolean?>(null) }
    // Round 37: whether every reported card's face is readable (faceUrl or local original exists).
    var facesReadable by remember { mutableStateOf(false) }
    var hasLoadedOnce by remember { mutableStateOf(initialSnapshot != null) }
    var manualRefresh by remember { mutableStateOf(false) }
    var storeVersion by remember { mutableIntStateOf(initialSnapshot?.storeVersion ?: 0) }
    var detectedWallets by remember { mutableStateOf<List<WalletPackages.InstalledWallet>>(emptyList()) }
    var walletSnapshot by remember { mutableStateOf<WalletsSnapshot?>(null) }
    var oppoEngineStatus by remember { mutableStateOf<OppoEngineStatus?>(null) }
    var exportingDiagnostics by remember { mutableStateOf(false) }
    var refreshOriginalsOnResume by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearanceState.current
    val isM3 = appearance.designSystem == DesignSystem.MATERIAL_EXPRESSIVE

    val walletPackagesText = remember(detectedWallets, walletSnapshot) {
        val installed = walletSnapshot?.installedPackages?.takeIf { it.isNotEmpty() }
            ?: detectedWallets.map { it.packageName }
        installed.joinToString(" / ").ifEmpty { "未检测到已安装的受支持钱包" }
    }
    val activeWalletPackage = walletSnapshot?.activeWalletPackage
        ?: detectedWallets.singleOrNull()?.packageName

    val customCardCount = remember(cards, reloadKey, activeWalletPackage, storeVersion) {
        cards.count { card ->
            val wallet = card.walletPackage.takeIf { it.isNotBlank() } ?: activeWalletPackage
            FaceRepository.hasCustomFace(ctx, card.key.type, card.key.id, wallet)
        }
    }

    // Refresh the card report whenever the panel comes back to the foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshOriginalsOnResume = true
                reloadKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reloadKey, allowAutoRefresh) {
        if (!allowAutoRefresh) return@LaunchedEffect
        if (!hasLoadedOnce || manualRefresh) loading = true
        manualRefresh = false
        val loadResult = runCatching {
            withContext(Dispatchers.IO) {
                runCatching {
                    com.cardpersonality.honor.data.bridge.PanelBridgeServer.ensureStarted(ctx)
                }
                cards = FaceRepository.cards(ctx).filterNot { isPlaceholderCard(it) }
                facesReadable = cards.isNotEmpty() && cards.all { card ->
                    !card.faceUrl.isNullOrBlank() ||
                        FaceRepository.originalSnapshotFile(ctx, card.type, card.key.id)?.isFile == true
                }
                if (refreshOriginalsOnResume) {
                    refreshOriginalsOnResume = false
                    cards.forEach { card ->
                        if (card.key.id != CardKey.TYPE_DEFAULT_ID &&
                            !FaceRepository.hasCustomFace(
                                ctx, card.key.type, card.key.id, card.walletPackage,
                            )
                        ) {
                            com.cardpersonality.honor.ui.util.OriginalSnapshotRefresh.refreshIfNeeded(
                                ctx, card.key.type, card.key.id,
                            )
                        }
                    }
                }
                reportUpdatedAt = FaceRepository.reportUpdatedAt(ctx)
                storeVersion = FaceRepository.storeVersion(ctx)
                detectedWallets = WalletPackages.installed(ctx)
                walletSnapshot = WalletProbe.query(ctx)
                oppoEngineStatus = OppoEngineProbe.query(ctx)
            }
        }
        hasLoadedOnce = true
        onSnapshot(HomeSnapshot(cards, reportUpdatedAt, storeVersion))
        moduleConnected = withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.call(
                    Uri.parse("content://" + FaceRepository.AUTHORITY),
                    Contract.CALL_PING,
                    null,
                    null,
                ) != null
            }.getOrDefault(false)
        }
        loading = false
        showPullIndicator = false
        loadResult.exceptionOrNull()?.let { t ->
            Toast.makeText(
                ctx,
                "刷新失败：" + (t.message?.take(80) ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val oppoDetected = walletPackagesText.contains(WalletPackages.OPPO)
    val xiaomiDetected = walletPackagesText.contains(WalletPackages.XIAOMI)
    val oppoNotInjected = oppoDetected && oppoEngineStatus?.injected != true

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

    fun exportDiagnosticsNow() {
        if (exportingDiagnostics) return
        exportingDiagnostics = true
        scope.launch {
            val result = DiagnosticExporter.export(ctx)
            exportingDiagnostics = false
            if (result.ok) {
                val suffix = result.error?.let { "（$it）" } ?: ""
                Toast.makeText(ctx, "已导出诊断报告：${result.path}$suffix", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (result.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    val scrollBehavior = MiuixScrollBehavior()
    val pullToRefreshState = rememberPullToRefreshState()
    val blurEnabled = appearance.miuixBlurEnabled && remember { isRuntimeShaderSupported() }
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val topBarBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surfaceColor.copy(alpha = 0.78f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )

    val listContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item(key = "status_card") {
            StatusCard(
                moduleConnected = moduleConnected,
                reportUpdatedAt = reportUpdatedAt,
                cardCount = cards.size,
                customCardCount = customCardCount,
                facesReadable = facesReadable,
                walletPackagesText = walletPackagesText,
                versionName = BuildConfig.VERSION_NAME,
                oppoStatus = oppoEngineStatus,
                oppoDetected = oppoDetected,
                xiaomiDetected = xiaomiDetected,
                exportingDiagnostics = exportingDiagnostics,
                isM3 = isM3,
                onOpenLsposed = { openLsposed() },
                onExportDiagnostics = { exportDiagnosticsNow() },
            )
        }

        if (cards.isEmpty()) {
            item(key = "empty_state") {
                EmptyState(
                    loading = loading,
                    walletPackagesText = walletPackagesText,
                    oppoDetected = oppoDetected,
                    xiaomiDetected = xiaomiDetected,
                    oppoNotInjected = oppoNotInjected,
                    isM3 = isM3,
                    onOpenLsposed = { openLsposed() },
                    onRefresh = { triggerRefresh(fromPull = false) },
                    onOpenAbout = onOpenAbout,
                    onOpenSample = {
                        onOpenEditor(
                            EditorTarget(
                                key = CardKey(CardTypes.TRANSIT, "sample"),
                                title = "示例卡片",
                                subtitle = "交通卡 · 用于预览编辑器效果",
                            ),
                        )
                    },
                )
            }
        } else {
            item(key = "detected_header") {
                HomeSectionHeader("已识别的卡片", isM3 = isM3)
            }
            val grouped = cards.groupBy { it.type }
            val orderedTypes = CardTypes.ALL + grouped.keys.filter { it !in CardTypes.ALL }
            orderedTypes.forEach { type ->
                val list = grouped[type].orEmpty()
                if (list.isNotEmpty()) {
                    item(key = "type_header_$type") {
                        HomeSectionHeader(CardTypes.displayName(type), isM3 = isM3)
                    }
                    item(key = "type_group_$type") {
                        HomeGroupCard(isM3 = isM3) {
                            list.forEachIndexed { index, card ->
                                if (index > 0) {
                                    HomeGroupDivider(isM3 = isM3, startIndent = 120.dp)
                                }
                                DetectedCardRow(
                                    ctx = ctx,
                                    card = card,
                                    refreshToken = reloadKey,
                                    walletPackage = activeWalletPackage,
                                    onOpenEditor = onOpenEditor,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "type_default_header") {
            HomeSectionHeader("按卡类型设置", isM3 = isM3)
        }
        item(key = "type_default_hint") {
            Text(
                text = "为某一类卡片设置默认卡面；没有单独设置的卡片会使用这里的配置。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
        item(key = "type_default_group") {
            HomeGroupCard(isM3 = isM3) {
                CardTypes.ALL.forEachIndexed { index, type ->
                    if (index > 0) {
                        HomeGroupDivider(isM3 = isM3, startIndent = 120.dp)
                    }
                    TypeDefaultRow(
                        ctx = ctx,
                        type = type,
                        refreshToken = reloadKey,
                        walletPackage = activeWalletPackage,
                        onOpenEditor = onOpenEditor,
                    )
                }
            }
        }

        item(key = "bottom_tip") {
            Text(
                text = "提示：设置完成后重新打开钱包即可看到新的卡面。卡面仅保存在本机，不上传。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            )
        }
    }

    if (isM3) {
        M3Scaffold(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            topBar = {
                M3TopAppBar(
                    title = {
                        Column {
                            M3Text(
                                text = stringResource(R.string.app_name),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            M3Text(
                                text = "钱包卡面自定义",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    actions = {
                        M3IconButton(onClick = { triggerRefresh(fromPull = false) }) {
                            if (loading) {
                                M3CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                MiuixSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Refresh,
                                    contentDescription = "刷新",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                    weight = SymbolWeights.Medium,
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = showPullIndicator,
                onRefresh = { triggerRefresh(fromPull = true) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = bottomContentPadding + 28.dp,
                    ),
                    content = listContent,
                )
            }
        }
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = stringResource(R.string.app_name),
                    largeTitle = stringResource(R.string.app_name),
                    subtitle = "钱包卡面自定义",
                    scrollBehavior = scrollBehavior,
                    color = if (blurEnabled) Color.Transparent else surfaceColor,
                    modifier = if (blurEnabled) {
                        Modifier.textureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = 24f,
                            colors = topBarBlurColors,
                        )
                    } else {
                        Modifier
                    },
                    actions = {
                        IconButton(onClick = { triggerRefresh(fromPull = false) }) {
                            if (loading) {
                                Box(
                                    modifier = Modifier.size(22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(size = 20.dp, strokeWidth = 2.dp)
                                }
                            } else {
                                MiuixSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Refresh,
                                    contentDescription = "刷新",
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                    weight = SymbolWeights.Medium,
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                PullToRefresh(
                    isRefreshing = showPullIndicator,
                    onRefresh = { triggerRefresh(fromPull = true) },
                    pullToRefreshState = pullToRefreshState,
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                    topAppBarScrollBehavior = scrollBehavior,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding() + 4.dp,
                            bottom = bottomContentPadding + 28.dp,
                        ),
                        content = listContent,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(title: String, isM3: Boolean) {
    if (isM3) {
        M3Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp),
        )
    } else {
        SmallTitle(title)
    }
}

@Composable
private fun HomeGroupCard(
    isM3: Boolean,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    if (isM3) {
        val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isLight) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column(modifier = Modifier.padding(insideMargin)) {
                content()
            }
        }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            cornerRadius = 16.dp,
            insideMargin = insideMargin,
        ) {
            content()
        }
    }
}

@Composable
private fun HomeGroupDivider(isM3: Boolean, startIndent: Dp = 16.dp) {
    if (isM3) {
        M3HorizontalDivider(
            modifier = Modifier.padding(start = startIndent, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )
    } else {
        HorizontalDivider(modifier = Modifier.padding(start = startIndent, end = 16.dp))
    }
}

@Composable
private fun StatusCard(
    moduleConnected: Boolean?,
    reportUpdatedAt: Long,
    cardCount: Int,
    customCardCount: Int,
    facesReadable: Boolean,
    walletPackagesText: String,
    versionName: String,
    oppoStatus: OppoEngineStatus?,
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    exportingDiagnostics: Boolean,
    isM3: Boolean,
    onOpenLsposed: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    var expandedProcesses by remember { mutableStateOf(setOf<String>()) }
    val hookReported = reportUpdatedAt > 0L
    // Round 37: red = module unavailable or no cards; yellow = checking / activated but a face is
    // unreadable; green = activated + cards + every face readable.
    val accent = when {
        moduleConnected == false || cardCount == 0 -> Color(0xFFE94634)
        moduleConnected == null -> Color(0xFFFFB020)
        facesReadable -> Color(0xFF34C759)
        else -> Color(0xFFFFB020)
    }
    val title = when {
        moduleConnected == false -> "配置服务不可用"
        moduleConnected == null -> "正在检查模块状态…"
        hookReported && cardCount > 0 -> "模块通信正常"
        hookReported -> "模块已连接，未识别到卡片"
        else -> "等待卡片上报"
    }
    HomeGroupCard(isM3 = isM3) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                    )
                    if (walletPackagesText.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = walletPackagesText,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (cardCount > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "已识别 $cardCount 张卡片 · $customCardCount 张已自定义",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                if (moduleConnected == null) {
                    Box(
                        modifier = Modifier.size(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(size = 24.dp, strokeWidth = 2.5.dp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .squircleBackground(
                                color = MiuixTheme.colorScheme.secondaryContainer,
                                cornerRadius = 8.dp,
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "v$versionName",
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            // OPPO self-diagnosis (only shown when OPPO wallet is installed).
            if (oppoDetected && oppoStatus != null) {
                HomeGroupDivider(isM3 = isM3, startIndent = 18.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "欧加钱包注入状态",
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    )
                    if (oppoStatus.processes.isNotEmpty()) {
                        Text(
                            text = "检测到 ${oppoStatus.processes.size} 个进程（点击展开证据）",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        oppoStatus.processes.forEach { process ->
                            val expanded = process.name in expandedProcesses
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .squircleClip(8.dp)
                                    .clickable {
                                        expandedProcesses = if (expanded) {
                                            expandedProcesses - process.name
                                        } else {
                                            expandedProcesses + process.name
                                        }
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = process.name,
                                        style = MiuixTheme.textStyles.footnote1,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (process.isMain) "主进程" else "子进程",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "心跳 " + process.heartbeatText,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    MiuixSymbolIcon(
                                        symbol = MiuixIcons.Symbol.ChevronForward,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(if (expanded) 90f else 0f),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "armed=${process.armed} · hooks=${process.installedHooks}/${process.attemptedHooks} · missed=${process.missed.size}",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Text(
                                            text = process.classesSummary,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        if (process.missed.isNotEmpty()) {
                                            Text(
                                                text = "missed：" + process.missed.take(3).joinToString(", "),
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when {
                        oppoStatus.cardCount > 0 -> {
                            Text(
                                text = "欧加钱包已上报 ${oppoStatus.cardCount} 张卡片",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        !oppoStatus.bridgeConnected -> {
                            Text(
                                text = "面板 bridge 未连接",
                                style = MiuixTheme.textStyles.body1,
                            )
                            Text(
                                text = "请打开欧加钱包，并确认本模块已启用（v44+）：\n" +
                                    "1. 打开一次欧加钱包的卡包页\n" +
                                    "2. 打开 LSPosed → 模块 → 药做卡面，确认模块已启用且作用域已勾选「欧加钱包」\n" +
                                    "3. 勾选作用域后需软重启设备（或强行停止欧加钱包与药做卡面后再打开）",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextButton(
                                    text = "打开 LSPosed",
                                    onClick = onOpenLsposed,
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                                TextButton(
                                    text = if (exportingDiagnostics) "正在生成诊断报告…" else "导出诊断报告",
                                    onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                                )
                            }
                        }
                        oppoStatus.processes.isEmpty() -> {
                            Text(
                                text = "bridge 已连接，但尚未收到进程心跳",
                                style = MiuixTheme.textStyles.body1,
                            )
                            Text(
                                text = "请打开欧加钱包的卡包页或卡片详情页，然后返回本页刷新。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            TextButton(
                                text = if (exportingDiagnostics) "正在生成诊断报告…" else "导出诊断报告",
                                onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                            )
                        }
                        !oppoStatus.hasAnyHeartbeat -> {
                            Text(
                                text = "bridge 已连接，但进程心跳已过期",
                                style = MiuixTheme.textStyles.body1,
                            )
                            Text(
                                text = "请重新打开欧加钱包卡包页后再刷新；若持续无心跳，请软重启设备或重新启用本模块作用域。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            TextButton(
                                text = if (exportingDiagnostics) "正在生成诊断报告…" else "导出诊断报告",
                                onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                            )
                        }
                        !oppoStatus.hasMainHeartbeat -> {
                            val injectedNames = oppoStatus.freshProcesses
                                .joinToString(", ") { it.name }
                                .ifEmpty { "（子进程）" }
                            Text(
                                text = "已注入进程 $injectedNames，但主进程未注入",
                                style = MiuixTheme.textStyles.body1,
                            )
                            Text(
                                text = "主进程尚未加载模块：请软重启设备（或强行停止欧加钱包与药做卡面后重新打开）再试。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        else -> {
                            val main = oppoStatus.mainProcess
                            val hooks = main?.installedHooks ?: oppoStatus.hooks
                            val connectedProcess = oppoStatus.lastHelloProcess
                                ?: main?.name
                                ?: oppoStatus.processName
                                ?: "欧加钱包"
                            Text(
                                text = "已连接进程 $connectedProcess，heartbeat ${main?.heartbeatText ?: oppoStatus.heartbeatText}；" +
                                    "hooks=$hooks；port=${oppoStatus.bridgePort}",
                                style = MiuixTheme.textStyles.body1,
                            )
                            if (main != null && main.classProbes.isNotEmpty()) {
                                Text(
                                    text = main.classesSummary,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            val missingClasses = main?.classProbes.orEmpty()
                                .filterValues { found -> !found }
                                .keys
                                .filter { key -> key == "NfcCard" || key == "NfcCardRoomDao_Impl" }
                            if (missingClasses.isNotEmpty()) {
                                Text(
                                    text = "关键类未找到（${missingClasses.joinToString(", ")}），" +
                                        "模块可能与当前欧加钱包版本不匹配，请导出诊断报告。",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.error,
                                )
                            } else {
                                Text(
                                    text = "已注入、尚未识别到卡片：请打开卡包页后刷新。",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            TextButton(
                                text = if (exportingDiagnostics) "正在生成诊断报告…" else "导出诊断报告",
                                onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                            )
                        }
                    }
                }
            }

            if (xiaomiDetected) {
                HomeGroupDivider(isM3 = isM3, startIndent = 18.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("小米智能卡", style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium))
                    Text(
                        text = if (cardCount > 0) {
                            "已检测到小米智能卡；如卡片未显示，请打开小米智能卡后返回本页刷新。"
                        } else {
                            "已检测到小米智能卡：请打开小米智能卡后返回本页刷新。"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectedCardRow(
    ctx: Context,
    card: CardInfo,
    refreshToken: Int,
    walletPackage: String?,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val cardWallet = card.walletPackage.takeIf { it.isNotBlank() } ?: walletPackage
    val cfg = remember(card.key.fileKey, refreshToken, cardWallet) {
        FaceRepository.resolveConfig(ctx, card.key.type, card.key.id, cardWallet)
            ?: CardFaceConfig()
    }
    val displayName = card.name.ifBlank { CardTypes.displayName(card.type) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onOpenEditor(
                    EditorTarget(
                        key = card.key,
                        title = displayName,
                        subtitle = card.subtitle.ifBlank { CardTypes.displayName(card.type) },
                        appElementIds = card.appElementIds,
                        walletPackage = cardWallet,
                        faceUrl = card.faceUrl,
                    ),
                )
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardFaceRowThumbnail(ctx, card, cfg, refreshToken)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayName,
                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (cfg.hasCustomFace) {
                    Spacer(Modifier.width(8.dp))
                    CustomBadge()
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = buildString {
                    append(card.subtitle.ifBlank { CardTypes.displayName(card.type) })
                    if (card.lastSeen > 0L) {
                        append(" · ")
                        append(formatTime(card.lastSeen))
                    }
                },
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        MiuixSymbolIcon(
            symbol = MiuixIcons.Symbol.ChevronForward,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun TypeDefaultRow(
    ctx: Context,
    type: String,
    refreshToken: Int,
    walletPackage: String?,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val key = remember(type) { CardKey.typeDefault(type) }
    val cfg = remember(type, key, refreshToken) {
        FaceRepository.loadCard(ctx, key) ?: CardFaceConfig()
    }
    val displayName = CardTypes.displayName(type)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onOpenEditor(
                    EditorTarget(
                        key = key,
                        title = "$displayName · 默认卡面",
                        subtitle = "对该类型下所有未单独设置的卡片生效",
                        walletPackage = walletPackage,
                    ),
                )
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeDefaultThumbnail(ctx, type, cfg, refreshToken)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayName,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (cfg.hasCustomFace) {
                    Spacer(Modifier.width(8.dp))
                    CustomBadge()
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (cfg.hasCustomFace) "已设置默认卡面" else "未设置 · 使用钱包原始卡面",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        MiuixSymbolIcon(
            symbol = MiuixIcons.Symbol.ChevronForward,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CardFaceRowThumbnail(
    ctx: Context,
    card: CardInfo,
    cfg: CardFaceConfig,
    refreshToken: Int,
) {
    val density = LocalDensity.current
    val thumbTargetPx = with(density) { 120.dp.toPx().toInt() }.coerceIn(96, 640)
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        card.key.fileKey,
        cfg.version,
        cfg.hasCustomFace,
        card.lastSeen,
        card.faceUrl,
        thumbTargetPx,
        refreshToken,
    ) {
        value = withContext(Dispatchers.IO) {
            val wallet = card.walletPackage.takeIf { it.isNotBlank() }
            var file = if (cfg.hasCustomFace) {
                FaceRepository.exportFileFor(ctx, card.type, card.key.id, wallet)
            } else {
                FaceRepository.ensureOriginalFace(ctx, card)
            }
            if (file == null && !card.faceUrl.isNullOrBlank()) {
                file = com.cardpersonality.honor.ui.util.FaceUrlFallback.ensureDownloaded(
                    ctx, card.type, card.key.id, card.faceUrl,
                )
            }
            file?.let { f ->
                FaceImageLoader.evict(f.absolutePath)
                FaceImageLoader.load(f.absolutePath, thumbTargetPx)?.asImageBitmap()
            }
        }
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .width(92.dp)
            .height(57.dp)
            .squircleClip(10.dp)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF343A46), Color(0xFF1C1F26)),
                ),
            )
            .squircleBorder(
                width = 0.5.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.45f),
                cornerRadius = 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiuixSymbolIcon(
                symbol = CardTypeUi.icon(card.type),
                contentDescription = null,
                tint = Color(0x88FFFFFF),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun TypeDefaultThumbnail(
    ctx: Context,
    type: String,
    cfg: CardFaceConfig,
    refreshToken: Int,
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        type,
        cfg.version,
        cfg.hasCustomFace,
        refreshToken,
    ) {
        value = withContext(Dispatchers.IO) {
            if (!cfg.hasCustomFace) {
                null
            } else {
                FaceRepository.exportFileFor(ctx, type, CardKey.TYPE_DEFAULT_ID)
                    ?.let { file ->
                        FaceImageLoader.evict(file.absolutePath)
                        FaceImageLoader.load(file.absolutePath, 320)?.asImageBitmap()
                    }
            }
        }
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .width(92.dp)
            .height(57.dp)
            .squircleClip(10.dp)
            .background(MiuixTheme.colorScheme.secondaryVariant)
            .squircleBorder(
                width = 0.5.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.45f),
                cornerRadius = 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiuixSymbolIcon(
                symbol = CardTypeUi.icon(type),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSecondaryVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun CustomBadge() {
    Box(
        modifier = Modifier
            .squircleBackground(
                color = MiuixTheme.colorScheme.tertiaryContainer,
                cornerRadius = 6.dp,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "已自定义",
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyState(
    loading: Boolean,
    walletPackagesText: String,
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    oppoNotInjected: Boolean,
    isM3: Boolean,
    onOpenLsposed: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSample: () -> Unit,
) {
    HomeGroupCard(
        isM3 = isM3,
        insideMargin = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .squircleBackground(
                        color = MiuixTheme.colorScheme.secondaryContainer,
                        cornerRadius = 18.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                MiuixSymbolIcon(
                    symbol = MiuixIcons.Symbol.Wallet,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text("尚未识别到卡片", style = MiuixTheme.textStyles.title4)
            Text(
                text = when {
                    oppoDetected ->
                        "打开一次欧加钱包的卡包页/详情页后返回本页刷新；也可以先按卡类型设置默认卡面。"
                    xiaomiDetected ->
                        "打开一次小米智能卡后返回本页刷新；也可以先按卡类型设置默认卡面。"
                    else ->
                        "打开一次荣耀钱包后返回本页刷新；也可以先按卡类型设置默认卡面。"
                },
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = walletPackagesText,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
            if (walletPackagesText.contains("未检测到")) {
                Text(
                    text = "请安装荣耀钱包或欧加钱包，并先打开一次本应用；若已安装仍显示未检测到，请确认系统钱包包名是否在已支持列表中。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRefresh,
                enabled = !loading,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.widthIn(min = 180.dp),
            ) { Text(if (loading) "刷新中…" else "刷新") }
            if (oppoNotInjected) {
                TextButton(
                    text = "打开 LSPosed",
                    onClick = onOpenLsposed,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "查看支持的钱包",
                    onClick = onOpenAbout,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "打开示例编辑器",
                    onClick = onOpenSample,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Round 22: wallet "add card" placeholders are reported like real cards on some OPPO builds
 * (name「添加卡」/ identity -1). Hide them defensively at the list layer too.
 */
private fun isPlaceholderCard(card: CardInfo): Boolean {
    val identity = card.key.id.trim()
    if (identity.isEmpty() || identity == "-1") return true
    val name = card.name.trim()
    if (name.isEmpty()) return false
    return name == "添加" ||
        name == "添加卡" ||
        name == "添加交通卡" ||
        name == "添加门禁卡" ||
        name.contains("添加卡") ||
        name.contains("添加交通卡") ||
        name.contains("添加门禁卡")
}

private fun formatTime(millis: Long): String {
    if (millis <= 0L) return ""
    return try {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
    } catch (_: Throwable) {
        ""
    }
}
