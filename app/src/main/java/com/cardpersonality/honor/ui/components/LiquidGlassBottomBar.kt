package com.cardpersonality.honor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.ui.util.Haptics
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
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
 * (`io.github.kyant0:backdrop`). Renders live backdrop vibrancy, Gaussian diffusion, and optical
 * curved-lens refraction over scrolling content and the About aurora gradient.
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
    val ctx = LocalContext.current
    val glassSurfaceTint = if (isDark) {
        Color(0xFF1A1D24).copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.48f)
    }
    val indicatorColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val selectedFraction by animateFloatAsState(
        targetValue = selectedTab.coerceIn(0, 1).toFloat(),
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquidGlassTabFraction",
    )

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 44.dp, vertical = 14.dp)
            .width(236.dp)
            .height(62.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(5f.dp.toPx())
                    lens(12f.dp.toPx(), 24f.dp.toPx())
                },
                onDrawSurface = {
                    drawRect(glassSurfaceTint)
                },
            )
            .padding(4.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tabWidthPx = constraints.maxWidth / 2f
            val tabWidthDp = maxWidth / 2f

            // Sliding active pill inside the glass capsule
            Box(
                modifier = Modifier
                    .offset { IntOffset((tabWidthPx * selectedFraction).roundToInt(), 0) }
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .clip(Capsule())
                    .background(indicatorColor),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                LiquidGlassTabItem(
                    label = "卡面",
                    icon = cardIcon,
                    selected = selectedTab == 0,
                    onClick = {
                        if (selectedTab != 0) Haptics.tick(ctx)
                        onSelectTab(0)
                    },
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassTabItem(
                    label = "关于",
                    icon = aboutIcon,
                    selected = selectedTab == 1,
                    onClick = {
                        if (selectedTab != 1) Haptics.tick(ctx)
                        onSelectTab(1)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = MiuixTheme.colorScheme.primary
    val inactiveColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val tint by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        label = "liquidGlassItemTint",
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(Capsule())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}
