package com.cardpersonality.honor.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixTopBarActionButton
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal data class OpenSourceEntry(
    val name: String,
    val summary: String,
    val url: String,
)

internal val OPEN_SOURCE_ENTRIES = listOf(
    OpenSourceEntry(
        name = "Miuix",
        summary = "界面组件与设计规范（compose-miuix-ui/miuix）",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    OpenSourceEntry(
        name = "COUI-Kit",
        summary = "ColorOS 17 风格 Compose 组件库（ItosEO/COUI-Kit · MPL-2.0）",
        url = "https://github.com/ItosEO/COUI-Kit",
    ),
    OpenSourceEntry(
        name = "AndroidLiquidGlass",
        summary = "液态玻璃底栏与实时折射效果（Kyant0/AndroidLiquidGlass）",
        url = "https://github.com/Kyant0/AndroidLiquidGlass",
    ),
    OpenSourceEntry(
        name = "LSPosed",
        summary = "Xposed 框架与模块加载",
        url = "https://github.com/LSPosed/LSPosed",
    ),
    OpenSourceEntry(
        name = "oplus-card-customizer",
        summary = "OPPO 钱包卡面自定义支持（实现参考）",
        url = "https://github.com/crrashh1542/oplus-card-customizer",
    ),
    OpenSourceEntry(
        name = "卡面工坊",
        summary = "为我提供了小米智能卡卡面自定义支持",
        url = "https://github.com/MiamBao/cardface-miuix",
    ),
)

/** Secondary Miuix 0.9.5-rc06 screen listing open-source libraries & reference projects. */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun OpenSourceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val appearance = LocalAppAppearanceState.current
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val glassEnabled = appearance.miuixGlassEnabled && shaderSupported
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }

    fun openUrl(url: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (t: Throwable) {
            Toast.makeText(
                ctx,
                "无法打开链接：" + (t.message?.take(80) ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    Scaffold(
        topBar = {
            MiuixAdaptiveTopAppBar(
                title = "开源支持",
                largeTitle = "开源支持",
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                blurEnabled = blurEnabled,
                glassEnabled = glassEnabled,
                isContentScrolled = contentScrolled,
                navigationIcon = {
                    MiuixTopBarActionButton(
                        symbol = MiuixIcons.Symbol.Back,
                        contentDescription = "返回",
                        onClick = onBack,
                        glassEnabled = glassEnabled,
                    )
                },
            )
        },
    ) { innerPadding ->
        val listPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 6.dp,
            bottom = innerPadding.calculateBottomPadding() + 32.dp,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                overscrollEffect = null,
                contentPadding = listPadding,
            ) {
                item(key = "opensource_list") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        cornerRadius = 16.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        OPEN_SOURCE_ENTRIES.forEachIndexed { index, entry ->
                            if (index > 0) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            ArrowPreference(
                                title = entry.name,
                                summary = entry.summary,
                                onClick = { openUrl(entry.url) },
                            )
                        }
                    }
                }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                trackPadding = listPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}
