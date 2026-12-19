package com.cardpersonality.honor.ui.coui

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.editor.EditorTarget
import com.cardpersonality.honor.ui.HomeSnapshot
import com.cardpersonality.honor.ui.components.miuixTransitionBlur
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar as CouiNavigationBar
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarDefaults

/**
 * COUI root shell hosting ColorOS 17 bottom navigation bar (`NavigationBar` on API 34+,
 * docked COUI surface fallback on API 31-33) separating:
 * - Tab 0 ("卡面"): card face list and per-type defaults ([CouiHomeScreen])
 * - Tab 1 ("关于"): theme settings, diagnostics, wallet support, and credits ([CouiAboutTabContent])
 */
@Composable
fun CouiMainShellScreen(
    ctx: Context,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenEditor: (EditorTarget) -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenOpenSource: () -> Unit,
    onOpenInjectionStatus: () -> Unit,
    homeSnapshot: HomeSnapshot?,
    onSnapshot: (HomeSnapshot) -> Unit,
    homeListState: LazyListState,
    aboutListState: LazyListState,
    allowAutoRefresh: Boolean,
) {
    val pageColors = CouiPageDefaults.themeColors()
    // Hoist scroll behavior above Crossfade so switching tabs preserves the collapsed title state.
    val homeScrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(homeListState)
    val items = listOf(
        CouiNavigationItem(
            title = "卡面",
            icon = CouiIcons.Outlined.Album,
            selectedIcon = CouiIcons.Filled.Album,
        ),
        CouiNavigationItem(
            title = "关于",
            icon = CouiIcons.Outlined.Info,
            selectedIcon = CouiIcons.Filled.Info,
        ),
    )

    CouiScaffold(
        containerColor = pageColors.background,
        bottomBar = {
            if (Build.VERSION.SDK_INT >= 34) {
                val renderer = remember { runCatching { CouiFloatingRenderer() }.getOrNull() }
                if (renderer != null) {
                    CouiNavigationBar(
                        renderer = renderer,
                        items = items,
                        selectedIndex = selectedTab.coerceIn(0, items.lastIndex),
                        onSelection = onSelectTab,
                    )
                } else {
                    CouiDockedBottomBar(
                        items = items,
                        selectedIndex = selectedTab.coerceIn(0, items.lastIndex),
                        onSelection = onSelectTab,
                    )
                }
            } else {
                CouiDockedBottomBar(
                    items = items,
                    selectedIndex = selectedTab.coerceIn(0, items.lastIndex),
                    onSelection = onSelectTab,
                )
            }
        },
    ) { outerPadding ->
        val bottomPad: Dp = outerPadding.calculateBottomPadding()
        val transitionBlur = remember { Animatable(0f) }
        var lastTab by remember { mutableIntStateOf(selectedTab) }
        LaunchedEffect(selectedTab) {
            if (lastTab != selectedTab) {
                lastTab = selectedTab
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    transitionBlur.snapTo(3.5f)
                    transitionBlur.animateTo(
                        0f,
                        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .miuixTransitionBlur { transitionBlur.value },
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(220)) { w -> dir * (w / 5) } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { w -> -dir * (w / 6) } + fadeOut(tween(160)),
                        )
                },
                modifier = Modifier.fillMaxSize(),
                label = "couiMainTabAnimatedContent",
            ) { tab ->
                if (tab == 0) {
                    CouiHomeScreen(
                        ctx = ctx,
                        onOpenEditor = onOpenEditor,
                        initialSnapshot = homeSnapshot,
                        onSnapshot = onSnapshot,
                        listState = homeListState,
                        scrollBehavior = homeScrollBehavior,
                        allowAutoRefresh = allowAutoRefresh,
                        bottomContentPadding = bottomPad,
                    )
                } else {
                    CouiAboutTabContent(
                        ctx = ctx,
                        onOpenThemeSettings = onOpenThemeSettings,
                        onOpenOpenSource = onOpenOpenSource,
                        onOpenInjectionStatus = onOpenInjectionStatus,
                        listState = aboutListState,
                        bottomContentPadding = bottomPad,
                    )
                }
            }
        }
    }
}

@Composable
private fun CouiDockedBottomBar(
    items: List<CouiNavigationItem>,
    selectedIndex: Int,
    onSelection: (Int) -> Unit,
) {
    val scheme = CouiTheme.colorScheme
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surface),
    ) {
        CouiDivider(startIndent = 0.dp, endIndent = 0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = navBottom)
                .height(60.dp)
                .padding(horizontal = 24.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val tint = if (selected) scheme.accentOnSurface else scheme.onSurfaceVariant
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CouiCapsuleShape)
                        .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = true)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelection(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        CouiIcon(
                            modifier = Modifier.size(22.dp),
                            imageVector = if (selected) item.selectedIcon else item.icon,
                            contentDescription = null,
                            tint = tint,
                        )
                        CouiText(
                            text = item.title,
                            kind = CouiTextKind.GroupTitle,
                            color = tint,
                        )
                    }
                }
            }
        }
    }
}
