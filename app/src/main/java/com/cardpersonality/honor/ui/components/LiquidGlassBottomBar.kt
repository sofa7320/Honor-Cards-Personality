package com.cardpersonality.honor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.ui.util.Haptics
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Wraps AndroidLiquidGlass's [rememberLayerBackdrop] with an opaque background fill so lens
 * refraction and edge blur always sample clean pixels rather than transparent voids.
 */
@Composable
fun rememberLiquidGlassBackdrop(backgroundColor: Color): LayerBackdrop {
    return rememberLayerBackdrop {
        drawRect(backgroundColor)
        drawContent()
    }
}

/** Captures content pixels into an AndroidLiquidGlass [LayerBackdrop]. */
fun Modifier.captureLiquidGlassBackdrop(backdrop: LayerBackdrop): Modifier =
    this.layerBackdrop(backdrop)

/**
 * Floating Liquid Glass bottom navigation capsule powered by Kyant0's AndroidLiquidGlass
 * (`io.github.kyant0:backdrop`). Features a live-refractive draggable Glass Slider droplet with
 * damped spring physics, chromatic dispersion, press magnification, and velocity stretch.
 */
@Composable
fun LiquidGlassBottomBar(
    backdrop: LayerBackdrop,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isDark: Boolean,
    cardIcon: ImageVector,
    aboutIcon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val activeColor = MiuixTheme.colorScheme.primary
    val inactiveColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val tabs = remember(cardIcon, aboutIcon) {
        listOf(
            "卡面" to cardIcon,
            "关于" to aboutIcon,
        )
    }

    LiquidGlassTabSlider(
        backdrop = backdrop,
        tabCount = tabs.size,
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        isDark = isDark,
        barHeight = 64.dp,
        lensRefractionHeight = 9.dp,
        lensRefractionAmount = 18.dp,
        containerBlurDp = 6.dp,
        outerRefractionHeight = 12.dp,
        outerRefractionAmount = 26.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 44.dp, vertical = 14.dp)
            .width(244.dp),
    ) { index, active ->
        val item = tabs[index]
        val tint by animateColorAsState(
            targetValue = if (active) activeColor else inactiveColor,
            animationSpec = tween(150),
            label = "liquidGlassTabTint",
        )
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = item.second,
                contentDescription = item.first,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.first,
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Liquid Glass 4-tab bar with draggable Glass Slider for the card editor workspace console
 * ("底图 / 贴纸 / 组件 / 输出"). Activated when the user selects "液态玻璃底栏".
 */
@Composable
fun LiquidGlassEditorTabs(
    backdrop: LayerBackdrop,
    tabs: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeColor = MiuixTheme.colorScheme.primary
    val inactiveColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f)

    LiquidGlassTabSlider(
        backdrop = backdrop,
        tabCount = tabs.size,
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        isDark = isDark,
        barHeight = 46.dp,
        lensRefractionHeight = 7.dp,
        lensRefractionAmount = 14.dp,
        containerBlurDp = 5.dp,
        outerRefractionHeight = 9.dp,
        outerRefractionAmount = 20.dp,
        modifier = modifier.fillMaxWidth(),
    ) { index, active ->
        val tint by animateColorAsState(
            targetValue = if (active) activeColor else inactiveColor,
            animationSpec = tween(150),
            label = "liquidEditorTabTint",
        )
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tabs[index],
                style = MiuixTheme.textStyles.footnote1.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Shared AndroidLiquidGlass interactive segmented tab slider implementing Kyant's Glass Slider
 * pattern:
 * - Outer translucent glass capsule ([drawBackdrop] + vibrancy + blur + lens) exporting into
 *   [barExportedBackdrop].
 * - Tab row recorded into [tabsContentBackdrop] so the moving slider magnifies & refracts both
 *   the underlying content and tab labels/icons beneath the finger.
 * - Damped drag physics with velocity stretch, rubber-band edge overscroll, haptic crossings, and
 *   spring settling.
 */
@Composable
private fun LiquidGlassTabSlider(
    backdrop: LayerBackdrop,
    tabCount: Int,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isDark: Boolean,
    barHeight: Dp,
    lensRefractionHeight: Dp,
    lensRefractionAmount: Dp,
    containerBlurDp: Dp,
    outerRefractionHeight: Dp,
    outerRefractionAmount: Dp,
    modifier: Modifier = Modifier,
    tabContent: @Composable (index: Int, active: Boolean) -> Unit,
) {
    if (tabCount <= 0) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxIndex = (tabCount - 1).toFloat()
    val clampedSelected = selectedTab.coerceIn(0, tabCount - 1)
    val latestSelectedTab by rememberUpdatedState(clampedSelected)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)

    val sliderIndex = remember { Animatable(clampedSelected.toFloat()) }
    val pressAnim = remember { Animatable(0f) }
    val velocityStretch = remember { Animatable(0f) }
    var liveActiveTab by remember { mutableIntStateOf(clampedSelected) }

    LaunchedEffect(clampedSelected) {
        liveActiveTab = clampedSelected
        if (abs(sliderIndex.value - clampedSelected.toFloat()) > 0.005f) {
            sliderIndex.animateTo(
                targetValue = clampedSelected.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            sliderIndex.snapTo(clampedSelected.toFloat())
        }
    }

    val barExportedBackdrop = rememberLayerBackdrop()
    val tabsContentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(barExportedBackdrop, tabsContentBackdrop)

    val containerTint = if (isDark) {
        Color(0xFF1A1D24).copy(alpha = 0.44f)
    } else {
        Color.White.copy(alpha = 0.50f)
    }
    val restingPillColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val activeLensTint = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }
    val shadowColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.15f)

    Box(
        modifier = modifier
            .height(barHeight)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(containerBlurDp.toPx())
                    lens(outerRefractionHeight.toPx(), outerRefractionAmount.toPx())
                },
                highlight = { Highlight.Default.copy(alpha = if (isDark) 0.55f else 0.75f) },
                shadow = { Shadow(radius = 12.dp, color = shadowColor) },
                exportedBackdrop = barExportedBackdrop,
                onDrawSurface = { drawRect(containerTint) },
            )
            .padding(4.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabCount) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val tabWidthPx = widthPx / tabCount.toFloat()
                        val downTab = (down.position.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                        val startSelected = latestSelectedTab
                        val startPos = sliderIndex.value
                        val grabOnSelected = downTab == startSelected

                        scope.launch {
                            pressAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
                            )
                        }
                        liveActiveTab = downTab

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var dragged = false
                        var dragFinishedNormally = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                dragFinishedNormally = true
                                break
                            }
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y

                            if (!dragged && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                if (abs(dx) >= abs(dy) * 0.75f) {
                                    dragged = true
                                    scope.launch {
                                        sliderIndex.snapTo(
                                            if (grabOnSelected) startPos + dx / tabWidthPx
                                            else (change.position.x - tabWidthPx * 0.5f) / tabWidthPx,
                                        )
                                    }
                                } else if (!grabOnSelected) {
                                    break
                                }
                            }

                            if (dragged) {
                                if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                    change.consume()
                                }
                                val rawPos = if (grabOnSelected) {
                                    startPos + dx / tabWidthPx
                                } else {
                                    (change.position.x - tabWidthPx * 0.5f) / tabWidthPx
                                }
                                // Rubber-band resistance past first/last tab
                                val dampedPos = when {
                                    rawPos < 0f -> rawPos * 0.24f
                                    rawPos > maxIndex -> maxIndex + (rawPos - maxIndex) * 0.24f
                                    else -> rawPos
                                }
                                val vx = velocityTracker.calculateVelocity().x
                                val stretchTarget = (vx / (tabWidthPx * 18f)).coerceIn(-0.14f, 0.14f)
                                scope.launch {
                                    sliderIndex.snapTo(dampedPos)
                                    velocityStretch.snapTo(stretchTarget)
                                }
                                val hovered = dampedPos.roundToInt().coerceIn(0, tabCount - 1)
                                if (hovered != liveActiveTab) {
                                    liveActiveTab = hovered
                                    Haptics.tick(ctx)
                                }
                            }
                        }

                        val vx = if (dragFinishedNormally) velocityTracker.calculateVelocity().x else 0f
                        val targetTab = if (!dragged) {
                            if (dragFinishedNormally) downTab else startSelected
                        } else {
                            val projected = sliderIndex.value + (vx / (tabWidthPx * 7.5f)).coerceIn(-0.55f, 0.55f)
                            projected.roundToInt().coerceIn(0, tabCount - 1)
                        }

                        if (targetTab != startSelected && dragFinishedNormally) {
                            Haptics.tick(ctx)
                            latestOnSelectTab(targetTab)
                        }
                        liveActiveTab = targetTab
                        scope.launch {
                            launch {
                                sliderIndex.animateTo(
                                    targetValue = targetTab.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.68f,
                                        stiffness = 380f,
                                    ),
                                )
                            }
                            launch {
                                pressAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                )
                            }
                            launch {
                                velocityStretch.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.64f, stiffness = 360f),
                                )
                            }
                        }
                    }
                },
        ) {
            val tabWidthPx = constraints.maxWidth.toFloat() / tabCount.toFloat()
            val tabWidthDp = maxWidth / tabCount

            val travelProgress = (abs(sliderIndex.value - clampedSelected.toFloat()) * 2.5f).coerceIn(0f, 1f)
            val lensActive = maxOf(pressAnim.value, travelProgress).coerceIn(0f, 1f)

            // Capture resting pill + tab items into tabsContentBackdrop so the foreground
            // interactive Glass Slider refracts icons/text dynamically underneath the lens.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(tabsContentBackdrop),
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((tabWidthPx * sliderIndex.value).roundToInt(), 0) }
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = (1f - lensActive * 0.85f).coerceIn(0f, 1f)
                        }
                        .clip(Capsule())
                        .background(restingPillColor),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    for (idx in 0 until tabCount) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(Capsule()),
                            contentAlignment = Alignment.Center,
                        ) {
                            tabContent(idx, liveActiveTab == idx)
                        }
                    }
                }
            }

            // Interactive Liquid Glass Slider droplet (refracts + disperses tabs & underlying bar)
            Box(
                modifier = Modifier
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .drawBackdrop(
                        backdrop = combinedBackdrop,
                        shape = { Capsule() },
                        effects = {
                            lens(
                                refractionHeight = (lensRefractionHeight + 4.dp * lensActive).toPx(),
                                refractionAmount = (lensRefractionAmount + 12.dp * lensActive).toPx(),
                                depthEffect = true,
                                chromaticAberration = true,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = 0.65f + 0.35f * lensActive) },
                        shadow = {
                            Shadow(
                                radius = 6.dp + 6.dp * lensActive,
                                color = shadowColor.copy(alpha = shadowColor.alpha * lensActive),
                            )
                        },
                        layerBlock = {
                            translationX = sliderIndex.value * tabWidthPx
                            val stretch = abs(velocityStretch.value)
                            scaleX = 1f + 0.08f * lensActive + stretch
                            scaleY = 1f + 0.14f * lensActive - stretch * 0.45f
                            alpha = lensActive
                        },
                        onDrawSurface = {
                            drawRect(activeLensTint)
                        },
                    ),
            )
        }
    }
}
