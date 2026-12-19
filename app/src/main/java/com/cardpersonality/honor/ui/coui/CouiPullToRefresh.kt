package com.cardpersonality.honor.ui.coui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.util.Haptics
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
