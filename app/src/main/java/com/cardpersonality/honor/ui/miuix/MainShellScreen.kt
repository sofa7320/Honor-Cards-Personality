package com.cardpersonality.honor.ui.miuix
import com.cardpersonality.honor.ui.editor.EditorTarget
import com.cardpersonality.honor.ui.HomeSnapshot

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.LiquidGlassBottomBar
import com.cardpersonality.honor.ui.components.LocalMiuixOverlayBackdrop
import com.cardpersonality.honor.ui.components.captureLiquidGlassBackdrop
import com.cardpersonality.honor.ui.components.miuixTransitionBlur
import com.cardpersonality.honor.ui.components.rememberLiquidGlassBackdrop
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Pure Miuix 0.9.5-rc06 root shell hosting the bottom navigation bar separating:
 * - Tab 0 ("卡面"): card face list and per-type defaults ([HomeScreen])
 * - Tab 1 ("关于"): theme settings, diagnostics, wallet support, and credits ([AboutTabContent])
 */
@Composable
fun MainShellScreen(
    ctx: Context,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenOpenSource: () -> Unit,
    onOpenInjectionStatus: () -> Unit,
    homeSnapshot: HomeSnapshot?,
    onSnapshot: (HomeSnapshot) -> Unit,
    homeListState: LazyListState,
    aboutListState: LazyListState,
    allowAutoRefresh: Boolean,
) {
    val appearance = LocalAppAppearanceState.current
    val cardIconVector = remember {
        MiuixIcons.Symbol.Wallet.toImageVector(weight = SymbolWeights.Regular)
    }
    val aboutIconVector = remember {
        MiuixIcons.Symbol.Info.toImageVector(weight = SymbolWeights.Regular)
    }

    val shaderSupported = remember { isRuntimeShaderSupported() }
    val liquidGlassActive = appearance.liquidGlassBottomBar && shaderSupported
    val glassEnabled = appearance.miuixGlassEnabled && shaderSupported
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val surfaceColor = MiuixTheme.colorScheme.surface
    val isDark = surfaceColor.luminance() <= 0.5f

    // Hoist Home ScrollBehavior above tab switching so collapsed top-bar state stays intact.
    val homeScrollBehavior = MiuixScrollBehavior()

    if (liquidGlassActive) {
        val liquidBackdrop = rememberLiquidGlassBackdrop(surfaceColor)
        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val liquidBottomPadding = navBottomInset + 90.dp
        Box(modifier = Modifier.fillMaxSize()) {
            MainShellTabBody(
                ctx = ctx,
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                onOpenEditor = onOpenEditor,
                onOpenThemeSettings = onOpenThemeSettings,
                onOpenOpenSource = onOpenOpenSource,
                onOpenInjectionStatus = onOpenInjectionStatus,
                homeSnapshot = homeSnapshot,
                onSnapshot = onSnapshot,
                homeListState = homeListState,
                aboutListState = aboutListState,
                homeScrollBehavior = homeScrollBehavior,
                allowAutoRefresh = allowAutoRefresh,
                blurEnabled = blurEnabled,
                bottomContentPadding = liquidBottomPadding,
                modifier = Modifier
                    .fillMaxSize()
                    .captureLiquidGlassBackdrop(liquidBackdrop),
            )
            LiquidGlassBottomBar(
                backdrop = liquidBackdrop,
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                isDark = isDark,
                cardIcon = cardIconVector,
                aboutIcon = aboutIconVector,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        return
    }

    val bottomBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    // Sync docked normal bottom bar translucency across Home ("卡面") and About ("关于") when blur is ON.
    val targetBarTint = if (blurEnabled && !appearance.miuixFloatingBottomBar) {
        if (isDark) {
            MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.36f)
        } else {
            Color.White.copy(alpha = 0.44f)
        }
    } else if (blurEnabled && selectedTab == 1) {
        if (isDark) {
            MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.36f)
        } else {
            Color.White.copy(alpha = 0.44f)
        }
    } else if (appearance.miuixFloatingBottomBar) {
        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
    } else {
        surfaceColor.copy(alpha = 0.80f)
    }
    val animatedBarTint by animateColorAsState(
        targetValue = targetBarTint,
        animationSpec = tween(220),
        label = "mainBottomBarTint",
    )
    val bottomBarBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = animatedBarTint,
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )

    val dockedBarColor = if (blurEnabled) Color.Transparent else surfaceColor
    val floatingShape = remember { RoundedCornerShape(FloatingToolbarDefaults.CornerRadius) }
    val floatingStroke = remember(isDark) {
        if (isDark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight
    }
    val glassNavItems = remember(cardIconVector, aboutIconVector) {
        listOf(
            GlassNavigationItem(icon = cardIconVector, label = "卡面"),
            GlassNavigationItem(icon = aboutIconVector, label = "关于"),
        )
    }

    Scaffold(
        bottomBar = {
            if (appearance.miuixFloatingBottomBar) {
                if (glassEnabled) {
                    GlassNavigationBar(
                        items = glassNavItems,
                        selectedIndex = selectedTab,
                        onSelect = onSelectTab,
                        backdrop = if (blurEnabled) bottomBackdrop else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    )
                } else {
                    FloatingNavigationBar(
                        color = if (blurEnabled) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
                        modifier = if (blurEnabled) {
                            Modifier
                                .textureBlur(
                                    backdrop = bottomBackdrop,
                                    shape = floatingShape,
                                    blurRadius = 25f,
                                    colors = bottomBarBlurColors,
                                )
                                .edgeStroke(
                                    shape = floatingShape,
                                    stroke = floatingStroke,
                                )
                        } else {
                            Modifier
                        },
                    ) {
                        FloatingNavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { onSelectTab(0) },
                            icon = cardIconVector,
                            label = "卡面",
                        )
                        FloatingNavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { onSelectTab(1) },
                            icon = aboutIconVector,
                            label = "关于",
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .then(
                            if (blurEnabled) {
                                Modifier.textureBlur(
                                    backdrop = bottomBackdrop,
                                    shape = RectangleShape,
                                    blurRadius = 25f,
                                    colors = bottomBarBlurColors,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .background(dockedBarColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    NavigationBar(
                        color = dockedBarColor,
                        showDivider = !blurEnabled,
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { onSelectTab(0) },
                            icon = cardIconVector,
                            label = "卡面",
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { onSelectTab(1) },
                            icon = aboutIconVector,
                            label = "关于",
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(
            LocalMiuixOverlayBackdrop provides if (blurEnabled) bottomBackdrop else null,
        ) {
            MainShellTabBody(
                ctx = ctx,
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                onOpenEditor = onOpenEditor,
                onOpenThemeSettings = onOpenThemeSettings,
                onOpenOpenSource = onOpenOpenSource,
                onOpenInjectionStatus = onOpenInjectionStatus,
                homeSnapshot = homeSnapshot,
                onSnapshot = onSnapshot,
                homeListState = homeListState,
                aboutListState = aboutListState,
                homeScrollBehavior = homeScrollBehavior,
                allowAutoRefresh = allowAutoRefresh,
                blurEnabled = blurEnabled,
                bottomContentPadding = innerPadding.calculateBottomPadding(),
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurEnabled) Modifier.layerBackdrop(bottomBackdrop) else Modifier),
            )
        }
    }
}

@Composable
private fun MainShellTabBody(
    ctx: Context,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenOpenSource: () -> Unit,
    onOpenInjectionStatus: () -> Unit,
    homeSnapshot: HomeSnapshot?,
    onSnapshot: (HomeSnapshot) -> Unit,
    homeListState: LazyListState,
    aboutListState: LazyListState,
    homeScrollBehavior: ScrollBehavior,
    allowAutoRefresh: Boolean,
    blurEnabled: Boolean,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val transitionBlur = remember { Animatable(0f) }
    var lastTab by remember { mutableStateOf(selectedTab) }
    LaunchedEffect(selectedTab, blurEnabled) {
        if (lastTab != selectedTab) {
            lastTab = selectedTab
            if (blurEnabled) {
                transitionBlur.snapTo(3.5f)
                transitionBlur.animateTo(
                    0f,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                )
            } else {
                transitionBlur.snapTo(0f)
            }
        }
    }

    Box(modifier = modifier.miuixTransitionBlur { transitionBlur.value }) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState >= initialState
                val dir = if (forward) 1 else -1
                (slideInHorizontally(tween(220)) { w -> dir * (w / 5) } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(180)) { w -> -dir * (w / 6) } + fadeOut(tween(160)),
                    )
            },
            modifier = Modifier.fillMaxSize(),
            label = "miuixMainTabAnimatedContent",
        ) { tab ->
            if (tab == 0) {
                HomeScreen(
                    ctx = ctx,
                    onOpenEditor = onOpenEditor,
                    initialSnapshot = homeSnapshot,
                    onSnapshot = onSnapshot,
                    listState = homeListState,
                    scrollBehavior = homeScrollBehavior,
                    allowAutoRefresh = allowAutoRefresh,
                    bottomContentPadding = bottomContentPadding,
                )
            } else {
                AboutTabContent(
                    ctx = ctx,
                    onOpenThemeSettings = onOpenThemeSettings,
                    onOpenOpenSource = onOpenOpenSource,
                    onOpenInjectionStatus = onOpenInjectionStatus,
                    listState = aboutListState,
                    bottomContentPadding = bottomContentPadding,
                )
            }
        }
    }
}
