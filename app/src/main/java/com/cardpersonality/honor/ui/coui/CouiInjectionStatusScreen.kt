package com.cardpersonality.honor.ui.coui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.InjectionStatusShared
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** COUI subpage showing wallet hook / injection diagnostics moved off the Home status card. */
@Composable
fun CouiInjectionStatusScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pageColors = CouiPageDefaults.themeColors()
    val isDark = CouiTheme.isDark
    val listState = rememberLazyListState()
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(listState)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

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

    CouiScaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = pageColors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    BasicText(
                        text = "注入状态",
                        style = LocalCouiTextStyle.current,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                scrollBehavior = behavior,
                navigationIcon = {
                    CouiTopBarIconButton(
                        icon = CouiIcons.Filled.Back,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                },
            )
        },
    ) { innerPadding ->
        val rawPadding = remember(behavior.state, innerPadding, density) {
            behavior.state.contentPadding(innerPadding, density)
        }
        LazyColumn(
            state = listState,
            overscrollEffect = rememberCouiOverscrollEffect(),
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                start = rawPadding.calculateStartPadding(layoutDirection),
                top = rawPadding.calculateTopPadding(),
                end = rawPadding.calculateEndPadding(layoutDirection),
                bottom = rawPadding.calculateBottomPadding() + 32.dp,
            ),
        ) {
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

            val processes = status?.processes.orEmpty()
            if (processes.isNotEmpty()) {
                item(key = "coui_injection_processes") {
                    CouiGroup(title = "进程 ${processes.size}") {
                        processes.forEachIndexed { index, process ->
                            if (index > 0) {
                                CouiDivider()
                            }
                            val expanded = process.name in expandedProcesses
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (expanded) 90f else 0f,
                                label = "processChevron",
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedProcesses = if (expanded) {
                                            expandedProcesses - process.name
                                        } else {
                                            expandedProcesses + process.name
                                        }
                                    }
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
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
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
