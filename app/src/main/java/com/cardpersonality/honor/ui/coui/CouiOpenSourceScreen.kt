package com.cardpersonality.honor.ui.coui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.OPEN_SOURCE_ENTRIES
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar

/** COUI-Kit Open-source acknowledgments screen. */
@Composable
fun CouiOpenSourceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pageColors = CouiPageDefaults.themeColors()
    val listState = rememberLazyListState()
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(listState)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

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

    CouiScaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = pageColors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    BasicText(
                        text = "开源支持",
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
            item(key = "coui_opensource_list") {
                val isMulti = OPEN_SOURCE_ENTRIES.size > 1
                CouiGroup {
                    OPEN_SOURCE_ENTRIES.forEachIndexed { index, entry ->
                        if (index > 0) {
                            CouiDivider()
                        }
                        CouiSettingsArrowRow(
                            title = entry.name,
                            summary = entry.summary,
                            isFirst = index == 0,
                            isLast = index == OPEN_SOURCE_ENTRIES.lastIndex,
                            isMultiItem = isMulti,
                            onClick = { openUrl(entry.url) },
                        )
                    }
                }
            }
        }
    }
}
