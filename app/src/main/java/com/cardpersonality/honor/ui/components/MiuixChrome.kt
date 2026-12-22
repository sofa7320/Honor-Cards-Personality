package com.cardpersonality.honor.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Provides the page/content [Backdrop] to `Scaffold`-hosted [PanelDialog] and [PanelBottomSheet]
 * overlays so Miuix Glass dialogs and sheets sample the underlying page without self-sampling.
 */
val LocalMiuixOverlayBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Shared Miuix 0.9.5-rc06 adaptive top app bar:
 * - When [glassEnabled] is true: uses [GlassTopAppBar] with progressive backdrop blur band (when
 *   [blurEnabled] is true) and optical title collapse blur.
 * - When [glassEnabled] is false: wraps standard [TopAppBar] with a dedicated sibling
 *   [progressiveTextureBlur] gradient band when [blurEnabled] is true (never blurring bar controls).
 */
@Composable
fun MiuixAdaptiveTopAppBar(
    title: String,
    backdrop: Backdrop?,
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    largeTitle: String = title,
    subtitle: String = "",
    expandable: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val surfaceColor = MiuixTheme.colorScheme.surface
    if (glassEnabled) {
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val resolvedBackdrop = if (blurEnabled) backdrop else null
        val titleBlurRadius = if (blurEnabled) GlassTopAppBarDefaults.TitleBlurRadius else 0.dp
        if (isContentScrolled != null) {
            GlassTopAppBar(
                title = title,
                isContentScrolled = isContentScrolled,
                modifier = modifier,
                contentModifier = contentModifier,
                expandable = expandable,
                progressiveBlur = blurEnabled && resolvedBackdrop != null,
                backdrop = resolvedBackdrop,
                largeTitle = largeTitle,
                subtitle = subtitle,
                scrollBehavior = scrollBehavior,
                bandBrush = bandBrush,
                bandOverhang = GlassTopAppBarDefaults.BandOverhang,
                titleBlurRadius = titleBlurRadius,
                navigationIcon = navigationIcon,
                actions = actions,
                bottomContent = bottomContent,
            )
        } else {
            GlassTopAppBar(
                title = title,
                modifier = modifier,
                contentModifier = contentModifier,
                expandable = expandable,
                progressiveBlur = blurEnabled && resolvedBackdrop != null,
                backdrop = resolvedBackdrop,
                largeTitle = largeTitle,
                subtitle = subtitle,
                scrollBehavior = scrollBehavior,
                bandBrush = bandBrush,
                bandOverhang = GlassTopAppBarDefaults.BandOverhang,
                titleBlurRadius = titleBlurRadius,
                navigationIcon = navigationIcon,
                actions = actions,
                bottomContent = bottomContent,
            )
        }
        return
    }

    val blurActive = blurEnabled && backdrop != null
    val progressiveColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surfaceColor.copy(alpha = 0.80f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )
    val progressiveGradient = remember {
        ProgressiveBlur.Top.copy(startFraction = 0.58f, endFraction = 1f)
    }

    Box(modifier = modifier) {
        if (blurActive) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .progressiveTextureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        blurRadius = 25f,
                        colors = progressiveColors,
                        gradient = progressiveGradient,
                    ),
            )
        }
        TopAppBar(
            title = title,
            largeTitle = largeTitle,
            subtitle = subtitle,
            expandable = expandable,
            scrollBehavior = scrollBehavior,
            color = if (blurActive) Color.Transparent else surfaceColor,
            modifier = contentModifier,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

/**
 * Top bar icon button matching [MiuixAdaptiveTopAppBar] presentation (`GlassIconButton` when
 * Glass is active, ordinary `IconButton` otherwise).
 */
@Composable
fun MiuixTopBarActionButton(
    symbol: VariableSymbol,
    contentDescription: String?,
    onClick: () -> Unit,
    glassEnabled: Boolean,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    weight: Float = SymbolWeights.Medium,
) {
    if (glassEnabled) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            MiuixSymbolIcon(
                symbol = symbol,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
                weight = weight,
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            MiuixSymbolIcon(
                symbol = symbol,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
                weight = weight,
            )
        }
    }
}

private val transitionBlurCache = ConcurrentHashMap<Int, BlurEffect>()
private val transitionDecalBlurCache = ConcurrentHashMap<Int, BlurEffect>()

private fun cachedBlurEffect(radiusPx: Float, decal: Boolean = false): BlurEffect {
    // Quantize to 2px buckets so RenderEffect / Skia blur pipelines are reused across animation frames
    // instead of reallocating shaders on every sub-pixel tick.
    val quantized = ((radiusPx / 2f).roundToInt() * 2).coerceIn(2, 48)
    val cache = if (decal) transitionDecalBlurCache else transitionBlurCache
    return cache.getOrPut(quantized) {
        val r = quantized.toFloat()
        BlurEffect(r, r, if (decal) TileMode.Decal else TileMode.Clamp)
    }
}

/**
 * Draw-phase API 31+ hardware [BlurEffect] for short tab/page transitions.
 * Reads [blurRadiusDp] strictly inside [graphicsLayer] (zero recomposition per frame), keeps the
 * modifier node stable across active/idle states, and reuses quantized [BlurEffect] instances.
 *
 * Set [clipToBounds] = true for bounded inner containers (such as bottom-sheet tab bodies) so the
 * blur uses [TileMode.Decal] and clips strictly to bounds without bleeding colored buttons outward
 * into adjacent spacing.
 */
fun Modifier.miuixTransitionBlur(
    clipToBounds: Boolean = false,
    blurRadiusDp: () -> Float,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return graphicsLayer {
        val dpVal = blurRadiusDp()
        clip = clipToBounds
        renderEffect = if (dpVal > 0.3f) {
            cachedBlurEffect(dpVal * density, decal = clipToBounds)
        } else {
            null
        }
    }
}

/** Trailing chevron used by tappable rows across Miuix subpages. */
@Composable
internal fun MiuixChevron(
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    size: Dp = 18.dp,
) {
    MiuixSymbolIcon(
        symbol = MiuixIcons.Symbol.ChevronForward,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** SmallTitle + rounded card group shared by Miuix settings-style pages. */
@Composable
internal fun MiuixSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        SmallTitle(title)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    }
}
