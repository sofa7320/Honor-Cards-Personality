package com.cardpersonality.honor.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.cardpersonality.honor.ui.util.Haptics
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.sign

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

private val LocalLiquidBottomTabScale =
    staticCompositionLocalOf { { 1f } }

private class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
) {

    private val tapJumpAnimationSpec =
        spring(dampingRatio = 0.78f, stiffness = 340f, visibilityThreshold = visibilityThreshold)
    private val settleAnimationSpec =
        spring(dampingRatio = 0.85f, stiffness = 460f, visibilityThreshold = visibilityThreshold)
    private val velocityAnimationSpec =
        spring(0.55f, 340f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec =
        spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec =
        spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec =
        spring(0.7f, 250f, 0.001f)

    private val valueAnimation =
        Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation =
        Animatable(0f, 5f)
    private val pressProgressAnimation =
        Animatable(0f, 0.001f)
    private val scaleXAnimation =
        Animatable(initialScale, 0.001f)
    private val scaleYAnimation =
        Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()
    var isDragging: Boolean = false
        private set

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    fun release() {
        animationScope.launch {
            withFrameNanos {}
            val threshold = ((valueRange.endInclusive - valueRange.start) * 0.025f).coerceAtLeast(0.01f)
            if (abs(value - targetValue) > threshold) {
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) < threshold }
                    .first()
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
        }
    }

    fun beginDrag() {
        isDragging = true
        press()
    }

    fun snapDragTo(value: Float, uptimeMillis: Long = System.currentTimeMillis()) {
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimation.snapTo(value)
                updateVelocity(value, uptimeMillis)
            }
        }
    }

    fun endDrag(targetTabValue: Float) {
        isDragging = false
        val targetValue = targetTabValue.coerceIn(valueRange)
        animationScope.launch {
            mutatorMutex.mutate {
                launch {
                    valueAnimation.animateTo(targetValue, settleAnimationSpec) {
                        updateVelocity(valueAnimation.value, System.currentTimeMillis())
                    }
                    if (velocity != 0f) {
                        velocityAnimation.animateTo(0f, velocityAnimationSpec)
                    }
                }
                release()
            }
        }
    }

    fun animateToValue(value: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                press()
                val targetValue = value.coerceIn(valueRange)
                launch {
                    valueAnimation.animateTo(targetValue, tapJumpAnimationSpec) {
                        updateVelocity(valueAnimation.value, System.currentTimeMillis())
                    }
                    if (velocity != 0f) {
                        velocityAnimation.animateTo(0f, velocityAnimationSpec)
                    }
                }
                release()
            }
        }
    }

    private fun updateVelocity(currentValue: Float, uptimeMillis: Long) {
        velocityTracker.addPosition(uptimeMillis, Offset(currentValue, 0f))
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
        val targetVelocity = velocityTracker.calculateVelocity().x / span
        animationScope.launch { velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec) }
    }
}

private class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var activeJob: Job? = null

    private val shader =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
            )
        } else {
            null
        }

    val modifier: Modifier =
        Modifier.drawWithContent {
            val progress = pressProgressAnimation.value
            if (progress > 0f) {
                if (shader != null) {
                    drawRect(
                        Color.White.copy(0.06f * progress),
                        blendMode = BlendMode.Plus,
                    )
                    shader.apply {
                        val pos = position(size, positionAnimation.value)
                        setFloatUniform("size", size.width, size.height)
                        setColorUniform("color", Color.White.copy(0.14f * progress))
                        setFloatUniform("radius", size.minDimension * 1.4f)
                        setFloatUniform(
                            "position",
                            pos.x.fastCoerceIn(0f, size.width),
                            pos.y.fastCoerceIn(0f, size.height),
                        )
                    }
                    drawRect(
                        ShaderBrush(shader.asComposeShader()),
                        blendMode = BlendMode.Plus,
                    )
                } else {
                    drawRect(
                        Color.White.copy(0.20f * progress),
                        blendMode = BlendMode.Plus,
                    )
                }
            }

            drawContent()
        }

    fun onTouchDown(pos: Offset) {
        activeJob?.cancel()
        activeJob = animationScope.launch {
            launch { positionAnimation.snapTo(pos) }
            pressProgressAnimation.animateTo(0.85f, tween(90, easing = FastOutSlowInEasing))
        }
    }

    fun onTouchMove(pos: Offset) {
        animationScope.launch { positionAnimation.snapTo(pos) }
    }

    fun onTouchUp() {
        activeJob?.cancel()
        activeJob = animationScope.launch {
            pressProgressAnimation.animateTo(0f, tween(150, easing = FastOutSlowInEasing))
        }
    }

    fun pulse(pos: Offset) {
        activeJob?.cancel()
        activeJob = animationScope.launch {
            positionAnimation.snapTo(pos)
            pressProgressAnimation.animateTo(0.78f, tween(75, easing = FastOutSlowInEasing))
            pressProgressAnimation.animateTo(0f, tween(175, easing = FastOutSlowInEasing))
        }
    }
}

