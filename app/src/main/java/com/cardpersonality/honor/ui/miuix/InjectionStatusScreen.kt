package com.cardpersonality.honor.ui.miuix

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.InjectionStatusShared
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.MiuixTopBarActionButton
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** Miuix subpage showing wallet hook / injection diagnostics moved off the Home status card. */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun InjectionStatusScreen(onBack: () -> Unit) {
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

    var status by remember { mutableStateOf<OppoEngineStatus?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var expandedProcesses by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) {
        status = withContext(Dispatchers.IO) { InjectionStatusShared.load(ctx) }
        loaded = true
    }
    val report = remember(status, loaded) {
        if (loaded) InjectionStatusShared.describe(status) else null
    }

    Scaffold(
        topBar = {
            MiuixAdaptiveTopAppBar(
                title = "注入状态",
                largeTitle = "注入状态",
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
                item(key = "status_card") {
                    SmallTitle("状态")
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        cornerRadius = 16.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (report == null) {
                                Text(
                                    text = "正在读取注入状态...",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            } else {
                                Text(
                                    text = report.title,
                                    style = MiuixTheme.textStyles.title4,
                                    color = MiuixTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = report.summary,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                report.warning?.let { warning ->
                                    Text(
                                        text = warning,
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                }
                                if (report.lines.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        report.lines.forEach { line ->
                                            StatusLineRow(line.label, line.value)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val processes = status?.processes.orEmpty()
                if (processes.isNotEmpty()) {
                    item(key = "process_header") {
                        SmallTitle("进程 ${processes.size}")
                    }
                    items(processes, key = { it.name }) { process ->
                        val expanded = process.name in expandedProcesses
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (expanded) 180f else 0f,
                            label = "processChevron",
                        )
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            cornerRadius = 16.dp,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedProcesses = if (expanded) {
                                                expandedProcesses - process.name
                                            } else {
                                                expandedProcesses + process.name
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = process.name,
                                            style = MiuixTheme.textStyles.body1,
                                            color = MiuixTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            text = InjectionStatusShared.processSummary(process),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    MiuixSymbolIcon(
                                        symbol = MiuixIcons.Symbol.CollapseList,
                                        contentDescription = if (expanded) "收起进程详情" else "展开进程详情",
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .rotate(chevronRotation)
                                            // CollapseList 原始朝向朝上，上下翻转 180° 后收起时朝下
                                            .scale(1f, -1f)
                                            .size(22.dp),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        InjectionStatusShared.processLines(process).forEach { line ->
                                            StatusLineRow(line.label, line.value)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.CenterEnd)
                    .fillMaxHeight(),
                trackPadding = listPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}

@Composable
private fun StatusLineRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
    }
}
