package com.cardpersonality.honor.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.cardpersonality.honor.ui.util.Haptics
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.min

/**
 * In-app predictive-back edge gesture host using [DirectNavigationEventInput] + localized
 * [systemGestureExclusion] thumb zones.
 *
 * Ensures Miuix's predictive-back gesture animation & pop behavior work consistently whenever the
 * app's "预测式返回手势" switch is enabled — regardless of whether the OS has system-level
 * predictive back animations enabled.
 */
@Composable
fun PredictiveBackEdgeHost(
    enabled: Boolean,
    zoneTopFraction: Float = 0.40f,
    isDirtyIntercept: Boolean = false,
    onDirtyIntercept: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val dispatcherOwner = LocalNavigationEventDispatcherOwner.current
    val dispatcher = dispatcherOwner?.navigationEventDispatcher
    val directInput = remember { DirectNavigationEventInput() }

    val latestDirty by rememberUpdatedState(isDirtyIntercept)
    val latestOnDirty by rememberUpdatedState(onDirtyIntercept)

    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    var activeEdge by remember { mutableIntStateOf(NavigationEvent.EDGE_NONE) }
    var activeProgress by remember { mutableFloatStateOf(0f) }
    var activeTouchY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(dispatcher, enabled) {
        if (!enabled || dispatcher == null) {
            onDispose { }
        } else {
            dispatcher.addInput(directInput)
            onDispose {
                if (activeEdge != NavigationEvent.EDGE_NONE) {
                    runCatching { directInput.backCancelled() }
                    activeEdge = NavigationEvent.EDGE_NONE
                    activeProgress = 0f
                }
                runCatching { dispatcher.removeInput(directInput) }
            }
        }
    }

    val edgeHitPx = with(density) { 30.dp.toPx() }
    val exclusionBandMaxHeightPx = with(density) { 196.dp.toPx() }
    val exclusionBandWidthPx = with(density) { 28.dp.toPx() }

    val exclusionModifier = if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Modifier.systemGestureExclusion { coords: androidx.compose.ui.layout.LayoutCoordinates ->
            val w = coords.size.width.toFloat()
            val h = coords.size.height.toFloat()
            if (w <= 0f || h <= 0f) {
                androidx.compose.ui.geometry.Rect.Zero
            } else {
                val bandTop = h * zoneTopFraction
                val bandBottom = min(h, bandTop + exclusionBandMaxHeightPx)
                androidx.compose.ui.geometry.Rect(0f, bandTop, exclusionBandWidthPx, bandBottom)
            }
        }.systemGestureExclusion { coords: androidx.compose.ui.layout.LayoutCoordinates ->
            val w = coords.size.width.toFloat()
            val h = coords.size.height.toFloat()
            if (w <= 0f || h <= 0f) {
                androidx.compose.ui.geometry.Rect.Zero
            } else {
                val bandTop = h * zoneTopFraction
                val bandBottom = min(h, bandTop + exclusionBandMaxHeightPx)
                androidx.compose.ui.geometry.Rect(
                    (w - exclusionBandWidthPx).coerceAtLeast(0f),
                    bandTop,
                    w,
                    bandBottom,
                )
            }
        }
    } else {
        Modifier
    }

    val gestureModifier = if (enabled && dispatcher != null) {
        Modifier.pointerInput(enabled, dispatcher, zoneTopFraction) {
            val touchSlop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                while (true) {
                    val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                    val down = downEvent.changes.firstOrNull { it.pressed && !it.previousPressed }
                        ?: continue
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w <= 0f || h <= 0f) continue

                    val zoneTop = h * zoneTopFraction
                    if (down.position.y < zoneTop) continue

                    val isLeft = down.position.x <= edgeHitPx
                    val isRight = down.position.x >= w - edgeHitPx
                    if (!isLeft && !isRight) continue

                    val pointerId = down.id
                    val startPos = down.position
                    val swipeEdge = if (isLeft) NavigationEvent.EDGE_LEFT else NavigationEvent.EDGE_RIGHT
                    var started = false
                    var cancelled = false
                    var thresholdCrossed = false
                    var lastProgress = 0f
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, startPos)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            break
                        }
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y

                        if (!started) {
                            val dist = hypotDist(dx, dy)
                            if (dist > touchSlop) {
                                val inward = if (isLeft) dx > 0f else dx < 0f
                                if (inward && abs(dx) > abs(dy) * 1.15f) {
                                    if (latestDirty) {
                                        change.consume()
                                        cancelled = true
                                        latestOnDirty()
                                        break
                                    }
                                    started = true
                                    change.consume()
                                    activeEdge = swipeEdge
                                    activeTouchY = change.position.y
                                    lastProgress = 0.01f
                                    activeProgress = lastProgress
                                    directInput.backStarted(
                                        NavigationEvent(
                                            swipeEdge = swipeEdge,
                                            progress = 0.01f,
                                            touchX = change.position.x,
                                            touchY = change.position.y,
                                            frameTimeMillis = change.uptimeMillis,
                                        ),
                                    )
                                } else {
                                    cancelled = true
                                    break
                                }
                            }
                        } else {
                            if (change.positionChange() != Offset.Zero) {
                                change.consume()
                            }
                            val inwardDx = (if (isLeft) dx else -dx).coerceAtLeast(0f)
                            val travelScale = (w * 0.52f).coerceAtLeast(180f)
                            val progress = (inwardDx / travelScale).coerceIn(0f, 1f)
                            lastProgress = progress
                            activeProgress = progress
                            activeTouchY = change.position.y
                            if (!thresholdCrossed && progress >= 0.22f) {
                                thresholdCrossed = true
                                Haptics.tick(ctx)
                            } else if (thresholdCrossed && progress < 0.16f) {
                                thresholdCrossed = false
                            }
                            directInput.backProgressed(
                                NavigationEvent(
                                    swipeEdge = swipeEdge,
                                    progress = progress,
                                    touchX = change.position.x,
                                    touchY = change.position.y,
                                    frameTimeMillis = change.uptimeMillis,
                                ),
                            )
                        }
                    }

                    if (started && !cancelled) {
                        val vx = velocityTracker.calculateVelocity().x
                        val inwardVx = if (isLeft) vx else -vx
                        val commit = lastProgress >= 0.22f || (lastProgress >= 0.08f && inwardVx >= 650f)
                        if (commit) {
                            directInput.backCompleted()
                        } else {
                            directInput.backCancelled()
                        }
                    }
                    activeEdge = NavigationEvent.EDGE_NONE
                    activeProgress = 0f
                }
            }
        }
    } else {
        Modifier
    }

    val indicatorColor = MiuixTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
    val chevronColor = MiuixTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { hostSize = it }
            .then(exclusionModifier)
            .then(gestureModifier),
    ) {
        content()

        if (activeEdge != NavigationEvent.EDGE_NONE && activeProgress > 0f && hostSize.width > 0) {
            val edge = activeEdge
            val progress = activeProgress
            val touchY = activeTouchY
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = (progress / 0.22f).coerceIn(0f, 1f)
                val pillW = 36.dp.toPx() * (0.65f + 0.35f * p)
                val pillH = 54.dp.toPx() * (0.85f + 0.15f * p)
                val inset = 12.dp.toPx() * p
                val topLeftX = if (edge == NavigationEvent.EDGE_LEFT) {
                    inset
                } else {
                    size.width - pillW - inset
                }
                val centerY = touchY.coerceIn(pillH, (size.height - pillH).coerceAtLeast(pillH))
                drawRoundRect(
                    color = indicatorColor.copy(alpha = 0.88f * p),
                    topLeft = Offset(topLeftX, centerY - pillH / 2f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillW / 2f, pillW / 2f),
                )
                val cx = topLeftX + pillW / 2f
                val arrowSize = 6.dp.toPx()
                val dir = if (edge == NavigationEvent.EDGE_LEFT) 1f else -1f
                val path = Path().apply {
                    moveTo(cx + dir * arrowSize * 0.45f, centerY - arrowSize)
                    lineTo(cx - dir * arrowSize * 0.45f, centerY)
                    lineTo(cx + dir * arrowSize * 0.45f, centerY + arrowSize)
                }
                drawPath(
                    path = path,
                    color = chevronColor.copy(alpha = p),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

private fun hypotDist(dx: Float, dy: Float): Float =
    kotlin.math.sqrt(dx * dx + dy * dy)
