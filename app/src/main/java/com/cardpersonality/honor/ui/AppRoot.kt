package com.cardpersonality.honor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.ui.theme.CardPersonalityTheme
import com.cardpersonality.honor.ui.theme.DesignSystem
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object ThemeSettings : AppRoute

    @Serializable
    data class Editor(
        val type: String,
        val id: String,
        val title: String,
        val subtitle: String = "",
        val appElementIds: List<String> = emptyList(),
        val walletPackage: String? = null,
        val faceUrl: String? = null,
    ) : AppRoute {
        fun toTarget(): EditorTarget = EditorTarget(
            key = CardKey(type, id),
            title = title,
            subtitle = subtitle,
            appElementIds = appElementIds,
            walletPackage = walletPackage,
            faceUrl = faceUrl,
        )

        companion object {
            fun fromTarget(target: EditorTarget): Editor = Editor(
                type = target.key.type,
                id = target.key.id,
                title = target.title,
                subtitle = target.subtitle,
                appElementIds = target.appElementIds,
                walletPackage = target.walletPackage,
                faceUrl = target.faceUrl,
            )
        }
    }
}

/**
 * Root composable of 药做卡面 (hosted by [com.cardpersonality.honor.MainActivity]).
 *
 * Uses Miuix's [NavDisplay] (`miuix-nav`) with continuous depth-driven transitions, configurable
 * predictive back & edge swipe-dismiss gestures, and hoisted tab/scroll state so returning from
 * the editor or Theme Settings preserves tab selection and scroll position.
 */
@Composable
fun CardPersonalityApp() {
    val ctx = LocalContext.current
    var homeSnapshot by remember { mutableStateOf<HomeSnapshot?>(null) }
    val homeListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val backStack = rememberNavBackStack<AppRoute>(AppRoute.Home)

    CardPersonalityTheme {
        val appearance = LocalAppAppearanceState.current

        fun popTop() {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }

        val rootBg = if (appearance.designSystem == DesignSystem.MATERIAL_EXPRESSIVE) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MiuixTheme.colorScheme.surface
        }

        val swipeDismissForSubpage = if (appearance.swipeBackEnabled) {
            NavSwipeDirection.LeftToRight
        } else {
            NavSwipeDirection.None
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBg),
        ) {
            NavDisplay(
                backStack = backStack,
                transition = NavTransitions.MiuixDefault,
                onBack = { popTop() },
            ) {
                entry<AppRoute.Home> {
                    val navTransition = LocalNavTransitionScope.current
                    MainShellScreen(
                        ctx = ctx,
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        onOpenEditor = { target ->
                            val route = AppRoute.Editor.fromTarget(target)
                            if (backStack.lastOrNull() != route) {
                                backStack.add(route)
                            }
                        },
                        onOpenThemeSettings = {
                            if (backStack.lastOrNull() != AppRoute.ThemeSettings) {
                                backStack.add(AppRoute.ThemeSettings)
                            }
                        },
                        homeSnapshot = homeSnapshot,
                        onSnapshot = { snapshot -> homeSnapshot = snapshot },
                        homeListState = homeListState,
                        aboutListState = aboutListState,
                        allowAutoRefresh = !navTransition.isRunning,
                    )
                }

                entry<AppRoute.ThemeSettings>(
                    swipeDismiss = swipeDismissForSubpage,
                ) {
                    // When predictive back is turned off, intercept standard back cleanly without predictive preview.
                    BackHandler(enabled = !appearance.predictiveBackEnabled && backStack.size > 1) {
                        popTop()
                    }
                    ThemeSettingsScreen(
                        onBack = { popTop() },
                    )
                }

                // Editor owns canvas drag/pinch gestures and has its own unsaved-changes BackHandler,
                // so edge swipe-dismiss is disabled here to prevent gesture conflicts.
                entry<AppRoute.Editor>(
                    swipeDismiss = NavSwipeDirection.None,
                ) { route ->
                    val target = remember(route) { route.toTarget() }
                    EditorScreen(
                        ctx = ctx,
                        target = target,
                        onDone = {
                            if (backStack.lastOrNull() == route) {
                                popTop()
                            }
                        },
                    )
                }
            }
        }
    }
}
