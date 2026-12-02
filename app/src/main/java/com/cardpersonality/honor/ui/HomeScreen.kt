package com.cardpersonality.honor.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import com.cardpersonality.honor.ui.util.OppoEngineProbe
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.BankCards
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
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
@Composable
fun HomeScreen(
    ctx: Context,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenAbout: () -> Unit = {},
    initialSnapshot: HomeSnapshot? = null,
    onSnapshot: (HomeSnapshot) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState =
        androidx.compose.foundation.lazy.rememberLazyListState(),
    /** Round 31: pause automatic refresh/thumbnail work while a navigation transition runs. */
    allowAutoRefresh: Boolean = true,
) {
    var cards by remember { mutableStateOf(initialSnapshot?.cards ?: emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var reportUpdatedAt by remember { mutableStateOf(initialSnapshot?.reportUpdatedAt ?: 0L) }
    var loading by remember { mutableStateOf(initialSnapshot == null) }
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
    val walletPackagesText = remember(detectedWallets, walletSnapshot) {
        val installed = walletSnapshot?.installedPackages?.takeIf { it.isNotEmpty() }
            ?: detectedWallets.map { it.packageName }
        installed.joinToString(" / ").ifEmpty { "未检测到已安装的受支持钱包" }
    }
    val activeWalletPackage = walletSnapshot?.activeWalletPackage
        ?: detectedWallets.singleOrNull()?.packageName

    // Refresh the card report whenever the panel comes back to the foreground (e.g. after
    // the user opened the wallet once so the hook could report detected cards).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // Round 23: coming back from the wallet may mean the user changed a card face
                // natively there (e.g. Honor access card). Invalidate uncustomized snapshots.
                refreshOriginalsOnResume = true
                reloadKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reloadKey, allowAutoRefresh) {
        if (!allowAutoRefresh) return@LaunchedEffect
        // Round 28: returning from the editor reuses the retained snapshot and refreshes silently
        // (no full-page loading / list rebuild); only the manual refresh button shows a spinner.
        if (!hasLoadedOnce || manualRefresh) loading = true
        manualRefresh = false
        val loadResult = runCatching {
            withContext(Dispatchers.IO) {
                // Round 18: bridge is the OPPO IPC path; ensure it is listening before reading state.
                runCatching {
                    com.cardpersonality.honor.data.bridge.PanelBridgeServer.ensureStarted(ctx)
                }
                cards = FaceRepository.cards(ctx).filterNot { isPlaceholderCard(it) }
                // Round 37: green status requires readable faces, not just hookReported.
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
    // Watch the stored config version so a face change made elsewhere (editor save, hook write)
    // refreshes the list + thumbnails automatically instead of waiting for an app restart.
    // Round 25: the 1.5 s storeVersion/reportVersion polling watcher was removed. The list is
    // refreshed on first frame (initial LaunchedEffect(reloadKey)) and on ON_RESUME (returning
    // from the editor/wallet); the top-right refresh button remains for manual refresh.

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                subtitle = "钱包卡面自定义",
                actions = {
                    IconButton(onClick = { if (!loading) { manualRefresh = true; reloadKey++ } }) {
                        if (loading) {
                            Box(
                                modifier = Modifier.size(26.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(size = 26.dp, strokeWidth = 2.dp)
                            }
                        } else {
                            Icon(MiuixIcons.Refresh, contentDescription = "刷新")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
            ),
        ) {
            item {
                StatusCard(
                    moduleConnected = moduleConnected,
                    reportUpdatedAt = reportUpdatedAt,
                    cardCount = cards.size,
                    facesReadable = facesReadable,
                    walletPackagesText = walletPackagesText,
                    versionName = BuildConfig.VERSION_NAME,
                    oppoStatus = oppoEngineStatus,
                    oppoDetected = oppoDetected,
                    xiaomiDetected = xiaomiDetected,
                    exportingDiagnostics = exportingDiagnostics,
                    onOpenLsposed = { openLsposed() },
                    onExportDiagnostics = { exportDiagnosticsNow() },
                )
            }

            val grouped = cards.groupBy { it.type }
            if (cards.isEmpty()) {
                item {
                    EmptyState(
                        loading = loading,
                        reportUpdatedAt = reportUpdatedAt,
                        cardCount = cards.size,
                        walletPackagesText = walletPackagesText,
                        oppoDetected = oppoDetected,
                        xiaomiDetected = xiaomiDetected,
                        oppoNotInjected = oppoNotInjected,
                        onOpenLsposed = { openLsposed() },
                        onRefresh = { if (!loading) reloadKey++ },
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
                item { SmallTitle("已识别的卡片") }
                CardTypes.ALL.forEach { type ->
                    val list = grouped[type].orEmpty()
                    if (list.isNotEmpty()) {
                        item { SmallTitle(CardTypes.displayName(type)) }
                        items(list, key = { it.key.fileKey }) { card ->
                            DetectedCardRow(ctx, card, reloadKey, activeWalletPackage, onOpenEditor)
                        }
                    }
                }
                val otherTypes = grouped.keys.filter { it !in CardTypes.ALL }
                otherTypes.forEach { type ->
                    item { SmallTitle(CardTypes.displayName(type)) }
                    items(grouped[type].orEmpty(), key = { it.key.fileKey }) { card ->
                        DetectedCardRow(ctx, card, reloadKey, activeWalletPackage, onOpenEditor)
                    }
                }
            }

            item { SmallTitle("按卡类型设置") }
            item {
                Text(
                    text = "为某一类卡片设置默认卡面；没有单独设置的卡片会使用这里的配置。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                )
            }
            items(CardTypes.ALL, key = { "type_$it" }) { type ->
                TypeDefaultRow(ctx, type, reloadKey, activeWalletPackage, onOpenEditor)
            }

            item {
                Text(
                    text = "提示：设置完成后重新打开钱包即可看到新的卡面。卡面仅保存在本机，不上传。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                )
            }

            item { SmallTitle("其他") }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    onClick = onOpenAbout,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            MiuixIcons.Info,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("关于", style = MiuixTheme.textStyles.body1)
                            Text(
                                text = "应用信息 · 支持的钱包版本 · 开源致谢",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                        Icon(
                            MiuixIcons.ChevronForward,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun StatusCard(
    moduleConnected: Boolean?,
    reportUpdatedAt: Long,
    cardCount: Int,
    facesReadable: Boolean,
    walletPackagesText: String,
    versionName: String,
    oppoStatus: OppoEngineStatus?,
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    exportingDiagnostics: Boolean,
    onOpenLsposed: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    // Round 16: per-process injection evidence (expandable rows).
    var expandedProcesses by remember { mutableStateOf(setOf<String>()) }
    val hookReported = reportUpdatedAt > 0L
    // Round 37: red = module unavailable or no cards; yellow = checking / activated but a face is
    // unreadable; green = activated + cards + every face readable (hookReported no longer decides).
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
    // Round 12: status line shows only the package name(s), no "识别钱包包名：" prefix.
    val summary = walletPackagesText
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MiuixTheme.textStyles.body1)
                    if (summary.isNotEmpty()) {
                        Text(
                            summary,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }
                if (moduleConnected == null) {
                    Box(
                        modifier = Modifier.size(30.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(size = 30.dp, strokeWidth = 2.5.dp)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "v$versionName",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }
            }

            // Round 15/16: OPPO self-diagnosis (only shown when the OPPO wallet is installed).
            if (oppoDetected && oppoStatus != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(0.5.dp)
                        .background(MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.2f)),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "欧加钱包注入状态",
                        style = MiuixTheme.textStyles.body1,
                    )
                    if (oppoStatus.processes.isNotEmpty()) {
                        Text(
                            text = "检测到 ${oppoStatus.processes.size} 个进程（点击展开证据）",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                        oppoStatus.processes.forEach { process ->
                            val expanded = process.name in expandedProcesses
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedProcesses = if (expanded) {
                                            expandedProcesses - process.name
                                        } else {
                                            expandedProcesses + process.name
                                        }
                                    }
                                    .padding(vertical = 6.dp),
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
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "心跳 " + process.heartbeatText,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        MiuixIcons.ChevronForward,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onBackgroundVariant,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(if (expanded) 90f else 0f),
                                    )
                                }
                                if (expanded) {
                                    Text(
                                        text = "armed=${process.armed} · hooks=${process.installedHooks}/${process.attemptedHooks} · missed=${process.missed.size}",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                    Text(
                                        text = process.classesSummary,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                    if (process.missed.isNotEmpty()) {
                                        Text(
                                            text = "missed：" + process.missed.take(3)
                                                .joinToString(", "),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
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
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                                    "3. 勾选作用域后需重启手机（或至少强行停止欧加钱包与药做卡面后再打开）",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                            TextButton(
                                text = "打开 LSPosed",
                                onClick = onOpenLsposed,
                            )
                            TextButton(
                                text = if (exportingDiagnostics) "正在生成诊断报告…" else "导出诊断报告",
                                onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                            )
                        }
                        oppoStatus.processes.isEmpty() -> {
                            Text(
                                text = "bridge 已连接，但尚未收到进程心跳",
                                style = MiuixTheme.textStyles.body1,
                            )
                            Text(
                                text = "请打开欧加钱包的卡包页或卡片详情页，然后返回本页刷新。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                                text = "请重新打开欧加钱包卡包页后再刷新；若持续无心跳，请重启手机或重新打开本模块作用域。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                                text = "主进程尚未加载模块：请重启手机（或强行停止欧加钱包与药做卡面后重新打开）再试。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            } else {
                                Text(
                                    text = "已注入、尚未识别到卡片：请打开卡包页后刷新。",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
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

            // Round 24: Xiaomi smart-card wallet detected — surface it in the status card even
            // before its module engine reports cards (the generic package line above may be long).
            if (xiaomiDetected) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(0.5.dp)
                        .background(MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.2f)),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("小米智能卡", style = MiuixTheme.textStyles.body1)
                    Text(
                        text = if (cardCount > 0) {
                            "已检测到小米智能卡；如卡片未显示，请打开小米智能卡后返回本页刷新。"
                        } else {
                            "已检测到小米智能卡：请打开小米智能卡后返回本页刷新。"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = {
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
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardFaceRowThumbnail(ctx, card, cfg, refreshToken)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName,
                        style = MiuixTheme.textStyles.subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    if (cfg.hasCustomFace) {
                        CustomBadge()
                    }
                }
                Text(
                    text = buildString {
                        append(card.subtitle.ifBlank { CardTypes.displayName(card.type) })
                        if (card.lastSeen > 0L) {
                            append(" · ")
                            append(formatTime(card.lastSeen))
                        }
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                MiuixIcons.ChevronForward,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.size(20.dp),
            )
        }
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = {
            onOpenEditor(
                EditorTarget(
                    key = key,
                    title = displayName + " · 默认卡面",
                    subtitle = "对该类型下所有未单独设置的卡片生效",
                    walletPackage = walletPackage,
                ),
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeDefaultThumbnail(ctx, type, cfg, refreshToken)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(displayName, style = MiuixTheme.textStyles.body1)
                    if (cfg.hasCustomFace) {
                        Spacer(Modifier.width(8.dp))
                        CustomBadge()
                    }
                }
                Text(
                    text = if (cfg.hasCustomFace) "已设置默认卡面" else "未设置 · 使用钱包原始卡面",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
            Icon(
                MiuixIcons.ChevronForward,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Row thumbnail: composed export when the card has a custom face, otherwise the wallet's current
 * face snapshot (hook-captured, or downloaded from the reported CDN URL), else a type icon.
 */
@Composable
private fun CardFaceRowThumbnail(
    ctx: Context,
    card: CardInfo,
    cfg: CardFaceConfig,
    refreshToken: Int,
) {
    // Round 25: decode at the display size (≤640 px) instead of the full-resolution export.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val thumbTargetPx = with(density) { 120.dp.toPx().toInt() }.coerceIn(96, 640)
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        card.key.fileKey,
        cfg.version,
        cfg.hasCustomFace,
        card.lastSeen,
        card.faceUrl,
        thumbTargetPx,
    ) {
        value = withContext(Dispatchers.IO) {
            val wallet = card.walletPackage.takeIf { it.isNotBlank() }
            var file = if (cfg.hasCustomFace) {
                FaceRepository.exportFileFor(ctx, card.type, card.key.id, wallet)
            } else {
                FaceRepository.ensureOriginalFace(ctx, card)
            }
            if (file == null && !card.faceUrl.isNullOrBlank()) {
                // Round 26: OPPO cards often have no local original but do report a faceUrl —
                // download it (deduplicated / 2 s debounced) so the list shows the wallet face.
                file = com.cardpersonality.honor.ui.util.FaceUrlFallback.ensureDownloaded(
                    ctx, card.type, card.key.id, card.faceUrl,
                )
            }
            file?.let { file ->
                // Cache key must follow the card key + config version: evict the old decode so a
                // freshly regenerated export/original snapshot is re-read (no app restart).
                FaceImageLoader.evict(file.absolutePath)
                FaceImageLoader.load(file.absolutePath, thumbTargetPx)?.asImageBitmap()
            }
        }
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .width(92.dp)
            .height(57.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF343A46), Color(0xFF1C1F26)),
                ),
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
            Icon(
                imageVector = CardTypeUi.icon(card.type),
                contentDescription = null,
                tint = Color(0x66FFFFFF),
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
            .clip(RoundedCornerShape(8.dp))
            .background(MiuixTheme.colorScheme.secondaryVariant),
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
            Icon(
                imageVector = CardTypeUi.icon(type),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSecondaryVariant,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun CustomBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "已自定义",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun EmptyState(
    loading: Boolean,
    reportUpdatedAt: Long,
    cardCount: Int,
    walletPackagesText: String,
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    oppoNotInjected: Boolean,
    onOpenLsposed: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSample: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                MiuixIcons.BankCards,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.size(46.dp),
            )
            Text("尚未识别到卡片", style = MiuixTheme.textStyles.subtitle)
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
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
            Text(
                text = walletPackagesText,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
            if (walletPackagesText.contains("未检测到")) {
                Text(
                    text = "请安装荣耀钱包或欧加钱包，并先打开一次本应用；若已安装仍显示未检测到，请确认系统钱包包名是否在已支持列表中。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onRefresh,
                enabled = !loading,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.widthIn(min = 160.dp),
            ) { Text(if (loading) "刷新中…" else "刷新") }
            if (oppoNotInjected) {
                TextButton(
                    text = "打开 LSPosed",
                    onClick = onOpenLsposed,
                )
            }
            TextButton(
                text = "查看支持的钱包",
                onClick = onOpenAbout,
            )
            TextButton(
                text = "打开示例编辑器",
                onClick = onOpenSample,
            )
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





























