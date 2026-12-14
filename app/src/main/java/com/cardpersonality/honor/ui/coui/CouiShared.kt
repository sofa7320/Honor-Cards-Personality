package com.cardpersonality.honor.ui.coui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Item
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBarButton

/**
 * Icon action button for COUI top app bars / toolbars.
 * Uses native floating [TopAppBarButton] on API 34+, falling back cleanly on API 31-33.
 */
@Composable
fun CouiTopBarIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(
            modifier = modifier,
            onClick = onClick,
            enabled = enabled,
        ) {
            CouiIcon(
                modifier = Modifier.size(22.dp),
                imageVector = icon,
                contentDescription = contentDescription,
            )
        }
    } else {
        val interaction = remember { MutableInteractionSource() }
        val tint = if (enabled) CouiTheme.contentColor else CouiTheme.contentColor.copy(alpha = 0.32f)
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape)
                .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            CouiIcon(
                modifier = Modifier.size(22.dp),
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}

/** Standard multi-item top/bottom padding rule required by COUI-Kit `Group` guidelines. */
@Composable
internal fun couiItemPadding(
    isFirst: Boolean,
    isLast: Boolean,
    isMultiItem: Boolean,
): Pair<Modifier, PaddingValues> {
    val edge = 2.dp
    val topExtra = if (isMultiItem && isFirst) edge else 0.dp
    val bottomExtra = if (isMultiItem && isLast) edge else 0.dp
    val minHeight = CouiPageDefaults.rowMinHeight + (if (isMultiItem && (isFirst || isLast)) edge else 0.dp)
    return Modifier.defaultMinSize(minHeight = minHeight) to PaddingValues(
        start = CouiPageDefaults.rowPadding,
        top = CouiPageDefaults.contentPadding + topExtra,
        end = CouiPageDefaults.rowPadding,
        bottom = CouiPageDefaults.contentPadding + bottomExtra,
    )
}

/**
 * Idiomatic COUI settings switch row: whole-row click + haptics + draggable Switch sharing a single
 * [MutableInteractionSource], with `Item.onClick` omitted to prevent duplicate feedback.
 */
@Composable
fun CouiSettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
) {
    val colors = CouiPageDefaults.themeColors()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)
    Item(
        modifier = modifier
            .then(sizeMod)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled, list = true)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
            ) { target ->
                view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                onCheckedChange(target)
            },
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            Spacer(Modifier.width(12.dp))
            CouiSwitch(
                checked = checked,
                onCheckedChange = null,
                onDragCheckedChange = onCheckedChange,
                interactionSource = interaction,
                enabled = enabled,
            )
        },
    )
}

/**
 * Idiomatic COUI settings dropdown row with [Menu] anchored strictly to the trailing popup area
 * (never jumping to arbitrary row tap coordinates), hover-lock highlighting while expanded,
 * and permanently mounted [Menu] for exit motion.
 */
@Composable
fun <T> CouiSettingsMenuRow(
    title: String,
    selectedLabel: String,
    items: List<CouiMenuItem<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
) {
    val colors = CouiPageDefaults.themeColors()
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)

    Item(
        modifier = modifier
            .then(sizeMod)
            .couiButtonFeedback(
                dark = CouiTheme.isDark,
                interactionSource = interaction,
                enabled = enabled,
                list = true,
                hoverLocked = expanded,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                expanded = true
            },
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedLabel.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        CouiText(
                            text = selectedLabel,
                            kind = CouiTextKind.ItemValue,
                            color = if (enabled) colors.summary else colors.disabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    CouiIcon(
                        modifier = Modifier.size(16.dp),
                        imageVector = CouiIcons.Outlined.Popup,
                        contentDescription = null,
                        tint = if (enabled) colors.summary else colors.disabled,
                    )
                }
                Menu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    items = items,
                    onItemClick = { item ->
                        expanded = false
                        onSelect(item.value)
                    },
                    offset = DpOffset(0.dp, 6.dp),
                )
            }
        },
    )
}

