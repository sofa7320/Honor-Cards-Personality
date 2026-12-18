package com.cardpersonality.honor.ui.miuix

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.LocalMiuixOverlayBackdrop
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixTopBarActionButton
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** Shared appearance/scroll state for Miuix subpages (blur, glass, backdrop, list scroll). */
@Stable
internal class MiuixSubpageState(
    val listState: LazyListState,
    val scrollBehavior: ScrollBehavior,
    val shaderSupported: Boolean,
    val blurEnabled: Boolean,
    val glassEnabled: Boolean,
    val backdrop: LayerBackdrop,
    val contentScrolled: Boolean,
)

@Composable
internal fun rememberMiuixSubpageState(
    listState: LazyListState = rememberLazyListState(),
): MiuixSubpageState {
    val appearance = LocalAppAppearanceState.current
    val scrollBehavior = MiuixScrollBehavior()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val glassEnabled = appearance.miuixGlassEnabled && shaderSupported
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }
    return remember(
        listState,
        scrollBehavior,
        shaderSupported,
        blurEnabled,
        glassEnabled,
        backdrop,
        contentScrolled,
    ) {
        MiuixSubpageState(
            listState = listState,
            scrollBehavior = scrollBehavior,
            shaderSupported = shaderSupported,
            blurEnabled = blurEnabled,
            glassEnabled = glassEnabled,
            backdrop = backdrop,
            contentScrolled = contentScrolled,
        )
    }
}

/**
 * Shared Miuix subpage scaffold: adaptive top bar with back button, backdrop layer,
 * scrolling LazyColumn + scrollbar, and optional overlay slot (dialogs/sheets).
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun MiuixSubpageScaffold(
    title: String,
    onBack: () -> Unit,
    state: MiuixSubpageState = rememberMiuixSubpageState(),
    modifier: Modifier = Modifier,
    contentPadding: (PaddingValues) -> PaddingValues = { inner ->
        PaddingValues(
            top = inner.calculateTopPadding() + 6.dp,
            bottom = inner.calculateBottomPadding() + 32.dp,
        )
    },
    overlay: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            MiuixAdaptiveTopAppBar(
                title = title,
                largeTitle = title,
                scrollBehavior = state.scrollBehavior,
                backdrop = state.backdrop,
                blurEnabled = state.blurEnabled,
                glassEnabled = state.glassEnabled,
                isContentScrolled = state.contentScrolled,
                navigationIcon = {
                    MiuixTopBarActionButton(
                        symbol = MiuixIcons.Symbol.Back,
                        contentDescription = "返回",
                        onClick = onBack,
                        glassEnabled = state.glassEnabled,
                    )
                },
            )
        },
    ) { innerPadding ->
        val listPadding = contentPadding(innerPadding)
        CompositionLocalProvider(
            LocalMiuixOverlayBackdrop provides if (state.blurEnabled) state.backdrop else null,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (state.blurEnabled || state.glassEnabled) {
                                Modifier.layerBackdrop(state.backdrop)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    LazyColumn(
                        state = state.listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = { state.scrollBehavior.state.overscrollOffset = it })
                            .nestedScroll(state.scrollBehavior.nestedScrollConnection),
                        overscrollEffect = null,
                        contentPadding = listPadding,
                    ) {
                        content()
                    }
                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(state.listState),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = listPadding,
                        topAppBarScrollBehavior = state.scrollBehavior,
                    )
                }
                overlay()
            }
        }
    }
}
