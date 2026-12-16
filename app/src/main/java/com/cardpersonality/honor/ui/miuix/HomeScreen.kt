package com.cardpersonality.honor.ui.miuix
import com.cardpersonality.honor.ui.CardFaceRowThumbnail
import com.cardpersonality.honor.ui.TypeDefaultThumbnail
import com.cardpersonality.honor.ui.CardTypeUi
import com.cardpersonality.honor.ui.EditorTarget
import com.cardpersonality.honor.ui.HomeSnapshot
import com.cardpersonality.honor.ui.rememberHomeDataController
import com.cardpersonality.honor.ui.formatTime
import com.cardpersonality.honor.ui.isPlaceholderCard

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.FaceImageLoader
import com.cardpersonality.honor.R
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Home: cards reported by the hook (grouped by family) + per-type default entries. */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun HomeScreen(
    ctx: Context,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenAbout: () -> Unit = {},
    initialSnapshot: HomeSnapshot? = null,
    onSnapshot: (HomeSnapshot) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    /** Pause automatic refresh/thumbnail work while a navigation transition runs. */
    allowAutoRefresh: Boolean = true,
    bottomContentPadding: Dp = 0.dp,
) {
    val controller = rememberHomeDataController(
        ctx = ctx,
        initialSnapshot = initialSnapshot,
        onSnapshot = onSnapshot,
        allowAutoRefresh = allowAutoRefresh,
    )
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearanceState.current

    val cards = controller.cards
    val reloadKey = controller.reloadKey
    val reportUpdatedAt = controller.reportUpdatedAt
    val loading = controller.loading
    val showPullIndicator = controller.showPullIndicator
    val moduleConnected = controller.moduleConnected
    val facesReadable = controller.facesReadable
    val oppoEngineStatus = controller.oppoEngineStatus
    val exportingDiagnostics = controller.exportingDiagnostics
    val walletPackagesText = controller.walletPackagesText
    val activeWalletPackage = controller.activeWalletPackage
    val activeWalletLabel = controller.activeWalletLabel
    val activeWalletVersionName = controller.activeWalletVersionName
    val customCardCount = controller.customCardCount
    val oppoDetected = controller.oppoDetected
    val xiaomiDetected = controller.xiaomiDetected
    val oppoNotInjected = controller.oppoNotInjected

    fun triggerRefresh(fromPull: Boolean = false) = controller.triggerRefresh(fromPull)
    fun openLsposed() = controller.openLsposed()
    fun exportDiagnosticsNow() {
        scope.launch { controller.exportDiagnosticsNow() }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val glassEnabled = appearance.miuixGlassEnabled && shaderSupported
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val contentUnderTopBar by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }

    // Reconcile fresh ScrollBehavior against an already-scrolled LazyListState (e.g. returning
    // to Home after switching UI style from Theme Settings) so the large title stays collapsed
    // and top-bar progressive blur remains active.
    LaunchedEffect(listState, scrollBehavior) {
        snapshotFlow {
            Triple(
                scrollBehavior.state.heightOffsetLimit,
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        }.collect { (limit, firstIdx, firstOff) ->
            if (limit < -1f && !listState.isScrollInProgress) {
                val isScrolled = firstIdx > 0 || firstOff > 0
                if (isScrolled && scrollBehavior.state.heightOffset > limit + 1f) {
                    scrollBehavior.state.heightOffset = limit
                    val contentEst = (kotlin.math.abs(limit) + firstOff).coerceAtLeast(1f)
                    if (scrollBehavior.state.contentOffset > -1f) {
                        scrollBehavior.state.contentOffset = -contentEst
                    }
                }
            }
        }
    }

    val baseTextStyles = MiuixTheme.textStyles
    val homeTopBarTextStyles = remember(baseTextStyles) {
        baseTextStyles.copy(title1 = baseTextStyles.title1.copy(fontSize = 38.sp))
    }

    Scaffold(
        topBar = {
            MiuixTheme(
                colors = MiuixTheme.colorScheme,
                textStyles = homeTopBarTextStyles,
            ) {
                MiuixAdaptiveTopAppBar(
                    title = stringResource(R.string.app_name),
                    largeTitle = stringResource(R.string.app_name),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    blurEnabled = blurEnabled,
                    glassEnabled = glassEnabled,
                    isContentScrolled = contentUnderTopBar,
                )
            }
        },
    ) { innerPadding ->
        val listContentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 4.dp,
            bottom = bottomContentPadding + 28.dp,
        )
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
                refreshTexts = listOf("下拉刷新", "松开刷新", "正在刷新…", "刷新成功"),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic(),
                    contentPadding = listContentPadding,
                ) {
                    item(key = "status_card") {
                        StatusCard(
                            moduleConnected = moduleConnected,
                            reportUpdatedAt = reportUpdatedAt,
                            cardCount = cards.size,
                            hostName = activeWalletLabel,
                            hostVersion = activeWalletVersionName,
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
                        val grouped = cards.groupBy { it.type }
                        val orderedTypes = CardTypes.ALL + grouped.keys.filter { it !in CardTypes.ALL }
                        orderedTypes.forEach { type ->
                            val list = grouped[type].orEmpty()
                            if (list.isNotEmpty()) {
                                item(key = "type_header_$type") {
                                    SmallTitle("${CardTypes.displayName(type)} · ${list.size}")
                                }
                                item(key = "type_group_$type") {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        cornerRadius = 16.dp,
                                        insideMargin = PaddingValues(0.dp),
                                    ) {
                                        list.forEach { card ->
                                            DetectedCardRow(
                                                ctx = ctx,
                                                card = card,
                                                cfg = controller.configFor(card),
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
                        SmallTitle("按卡类型设置（未单独设置时生效）")
                    }
                    item(key = "type_default_group") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            CardTypes.ALL.forEach { type ->
                                TypeDefaultRow(
                                    ctx = ctx,
                                    type = type,
                                    cfg = controller.typeDefaultConfig(type),
                                    refreshToken = reloadKey,
                                    walletPackage = activeWalletPackage,
                                    onOpenEditor = onOpenEditor,
                                )
                            }
                        }
                    }
                }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                trackPadding = listContentPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}

@Composable
private fun StatusCard(
    moduleConnected: Boolean?,
    reportUpdatedAt: Long,
    cardCount: Int,
    hostName: String,
    hostVersion: String?,
) {
    val isDynamic = MiuixTheme.isDynamicColor
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val hookReported = reportUpdatedAt > 0L
    when {
        // 无法与 Xposed 模块通信 / 模块未激活。
        moduleConnected != true -> {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                cornerRadius = 16.dp,
            ) {
                BasicComponent(
                    title = "未激活",
                    summary = if (moduleConnected == null) {
                        "正在检查模块状态…"
                    } else {
                        "无法与 Xposed 模块通信，请确认模块已启用并勾选作用域"
                    },
                    startAction = {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Error1,
                            contentDescription = "未激活",
                            tint = MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(end = 10.dp).size(24.dp),
                        )
                    },
                )
            }
        }

        // 配置服务可连通，但尚未收到 Hook 上报。
        !hookReported -> {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                cornerRadius = 16.dp,
                colors = if (isDynamic) {
                    CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        contentColor = MiuixTheme.colorScheme.onErrorContainer,
                    )
                } else {
                    CardDefaults.defaultColors()
                },
            ) {
                BasicComponent(
                    title = "模块通信异常",
                    titleColor = if (isDynamic) BasicComponentDefaults.titleColor(MiuixTheme.colorScheme.onErrorContainer)
                    else BasicComponentDefaults.titleColor(),
                    summary = "模块已连接，但尚未收到 Hook 上报，请打开钱包卡包页后下拉刷新",
                    summaryColor = if (isDynamic) BasicComponentDefaults.summaryColor(MiuixTheme.colorScheme.onErrorContainer)
                    else BasicComponentDefaults.summaryColor(),
                    startAction = {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Error1,
                            contentDescription = "模块通信异常",
                            tint = if (isDynamic) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(end = 10.dp).size(24.dp),
                        )
                    },
                )
            }
        }

        // 模块已激活且 Hook 正常上报。
        else -> {
            val colorScheme = MiuixTheme.colorScheme
            val contentColor = if (isDynamic) {
                colorScheme.onSecondaryContainerVariant
            } else {
                colorScheme.onSurfaceContainer
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(
                        color = when {
                            isDynamic -> colorScheme.secondaryContainerVariant
                            isDark -> Color(0xFF1A3825)
                            else -> Color(0xFFDFFAE4)
                        },
                        contentColor = contentColor,
                    ),
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .offset(27.dp, 31.dp),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            StatusCheckBadge(
                                tint = if (isDynamic) colorScheme.primary.copy(alpha = 0.8f)
                                else Color(0xFF36D167),
                                modifier = Modifier.size(110.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp, 10.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = if (cardCount > 0) "识别到 $cardCount 张卡片" else "尚未识别到卡片",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp, 14.dp),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            Column {
                                Text(
                                    text = "已激活",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = if (hostVersion.isNullOrBlank()) hostName else "$hostName $hostVersion",
                                    fontSize = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCheckBadge(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        val radius = (size.minDimension - stroke) / 2f
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        val w = size.width
        val h = size.height
        val check = Path().apply {
            moveTo(w * 0.29f, h * 0.51f)
            lineTo(w * 0.43f, h * 0.655f)
            lineTo(w * 0.72f, h * 0.355f)
        }
        drawPath(
            path = check,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun DetectedCardRow(
    ctx: Context,
    card: CardInfo,
    cfg: CardFaceConfig,
    refreshToken: Int,
    walletPackage: String?,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val cardWallet = card.walletPackage.takeIf { it.isNotBlank() } ?: walletPackage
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
    cfg: CardFaceConfig,
    refreshToken: Int,
    walletPackage: String?,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val key = remember(type) { CardKey.typeDefault(type) }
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
        TypeDefaultThumbnail(ctx, type, cfg, refreshToken, walletPackage = walletPackage)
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
                text = if (cfg.hasCustomFace) "已设置默认卡面" else "未设置",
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
    onOpenLsposed: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSample: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        cornerRadius = 16.dp,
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

