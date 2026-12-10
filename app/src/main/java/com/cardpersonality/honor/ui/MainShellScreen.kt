package com.cardpersonality.honor.ui

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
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
 * Pure Miuix root shell hosting the bottom navigation bar separating:
 * - Tab 0 ("卡面"): card face list and per-type defaults ([HomeScreen])
 * - Tab 1 ("关于"): theme settings, diagnostics, wallet support, and acknowledgements ([AboutTabContent])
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

    val blurEnabled = appearance.miuixBlurEnabled && remember { isRuntimeShaderSupported() }
    val surfaceColor = MiuixTheme.colorScheme.surface
    val bottomBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val bottomBarBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surfaceColor.copy(alpha = 0.78f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )

    val dockedBarColor = if (blurEnabled) Color.Transparent else surfaceColor

    Scaffold(
        bottomBar = {
            if (appearance.miuixFloatingBottomBar) {
                FloatingNavigationBar(
                    color = if (blurEnabled) Color.Transparent else surfaceColor,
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
                    color = dockedBarColor,
                    showDivider = !blurEnabled && selectedTab == 0,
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
