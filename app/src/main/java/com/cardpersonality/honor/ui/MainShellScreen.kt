package com.cardpersonality.honor.ui

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar as M3NavigationBar
import androidx.compose.material3.NavigationBarItem as M3NavigationBarItem
import androidx.compose.material3.Scaffold as M3Scaffold
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.theme.DesignSystem
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Main root shell hosting the bottom navigation bar separating:
 * - Tab 0 ("卡面"): card face list and per-type defaults ([HomeScreen])
 * - Tab 1 ("关于"): design system & theme settings, HyperOS gradient, wallet support, diagnostics & credits ([AboutTabContent])
 */
@Composable
fun MainShellScreen(
    ctx: Context,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenThemeSettings: () -> Unit,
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

    if (appearance.designSystem == DesignSystem.MATERIAL_EXPRESSIVE) {
        M3Scaffold(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            bottomBar = {
                M3NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    M3NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        icon = {
                            Icon(
                                imageVector = cardIconVector,
                                contentDescription = "卡面",
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { M3Text("卡面") },
                    )
                    M3NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        icon = {
                            Icon(
                                imageVector = aboutIconVector,
                                contentDescription = "关于",
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { M3Text("关于") },
                    )
                }
            },
        ) { innerPadding ->
            Crossfade(
                targetState = selectedTab,
                modifier = Modifier.fillMaxSize(),
                label = "mainTabCrossfade",
            ) { tab ->
                if (tab == 0) {
                    HomeScreen(
                        ctx = ctx,
                        onOpenEditor = onOpenEditor,
                        onOpenAbout = { onSelectTab(1) },
                        initialSnapshot = homeSnapshot,
                        onSnapshot = onSnapshot,
                        listState = homeListState,
                        allowAutoRefresh = allowAutoRefresh,
                        bottomContentPadding = innerPadding.calculateBottomPadding(),
                    )
                } else {
                    AboutTabContent(
                        ctx = ctx,
                        onOpenThemeSettings = onOpenThemeSettings,
                        listState = aboutListState,
                        bottomContentPadding = innerPadding.calculateBottomPadding(),
                    )
                }
            }
        }
    } else {
        val blurEnabled = appearance.miuixBlurEnabled && remember { isRuntimeShaderSupported() }
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bottomBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
        val bottomBarBlurColors = BlurDefaults.blurColors(
            blendColors = listOf(
                BlendColorEntry(
                    color = MiuixTheme.colorScheme.surface.copy(alpha = 0.78f),
                    mode = BlurBlendMode.SrcOver,
                ),
            ),
        )

        Scaffold(
            bottomBar = {
                if (appearance.miuixFloatingBottomBar) {
                    FloatingNavigationBar(
                        color = if (blurEnabled) Color.Transparent else MiuixTheme.colorScheme.surface,
                        modifier = if (blurEnabled) {
                            Modifier.textureBlur(
                                backdrop = bottomBackdrop,
                                shape = CircleShape,
                                blurRadius = 24f,
                                colors = bottomBarBlurColors,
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
                } else {
                    NavigationBar(
                        color = if (blurEnabled) Color.Transparent else MiuixTheme.colorScheme.surface,
                        showDivider = !blurEnabled,
                        modifier = if (blurEnabled) {
                            Modifier.textureBlur(
                                backdrop = bottomBackdrop,
                                shape = RectangleShape,
                                blurRadius = 24f,
                                colors = bottomBarBlurColors,
                            )
                        } else {
                            Modifier
                        },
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
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurEnabled) Modifier.layerBackdrop(bottomBackdrop) else Modifier),
            ) {
                Crossfade(
                    targetState = selectedTab,
                    modifier = Modifier.fillMaxSize(),
                    label = "miuixMainTabCrossfade",
                ) { tab ->
                    if (tab == 0) {
                        HomeScreen(
                            ctx = ctx,
                            onOpenEditor = onOpenEditor,
                            onOpenAbout = { onSelectTab(1) },
                            initialSnapshot = homeSnapshot,
                            onSnapshot = onSnapshot,
                            listState = homeListState,
                            allowAutoRefresh = allowAutoRefresh,
                            bottomContentPadding = innerPadding.calculateBottomPadding(),
                        )
                    } else {
                        AboutTabContent(
                            ctx = ctx,
                            onOpenThemeSettings = onOpenThemeSettings,
                            listState = aboutListState,
                            bottomContentPadding = innerPadding.calculateBottomPadding(),
                        )
                    }
                }
            }
        }
    }
}
