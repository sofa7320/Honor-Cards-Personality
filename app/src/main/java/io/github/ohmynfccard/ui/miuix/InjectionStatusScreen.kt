package io.github.ohmynfccard.ui.miuix

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.ui.InjectionStatusShared
import io.github.ohmynfccard.ui.components.MiuixSymbolIcon
import io.github.ohmynfccard.ui.components.collapseEnterTransition
import io.github.ohmynfccard.ui.components.collapseExitTransition
import io.github.ohmynfccard.ui.components.rememberExpandSetState
import io.github.ohmynfccard.ui.util.OppoEngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Miuix subpage showing wallet hook / injection diagnostics moved off the Home status card. */
@Composable
fun InjectionStatusScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val expandedProcesses = rememberExpandSetState()
    var snapshot by remember { mutableStateOf<InjectionStatusShared.InjectionStatusSnapshot?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reloadKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reloadKey) {
        snapshot = withContext(Dispatchers.IO) { InjectionStatusShared.loadSnapshot(ctx) }
    }
    val report = remember(snapshot) {
        snapshot?.let { InjectionStatusShared.describeSnapshot(it) }
    }

    MiuixSubpageScaffold(title = "注入状态", onBack = onBack) {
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

        val processes = snapshot?.processes.orEmpty()
        if (processes.isNotEmpty()) {
            item(key = "process_header") {
                SmallTitle("进程 ${processes.size}")
            }
            items(processes, key = { it.name }) { process ->
                val expanded = expandedProcesses.isExpanded(process.name)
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
                                .clickable { expandedProcesses.toggle(process.name) }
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
                            enter = collapseEnterTransition,
                            exit = collapseExitTransition,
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
