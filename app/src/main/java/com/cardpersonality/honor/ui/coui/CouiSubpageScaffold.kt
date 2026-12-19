package com.cardpersonality.honor.ui.coui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar

/**
 * Shared COUI subpage scaffold: large collapsing top bar with back button, overscroll LazyColumn,
 * and an optional overlay slot (dialogs) emitted alongside the Scaffold.
 */
@Composable
internal fun CouiSubpageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val listState = rememberLazyListState()
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(listState)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    CouiScaffold(
        modifier = modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = pageColors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    BasicText(
                        text = title,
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
            content()
        }
    }
    overlay()
}