/** Idiomatic COUI navigation / action row inside a [com.itos.coui.layout.Group]. */
@Composable
fun CouiSettingsArrowRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    valueText: String? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = true,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = CouiPageDefaults.themeColors()
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)
    Item(
        modifier = modifier.then(sizeMod),
        icon = icon,
        onClick = onClick,
        enabled = enabled,
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            if (trailing != null) {
                trailing()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!valueText.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        CouiText(
                            text = valueText,
                            kind = CouiTextKind.ItemValue,
                            color = if (enabled) colors.summary else colors.disabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (showArrow && onClick != null) {
                        Spacer(Modifier.width(6.dp))
                        CouiIcon(
                            modifier = Modifier.size(16.dp),
                            imageVector = CouiIcons.Filled.Next,
                            contentDescription = null,
                            tint = if (enabled) colors.summary else colors.disabled,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Permanently mounted COUI [BottomSheet] wrapper synced with an immutable [show] boolean so callers
 * share one state model across Miuix and COUI while preserving COUI's exit transition.
 */
@Composable
fun CouiMaterialBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollableContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visibleState = remember { mutableStateOf(show) }
    LaunchedEffect(show) {
        if (visibleState.value != show) {
            visibleState.value = show
        }
    }
    LaunchedEffect(visibleState.value) {
        if (!visibleState.value && show) {
            onDismissRequest()
        }
    }
    BottomSheet(
        modifier = modifier,
        visible = visibleState,
        onDismissRequest = {
            visibleState.value = false
            onDismissRequest()
        },
        scrollableContent = scrollableContent,
        titleContent = title?.let { t ->
            {
                CouiText(
                    text = t,
                    kind = CouiTextKind.SheetTitle,
                )
            }
        },
        content = content,
    )
}

/** Permanently mounted COUI custom-body [Dialog] wrapper with API 33+ window blur material. */
@Composable
fun CouiMaterialDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    actionRows: List<List<CouiDialogAction>>,
    modifier: Modifier = Modifier,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val windowBackdrop = rememberCouiWindowBackdrop()
    val material = if (CouiDialogDefaults.isMaterialSupported() && windowBackdrop != null) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else {
        null
    }
    Dialog(
        modifier = modifier,
        visible = show,
        onDismissRequest = onDismissRequest,
        actionRows = actionRows,
        title = title.ifBlank { null },
        message = summary?.ifBlank { null },
        placement = CouiDialogPlacement.Bottom,
        material = material,
        backdrop = windowBackdrop,
        content = {
            if (content != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CouiDialogDefaults.contentPadding)
                        .padding(bottom = 18.dp),
                    content = content,
                )
            }
        },
    )
}

/**
 * COUI pull-to-refresh container placed inside [com.itos.coui.layout.Scaffold] above [LazyColumn].
 * Intercepts downward [NestedScrollSource.UserInput] drags before [CouiOverscrollEffect] when
 * [canPull] is true (list at top & LargeTopAppBar expanded), while leaving bottom overscroll
 * and top fling rebound untouched.
 */
@Composable
fun CouiPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    topIndicatorOffset: Dp,
    canPull: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val thresholdPx = with(density) { 74.dp.toPx() }
    val refreshingHeightPx = with(density) { 62.dp.toPx() }
    val maxPullPx = with(density) { 114.dp.toPx() }

    val latestRefreshing by rememberUpdatedState(isRefreshing)
    val latestCanPull by rememberUpdatedState(canPull)
    val latestOnRefresh by rememberUpdatedState(onRefresh)

    val offsetAnim = remember { Animatable(0f) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var hapticFired by remember { mutableStateOf(false) }
    var justCompleted by remember { mutableStateOf(false) }
    var wasRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            wasRefreshing = true
            justCompleted = false
            rawPullPx = refreshingHeightPx / 0.52f
            offsetAnim.animateTo(refreshingHeightPx, tween(180))
        } else {
            if (wasRefreshing) {
                wasRefreshing = false
                justCompleted = true
                delay(280)
                justCompleted = false
            }
            rawPullPx = 0f
            hapticFired = false
            offsetAnim.animateTo(0f, tween(220))
        }
    }

    val nestedConnection = remember(thresholdPx, refreshingHeightPx, maxPullPx) {
        object : NestedScrollConnection {
            private fun damped(raw: Float): Float {
                if (raw <= 0f) return 0f
                return (raw * 0.52f).coerceAtMost(maxPullPx)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || latestRefreshing) return Offset.Zero
                val dy = available.y
                if (dy < 0f && rawPullPx > 0f) {
                    val prevDamped = damped(rawPullPx)
                    rawPullPx = (rawPullPx + dy).coerceAtLeast(0f)
                    val nextDamped = damped(rawPullPx)
                    if (nextDamped < thresholdPx) hapticFired = false
                    scope.launch { offsetAnim.snapTo(nextDamped) }
                    val consumed = (prevDamped - nextDamped).coerceAtMost(-dy)
                    return Offset(0f, -consumed.coerceAtLeast(0f))
                }
                if (dy > 0f && (rawPullPx > 0f || latestCanPull())) {
                    rawPullPx = (rawPullPx + dy).coerceAtMost(maxPullPx / 0.52f)
                    val nextDamped = damped(rawPullPx)
                    if (!hapticFired && nextDamped >= thresholdPx) {
                        hapticFired = true
                        Haptics.tick(ctx)
                    }
                    scope.launch { offsetAnim.snapTo(nextDamped) }
                    return Offset(0f, dy)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (latestRefreshing) return Velocity.Zero
                val currentDamped = damped(rawPullPx)
                if (currentDamped <= 0.5f) {
                    rawPullPx = 0f
                    hapticFired = false
                    return Velocity.Zero
                }
                if (currentDamped >= thresholdPx) {
                    offsetAnim.animateTo(refreshingHeightPx, tween(160))
                    latestOnRefresh()
                } else {
                    rawPullPx = 0f
                    hapticFired = false
                    offsetAnim.animateTo(0f, tween(220))
                }
                return available
            }
        }
    }

    val offsetPx = offsetAnim.value
    val progress = (offsetPx / thresholdPx).coerceIn(0f, 1f)
    val scheme = CouiTheme.colorScheme
    val pageColors = CouiPageDefaults.themeColors()
    val infiniteTransition = rememberInfiniteTransition(label = "couiPullSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "couiPullSpinAngle",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(nestedConnection),
    ) {
        if (offsetPx > 1f || isRefreshing || justCompleted) {
            val statusText = when {
                isRefreshing -> "正在刷新…"
                justCompleted -> "刷新完成"
                progress >= 1f -> "松开刷新"
                else -> "下拉刷新"
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topIndicatorOffset + 16.dp, bottom = 6.dp)
                    .alpha((progress * 1.15f).coerceIn(0f, 1f)),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val stroke = 2.2.dp.toPx()
                    val inset = stroke / 2f + 1.dp.toPx()
                    val arcSize = Size(
                        width = (size.width - inset * 2f).coerceAtLeast(1f),
                        height = (size.height - inset * 2f).coerceAtLeast(1f),
                    )
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = scheme.onSurfaceVariant.copy(alpha = 0.18f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    if (isRefreshing) {
                        drawArc(
                            color = scheme.accentOnSurface,
                            startAngle = spinAngle - 90f,
                            sweepAngle = 250f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    } else {
                        drawArc(
                            color = scheme.accentOnSurface,
                            startAngle = -90f,
                            sweepAngle = if (justCompleted) 360f else (progress * 300f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                CouiText(
                    text = statusText,
                    kind = CouiTextKind.GroupTitle,
                    color = pageColors.summary,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, offsetPx.roundToInt()) },
        ) {
            content()
        }
    }
}