@Composable
private fun RowScope.LiquidBottomTab(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(Capsule())
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/**
 * Floating Liquid Glass bottom navigation capsule powered by Kyant0's AndroidLiquidGlass
 * (`io.github.kyant0:backdrop`). Implements the 3-layer `LiquidBottomTabs` optical architecture
 * with unified stationary pointer tracking so the Glass Slider droplet stays locked 1:1 to the
 * user's finger center during drags and uses a snappy tap-ripple glow when switching via tap.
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
        innerHeight = 56.dp,
        pressedScale = 78f / 56f,
        outerLensDp = 24.dp,
        lensRefractionHeight = 10.dp,
        lensRefractionAmount = 14.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .width(216.dp),
    ) { index, contentColor ->
        val item = tabs[index]
        Icon(
            imageVector = item.second,
            contentDescription = item.first,
            tint = contentColor,
            modifier = Modifier.size(21.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = item.first,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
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
    LiquidGlassTabSlider(
        backdrop = backdrop,
        tabCount = tabs.size,
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        isDark = isDark,
        barHeight = 48.dp,
        innerHeight = 40.dp,
        pressedScale = 56f / 40f,
        outerLensDp = 16.dp,
        lensRefractionHeight = 8.dp,
        lensRefractionAmount = 12.dp,
        liveSwitchOnDrag = true,
        modifier = modifier.fillMaxWidth(),
    ) { index, contentColor ->
        Text(
            text = tabs[index],
            style = MiuixTheme.textStyles.body2.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun LiquidGlassTabSlider(
    backdrop: LayerBackdrop,
    tabCount: Int,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isDark: Boolean,
    barHeight: Dp,
    innerHeight: Dp,
    pressedScale: Float,
    outerLensDp: Dp,
    lensRefractionHeight: Dp,
    lensRefractionAmount: Dp,
    liveSwitchOnDrag: Boolean = false,
    modifier: Modifier = Modifier,
    tabContent: @Composable ColumnScope.(index: Int, contentColor: Color) -> Unit,
) {
    if (tabCount <= 0) return
    val ctx = LocalContext.current
    val isLightTheme = !isDark
    val accentColor = MiuixTheme.colorScheme.primary
    val containerColor =
        if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f)
        else Color(0xFF121212).copy(alpha = 0.4f)
    val unselectedContentColor =
        if (isLightTheme) Color(0xFF1A1A1A)
        else Color.White

    val clampedSelected = selectedTab.coerceIn(0, tabCount - 1)
    val latestSelectedTab by rememberUpdatedState(clampedSelected)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    val dampedDragAnimation = remember(animationScope, tabCount) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = clampedSelected.toFloat(),
            valueRange = 0f..(tabCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = pressedScale,
        )
    }

    val offsetAnimation = remember { Animatable(0f) }

    LaunchedEffect(clampedSelected) {
        if (!dampedDragAnimation.isDragging &&
            abs(dampedDragAnimation.targetValue - clampedSelected.toFloat()) > 0.01f
        ) {
            dampedDragAnimation.animateToValue(clampedSelected.toFloat())
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabCount
        }

        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val interactiveHighlight = remember(animationScope, isLtr, tabCount) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f,
                    )
                },
            )
        }

        val stationaryGestureModifier = Modifier.pointerInput(tabCount, isLtr, liveSwitchOnDrag) {
            val touchSlop = viewConfiguration.touchSlop
            val maxIdx = (tabCount - 1).toFloat()
            val innerLeft = with(density) { 4.dp.toPx() }

            fun xToTabIndex(x: Float): Float {
                val innerW = (size.width.toFloat() - innerLeft * 2f).coerceAtLeast(1f)
                val tabW = innerW / tabCount.toFloat()
                val raw = if (isLtr) {
                    (x - innerLeft) / tabW - 0.5f
                } else {
                    (size.width.toFloat() - innerLeft - x) / tabW - 0.5f
                }
                return when {
                    raw < 0f -> raw * 0.18f
                    raw > maxIdx -> maxIdx + (raw - maxIdx) * 0.18f
                    else -> raw
                }
            }

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downPos = down.position
                val downTab = xToTabIndex(downPos.x).fastRoundToInt().fastCoerceIn(0, tabCount - 1)
                val startSelected = latestSelectedTab
                val startedOnSelected = downTab == startSelected
                var dragged = false
                var upNormally = false
                var lastHovered = downTab
                var lastCommitted = startSelected

                if (startedOnSelected) {
                    dampedDragAnimation.press()
                    interactiveHighlight.onTouchDown(downPos)
                }

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        upNormally = true
                        break
                    }
                    val dx = change.position.x - downPos.x
                    val dy = change.position.y - downPos.y

                    if (!dragged && (abs(dx) > touchSlop * 0.65f || abs(dy) > touchSlop)) {
                        if (abs(dx) >= abs(dy) * 0.75f) {
                            dragged = true
                            dampedDragAnimation.beginDrag()
                            val startPos = xToTabIndex(change.position.x)
                            dampedDragAnimation.snapDragTo(
                                startPos,
                                change.uptimeMillis,
                            )
                            interactiveHighlight.onTouchDown(change.position)
                            val initialHovered = startPos.fastRoundToInt().fastCoerceIn(0, tabCount - 1)
                            lastHovered = initialHovered
                            if (liveSwitchOnDrag && initialHovered != lastCommitted) {
                                lastCommitted = initialHovered
                                Haptics.tick(ctx)
                                latestOnSelectTab(initialHovered)
                            }
                        } else if (!startedOnSelected) {
                            break
                        }
                    }

                    if (dragged) {
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                        }
                        val fingerPos = xToTabIndex(change.position.x)
                        dampedDragAnimation.snapDragTo(fingerPos, change.uptimeMillis)
                        interactiveHighlight.onTouchMove(change.position)
                        val hovered = fingerPos.fastRoundToInt().fastCoerceIn(0, tabCount - 1)
                        if (hovered != lastHovered) {
                            lastHovered = hovered
                            Haptics.tick(ctx)
                            if (liveSwitchOnDrag && hovered != lastCommitted) {
                                lastCommitted = hovered
                                latestOnSelectTab(hovered)
                            }
                        }
                        animationScope.launch {
                            offsetAnimation.snapTo((change.position.x - downPos.x) * 0.35f)
                        }
                    }
                }

                if (dragged) {
                    val targetTab = dampedDragAnimation.value.fastRoundToInt().fastCoerceIn(0, tabCount - 1)
                    dampedDragAnimation.endDrag(targetTab.toFloat())
                    interactiveHighlight.onTouchUp()
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    if (targetTab != lastCommitted && upNormally) {
                        latestOnSelectTab(targetTab)
                    }
                } else if (upNormally) {
                    if (downTab != startSelected) {
                        Haptics.tick(ctx)
                        interactiveHighlight.pulse(downPos)
                        dampedDragAnimation.animateToValue(downTab.toFloat())
                        latestOnSelectTab(downTab)
                    } else {
                        dampedDragAnimation.release()
                        interactiveHighlight.onTouchUp()
                    }
                } else if (startedOnSelected) {
                    dampedDragAnimation.release()
                    interactiveHighlight.onTouchUp()
                }
            }
        }

        // Layer 1: Visible outer frosted liquid-glass capsule containing crisp unselected tabs
        Row(
            modifier = Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(outerLensDp.toPx(), outerLensDp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .then(interactiveHighlight.modifier)
                .height(barHeight)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (idx in 0 until tabCount) {
                LiquidBottomTab(isSelected = idx == clampedSelected) {
                    tabContent(idx, unselectedContentColor)
                }
            }
        }

        // Layer 2: Hidden accented + magnified tab capture rendered into tabsBackdrop
        // ColorFilter.tint MUST be applied AFTER drawBackdrop so only tab icons/text are tinted.
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            },
        ) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(
                                outerLensDp.toPx() * progress,
                                outerLensDp.toPx() * progress,
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(interactiveHighlight.modifier)
                    .height(innerHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (idx in 0 until tabCount) {
                    LiquidBottomTab(isSelected = false) {
                        tabContent(idx, Color.White)
                    }
                }
            }
        }

        // Layer 3: Interactive Glass Slider droplet refracting combined live backdrop + accented tabs
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                }
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            lensRefractionHeight.toPx() * progress,
                            lensRefractionAmount.toPx() * progress,
                            chromaticAberration = true,
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = progress,
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val speed = abs(dampedDragAnimation.velocity) / 10f
                        val stretch = (speed * 0.25f).fastCoerceIn(0f, 0.10f)
                        scaleX *= 1f + stretch
                        scaleY *= 1f - stretch * 0.35f
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) Color.Black.copy(0.1f)
                            else Color.White.copy(0.1f),
                            alpha = 1f - progress,
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                )
                .height(innerHeight)
                .fillMaxWidth(1f / tabCount),
        )

        // Invisible full-bar stationary pointer layer on top of Layer 1..3 so pointer events
        // stay locked to fixed screen coordinates while Layer 3 translates smoothly.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(stationaryGestureModifier),
        )
    }
}
