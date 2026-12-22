package io.github.ohmynfccard.ui.coui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.ui.InjectionStatusShared
import io.github.ohmynfccard.ui.components.collapseEnterTransition
import io.github.ohmynfccard.ui.components.collapseExitTransition
import io.github.ohmynfccard.ui.components.rememberExpandSetState
import io.github.ohmynfccard.ui.util.OppoEngineStatus
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** COUI subpage showing wallet hook / injection diagnostics moved off the Home status card. */
@Composable
fun CouiInjectionStatusScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pageColors = CouiPageDefaults.themeColors()
    val isDark = CouiTheme.isDark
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

    CouiSubpageScaffold(title = "注入状态", onBack = onBack) {
        item(key = "coui_injection_status") {
            CouiGroup(title = "状态") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (report == null) {
                        CouiText(
                            text = "正在读取注入状态...",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    } else {
                        CouiText(
                            text = report.title,
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                        CouiText(
                            text = report.summary,
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                        report.warning?.let { warning ->
                            CouiText(
                                text = warning,
                                kind = CouiTextKind.ItemSummary,
                                color = if (isDark) CouiColor.Night.RED else CouiColor.Day.RED,
                            )
                        }
                        report.lines.forEach { line ->
                            InjectionLineRow(line.label, line.value)
                        }
                    }
                }
            }
        }

        val processes = snapshot?.processes.orEmpty()
        if (processes.isNotEmpty()) {
            item(key = "coui_injection_processes") {
                CouiGroup(title = "进程 ${processes.size}") {
                    processes.forEachIndexed { index, process ->
                        if (index > 0) {
                            CouiDivider()
                        }
                        val expanded = expandedProcesses.isExpanded(process.name)
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (expanded) 90f else 0f,
                            label = "processChevron",
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedProcesses.toggle(process.name) }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    CouiText(
                                        text = process.name,
                                        kind = CouiTextKind.ItemTitle,
                                        color = pageColors.title,
                                    )
                                    CouiText(
                                        text = InjectionStatusShared.processSummary(process),
                                        kind = CouiTextKind.ItemSummary,
                                        color = pageColors.summary,
                                    )
                                }
                                CouiIcon(
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .rotate(chevronRotation)
                                        .size(18.dp),
                                    imageVector = CouiIcons.Filled.Next,
                                    contentDescription = if (expanded) "收起进程详情" else "展开进程详情",
                                    tint = pageColors.summary,
                                )
                            }
                            AnimatedVisibility(
                                visible = expanded,
                                enter = collapseEnterTransition,
                                exit = collapseExitTransition,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    InjectionStatusShared.processLines(process).forEach { line ->
                                        InjectionLineRow(line.label, line.value)
                                    }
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
private fun InjectionLineRow(label: String, value: String) {
    val pageColors = CouiPageDefaults.themeColors()
    Row(modifier = Modifier.fillMaxWidth()) {
        CouiText(
            text = label,
            kind = CouiTextKind.GroupFooter,
            color = pageColors.summary,
            modifier = Modifier.width(104.dp),
        )
        CouiText(
            text = value,
            kind = CouiTextKind.GroupFooter,
            color = pageColors.title,
            modifier = Modifier.weight(1f),
        )
    }
}
