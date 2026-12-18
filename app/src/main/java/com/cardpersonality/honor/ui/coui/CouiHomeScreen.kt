package com.cardpersonality.honor.ui.coui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.R
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.ui.CardFaceRowThumbnail
import com.cardpersonality.honor.ui.CardTypeUi
import com.cardpersonality.honor.ui.EditorTarget
import com.cardpersonality.honor.ui.HomeSnapshot
import com.cardpersonality.honor.ui.TypeDefaultThumbnail
import com.cardpersonality.honor.ui.balance.balanceDisplayText
import com.cardpersonality.honor.ui.rememberHomeDataController
import com.cardpersonality.honor.ui.util.rememberXposedService
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Footer as CouiFooter
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.layout.Item as CouiItem
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.CouiTopAppBarScrollBehavior
import com.itos.coui.topappbar.LargeTopAppBar
import kotlinx.coroutines.launch

/** COUI-Kit Home screen: cards reported by hook (grouped by family) + per-type defaults. */
@Composable
fun CouiHomeScreen(
    ctx: Context,
    onOpenEditor: (EditorTarget) -> Unit,
    initialSnapshot: HomeSnapshot? = null,
    onSnapshot: (HomeSnapshot) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: CouiTopAppBarScrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(listState),
    allowAutoRefresh: Boolean = true,
    bottomContentPadding: Dp = 0.dp,
) {
    val controller = rememberHomeDataController(
        ctx = ctx,
        initialSnapshot = initialSnapshot,
        onSnapshot = onSnapshot,
        allowAutoRefresh = allowAutoRefresh,
        minPullRefreshDelayMs = 380L,
    )
    val scope = rememberCoroutineScope()

    val cards = controller.cards
    val reloadKey = controller.reloadKey
    val reportUpdatedAt = controller.reportUpdatedAt
    val showPullIndicator = controller.showPullIndicator
    val moduleActivated = rememberXposedService() != null
    val facesReadable = controller.facesReadable
    val exportingDiagnostics = controller.exportingDiagnostics
    val walletPackagesText = controller.walletPackagesText
    val activeWalletPackage = controller.activeWalletPackage
    val customCardCount = controller.customCardCount
    val oppoDetected = controller.oppoDetected
    val xiaomiDetected = controller.xiaomiDetected

    fun triggerRefresh(fromPull: Boolean = false) = controller.triggerRefresh(fromPull)
    fun exportDiagnosticsNow() {
        scope.launch { controller.exportDiagnosticsNow() }
    }

    val pageColors = CouiPageDefaults.themeColors()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val appTitle = stringResource(R.string.app_name)

    // Reconcile fresh COUI ScrollBehavior against an already-scrolled LazyListState (e.g. after
    // switching UI style from Theme Settings) so LargeTopAppBar collapses immediately.
    LaunchedEffect(listState, scrollBehavior) {
        snapshotFlow {
            Pair(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }.collect { (firstIdx, firstOff) ->
            if ((firstIdx > 0 || firstOff > 0) && !listState.isScrollInProgress) {
                var attempts = 0
                while (scrollBehavior.state.collapsedFraction < 0.99f && attempts < 6) {
                    withFrameNanos {}
                    if (listState.isScrollInProgress) break
                    scrollBehavior.nestedScrollConnection.onPreScroll(
                        available = Offset(0f, -10000f),
                        source = NestedScrollSource.UserInput,
                    )
                    scrollBehavior.nestedScrollConnection.onPostScroll(
                        consumed = Offset.Zero,
                        available = Offset(0f, -200f),
                        source = NestedScrollSource.UserInput,
                    )
                    attempts++
                }
            }
        }
    }

    CouiScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    BasicText(
                        text = appTitle,
                        style = LocalCouiTextStyle.current,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val rawPadding = remember(scrollBehavior.state, innerPadding, density) {
            scrollBehavior.state.contentPadding(innerPadding, density)
        }
        val listPadding = PaddingValues(
            start = rawPadding.calculateStartPadding(layoutDirection),
            top = rawPadding.calculateTopPadding(),
            end = rawPadding.calculateEndPadding(layoutDirection),
            bottom = maxOf(rawPadding.calculateBottomPadding(), bottomContentPadding) + 20.dp,
        )
        CouiPullToRefreshBox(
            isRefreshing = showPullIndicator,
            onRefresh = { triggerRefresh(fromPull = true) },
            topIndicatorOffset = rawPadding.calculateTopPadding(),
            canPull = {
                !listState.canScrollBackward && scrollBehavior.state.collapsedFraction <= 0.01f
            },
        ) {
            LazyColumn(
                state = listState,
                overscrollEffect = rememberCouiOverscrollEffect(),
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(innerPadding),
                contentPadding = listPadding,
            ) {
            item(key = "status_card") {
                CouiStatusCard(
                    moduleActivated = moduleActivated,
                    reportUpdatedAt = reportUpdatedAt,
                    cardCount = cards.size,
                    customCardCount = customCardCount,
                    facesReadable = facesReadable,
                    walletPackagesText = walletPackagesText,
                    versionName = BuildConfig.VERSION_NAME,
                )
            }

            if (cards.isEmpty()) {
                item(key = "empty_state") {
                    CouiEmptyState(
                        exportingDiagnostics = exportingDiagnostics,
                        walletPackagesText = walletPackagesText,
                        oppoDetected = oppoDetected,
                        xiaomiDetected = xiaomiDetected,
                        onExportDiagnostics = { exportDiagnosticsNow() },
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
                        item(key = "type_group_$type") {
                            val isMulti = list.size > 1
                            CouiGroup(
                                title = "${CardTypes.displayName(type)}  ${list.size}",
                            ) {
                                list.forEachIndexed { index, card ->
                                    if (index > 0) {
                                        CouiDivider(startIndent = 134.dp)
                                    }
                                    CouiDetectedCardRow(
                                        ctx = ctx,
                                        card = card,
                                        cfg = controller.configFor(card),
                                        refreshToken = reloadKey,
                                        walletPackage = activeWalletPackage,
                                        isFirst = index == 0,
                                        isLast = index == list.lastIndex,
                                        isMultiItem = isMulti,
                                        onOpenEditor = onOpenEditor,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "type_default_group") {
                val allTypes = CardTypes.ALL
                val isMulti = allTypes.size > 1
                CouiGroup(title = "按卡类型设置（未单独设置时生效）") {
                    allTypes.forEachIndexed { index, type ->
                        if (index > 0) {
                            CouiDivider(startIndent = 134.dp)
                        }
                        CouiTypeDefaultRow(
                            ctx = ctx,
                            type = type,
                            cfg = controller.typeDefaultConfig(type),
                            refreshToken = reloadKey,
                            walletPackage = activeWalletPackage,
                            isFirst = index == 0,
                            isLast = index == allTypes.lastIndex,
                            isMultiItem = isMulti,
                            onOpenEditor = onOpenEditor,
                        )
                    }
                }
            }

                }
            }
        }
}

@Composable
private fun CouiStatusCard(
    moduleActivated: Boolean,
    reportUpdatedAt: Long,
    cardCount: Int,
    customCardCount: Int,
    facesReadable: Boolean,
    walletPackagesText: String,
    versionName: String,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val scheme = CouiTheme.colorScheme
    val isDark = CouiTheme.isDark
    val hookReported = reportUpdatedAt > 0L
    val accent = when {
        !moduleActivated || cardCount == 0 -> if (isDark) CouiColor.Night.RED else CouiColor.Day.RED
        facesReadable -> if (isDark) CouiColor.Night.GREEN else CouiColor.Day.GREEN
        else -> if (isDark) CouiColor.Night.ORANGE else CouiColor.Day.ORANGE
    }
    val title = when {
        !moduleActivated -> "未激活"
        !hookReported -> "模块通信异常"
        cardCount > 0 -> "模块通信正常"
        else -> "模块已激活，未识别到卡片"
    }

    CouiGroup {
        CouiItem(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            icon = {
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
            },
            title = {
                CouiText(text = title, kind = CouiTextKind.ItemTitle)
            },
            summary = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!moduleActivated) {
                        CouiText(
                            text = "未连接 LSPosed 服务，请在 LSPosed 中启用本模块并勾选钱包作用域",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (walletPackagesText.isNotEmpty()) {
                        CouiText(
                            text = walletPackagesText,
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (cardCount > 0) {
                        CouiText(
                            text = "已识别 $cardCount 张卡片 · $customCardCount 张已自定义",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    }
                }
            },
            trailing = {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(CouiShape(8.dp))
                        .background(scheme.accent.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    CouiText(
                        text = "v$versionName",
                        kind = CouiTextKind.GroupTitle,
                        color = scheme.accentOnSurface,
                    )
                }
            },
        )

    }
}

@Composable
private fun CouiDetectedCardRow(
    ctx: Context,
    card: CardInfo,
    cfg: CardFaceConfig,
    refreshToken: Int,
    walletPackage: String?,
    isFirst: Boolean,
    isLast: Boolean,
    isMultiItem: Boolean,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val scheme = CouiTheme.colorScheme
    val cardWallet = card.walletPackage.takeIf { it.isNotBlank() } ?: walletPackage
    val displayName = card.name.ifBlank { CardTypes.displayName(card.type) }
    val (sizeMod, contentPad) = couiItemPadding(isFirst, isLast, isMultiItem)
    val typeLabel = CardTypes.displayName(card.type)
    val subText = card.balanceDisplayText() ?: typeLabel
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(sizeMod)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = true, list = true)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
            ) {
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
            .padding(
                start = 14.dp,
                top = contentPad.calculateTopPadding() + 2.dp,
                end = 14.dp,
                bottom = contentPad.calculateBottomPadding() + 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardFaceRowThumbnail(
            ctx = ctx,
            card = card,
            cfg = cfg,
            refreshToken = refreshToken,
            borderColor = scheme.outlineVariant,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CouiText(
                    text = displayName,
                    kind = CouiTextKind.ItemTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (cfg.hasCustomFace) {
                    Spacer(Modifier.width(8.dp))
                    CouiCustomBadge(accent = scheme.accentOnSurface)
                }
            }
            Spacer(Modifier.height(3.dp))
            CouiText(
                text = subText,
                kind = CouiTextKind.ItemSummary,
                color = pageColors.summary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        CouiIcon(
            modifier = Modifier.size(16.dp),
            imageVector = CouiIcons.Filled.Next,
            contentDescription = null,
            tint = pageColors.summary,
        )
    }
}

@Composable
private fun CouiTypeDefaultRow(
    ctx: Context,
    type: String,
    cfg: CardFaceConfig,
    refreshToken: Int,
    walletPackage: String?,
    isFirst: Boolean,
    isLast: Boolean,
    isMultiItem: Boolean,
    onOpenEditor: (EditorTarget) -> Unit,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val scheme = CouiTheme.colorScheme
    val key = remember(type) { CardKey.typeDefault(type) }
    val displayName = CardTypes.displayName(type)
    val (sizeMod, contentPad) = couiItemPadding(isFirst, isLast, isMultiItem)
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(sizeMod)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = true, list = true)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
            ) {
                onOpenEditor(
                    EditorTarget(
                        key = key,
                        title = "$displayName",
                        subtitle = "默认卡面",
                        walletPackage = walletPackage,
                    ),
                )
            }
            .padding(
                start = 14.dp,
                top = contentPad.calculateTopPadding() + 2.dp,
                end = 14.dp,
                bottom = contentPad.calculateBottomPadding() + 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeDefaultThumbnail(
            ctx = ctx,
            type = type,
            cfg = cfg,
            refreshToken = refreshToken,
            walletPackage = walletPackage,
            placeholderBg = scheme.onSurface.copy(alpha = 0.08f),
            borderColor = scheme.outlineVariant,
            iconTint = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CouiText(
                    text = displayName,
                    kind = CouiTextKind.ItemTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (cfg.hasCustomFace) {
                    Spacer(Modifier.width(8.dp))
                    CouiCustomBadge(accent = scheme.accentOnSurface)
                }
            }
            Spacer(Modifier.height(2.dp))
            CouiText(
                text = if (cfg.hasCustomFace) "已设置默认卡面" else "未设置",
                kind = CouiTextKind.ItemSummary,
                color = pageColors.summary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        CouiIcon(
            modifier = Modifier.size(16.dp),
            imageVector = CouiIcons.Filled.Next,
            contentDescription = null,
            tint = pageColors.summary,
        )
    }
}

@Composable
private fun CouiCustomBadge(accent: Color) {
    Box(
        modifier = Modifier
            .clip(CouiShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        CouiText(
            text = "已自定义",
            kind = CouiTextKind.GroupTitle,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun CouiEmptyState(
    exportingDiagnostics: Boolean,
    walletPackagesText: String,
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    onExportDiagnostics: () -> Unit,
    onOpenSample: () -> Unit,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val scheme = CouiTheme.colorScheme
    CouiGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CouiShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                CouiIcon(
                    modifier = Modifier.size(32.dp),
                    imageVector = CouiIcons.Filled.Wallet,
                    contentDescription = null,
                    tint = scheme.accentOnSurface,
                )
            }
            CouiText(text = "尚未识别到卡片", kind = CouiTextKind.SheetTitle)
            CouiText(
                text = when {
                    oppoDetected ->
                        "请打开“钱包”的“卡包”页后返回本页刷新"
                    xiaomiDetected ->
                        "请打开“小米智能卡”后返回本页刷新"
                    else ->
                        "请打开“荣耀钱包”后返回本页刷新"
                },
                kind = CouiTextKind.ItemSummary,
                color = pageColors.summary,
            )
            if (walletPackagesText.contains("未检测到")) {
                CouiText(
                    text = "请安装对应的钱包应用，若已安装仍显示未检测到，请确认其是否在已支持列表中。",
                    kind = CouiTextKind.ItemSummary,
                    color = pageColors.summary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CouiButton(
                    onClick = { if (!exportingDiagnostics) onExportDiagnostics() },
                    enabled = !exportingDiagnostics,
                    modifier = Modifier.weight(1f),
                    style = CouiButtonStyle.Primary,
                ) {
                    CouiText(
                        text = if (exportingDiagnostics) "正在生成…" else "导出诊断报告",
                        kind = CouiTextKind.Button,
                    )
                }
                CouiButton(
                    onClick = onOpenSample,
                    modifier = Modifier.weight(1f),
                    style = CouiButtonStyle.Secondary,
                ) {
                    CouiText(text = "示例编辑器", kind = CouiTextKind.Button)
                }
            }
        }
    }
}
