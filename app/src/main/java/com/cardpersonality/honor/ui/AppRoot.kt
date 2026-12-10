package com.cardpersonality.honor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.ui.theme.CardPersonalityTheme
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navDirectionalTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object ThemeSettings : AppRoute

    @Serializable
    data object OpenSource : AppRoute

    // Property is named `cardType` (not `type`) to avoid colliding with kotlinx.serialization's
    // polymorphic `"type"` class discriminator during onSaveInstanceState.
    @Serializable
    data class Editor(
        val cardType: String,
        val id: String,
        val title: String,
        val subtitle: String = "",
        val appElementIds: List<String> = emptyList(),
        val walletPackage: String? = null,
        val faceUrl: String? = null,
    ) : AppRoute {
        fun toTarget(): EditorTarget = EditorTarget(
            key = CardKey(cardType, id),
            title = title,
            subtitle = subtitle,
            appElementIds = appElementIds,
            walletPackage = walletPackage,
            faceUrl = faceUrl,
        )

        companion object {
            fun fromTarget(target: EditorTarget): Editor = Editor(
                cardType = target.key.type,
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
 * Pure Miuix root composable of 药做卡面 (hosted by [com.cardpersonality.honor.MainActivity]).
 *
 * Uses Miuix's [NavDisplay] (`miuix-nav`) with continuous depth-driven transitions,
 * system-independent predictive back edge gesture support, edge swipe-dismiss, and hoisted
 * tab/scroll state so returning from subpages preserves tab selection and scroll position.
 */
@Composable
fun CardPersonalityApp() {
    val ctx = LocalContext.current
    var homeSnapshot by remember { mutableStateOf<HomeSnapshot?>(null) }
    val homeListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val backStack = rememberNavBackStack<AppRoute>(AppRoute.Home)

    // Pre-warm system font resolution off the main thread so opening the Editor after cold start
    // does not stutter while scanning/resolving CJK & Latin font families.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching {
                FaceTypefaces.BUILT_IN_FAMILIES
                FaceTypefaces.resolve(null, null, 700, false)
            }
        }
    }

    CardPersonalityTheme {
        val appearance = LocalAppAppearanceState.current

        fun popTop() {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }

        val swipeDismissForSubpage = if (appearance.swipeBackEnabled) {
            NavSwipeDirection.LeftToRight
        } else {
            NavSwipeDirection.None
        }

        val predictiveEnabled = appearance.predictiveBackEnabled
        val navTransition = remember(predictiveEnabled) {
            if (!predictiveEnabled) {
                NavTransitions.MiuixDefault
            } else {
                val standardDecelerate = CubicBezierEasing(0f, 0f, 0f, 1f)
                val commitExitEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                val predictivePop = navGraphicsTransition(
                    dismissDirection = NavSwipeDirection.LeftToRight,
                    scrim = { scope ->
                        if (scope.relativeDepth > 0f) {
                            0.18f * scope.relativeDepth.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    },
                ) { scope ->
                    val d = scope.relativeDepth
                    val gesture = scope.gesture
                    val isEdgePredictive = gesture != null && gesture.swipeEdge != NavSwipeEdge.None
                    if (!isEdgePredictive) {
                        val w = scope.layoutSize.width.toFloat()
                        val isRtl = scope.layoutDirection == LayoutDirection.Rtl
                        translationX = if (d <= 0f) {
                            ((if (isRtl) -1f else 1f) * (-d).coerceIn(0f, 1f) * w).roundToInt().toFloat()
                        } else {
                            ((if (isRtl) 1f else -1f) * 0.25f * d.coerceIn(0f, 1f) * w).roundToInt().toFloat()
                        }
                    } else if (d <= 0f) {
                        // Official Android Predictive Back Motion Spec:
                        // Decelerate easing, 90% min scale, 8dp opposite-edge margin X-shift,
                        // Y-shift clamped inside 8dp margin, rounded corners + elevation, strictly
                        // opaque (alpha = 1f) sliding out on commit without ghosting bleed-through.
                        val rawP = (-d).coerceIn(0f, 1f)
                        val eased = standardDecelerate.transform(rawP)
                        val s = 1f - 0.10f * eased
                        scaleX = s
                        scaleY = s

                        val w = scope.layoutSize.width.toFloat()
                        val h = scope.layoutSize.height.toFloat()
                        val margin8Px = with(scope.density) { 8.dp.toPx() }
                        val maxXShift = (w * 0.05f - margin8Px).coerceAtLeast(0f)
                        val maxYShift = (h * 0.05f - margin8Px).coerceAtLeast(0f)
                        val edgeSign = if (gesture.swipeEdge == NavSwipeEdge.Right) -1f else 1f

                        val dyNorm = if (h > 0f) {
                            ((gesture.touchY - gesture.initialTouchY) / (h * 0.40f)).coerceIn(-1f, 1f)
                        } else {
                            0f
                        }
                        translationY = dyNorm * maxYShift * eased

                        val settle = scope.settle
                        val commitExtraX = if (settle?.phase == NavSettlePhase.Commit) {
                            val t = commitExitEasing.transform((settle.elapsedMillis / 220f).coerceIn(0f, 1f))
                            w * 1.05f * t
                        } else {
                            0f
                        }
                        translationX = edgeSign * (maxXShift * eased + commitExtraX)

                        val radiusPx = with(scope.density) {
                            (28.dp * (rawP / 0.22f).coerceIn(0f, 1f)).toPx()
                        }
                        if (radiusPx > 0.5f) {
                            shape = RoundedCornerShape(radiusPx)
                            clip = true
                            shadowElevation = with(scope.density) { (12.dp * eased).toPx() }
                        }
                        alpha = 1f
                    } else {
                        val cover = d.coerceIn(0f, 1f)
                        val underScale = 0.96f + 0.04f * (1f - cover)
                        scaleX = underScale
                        scaleY = underScale
                        alpha = 1f
                    }
                }
                navDirectionalTransition(
                    push = NavTransitions.MiuixDefault,
                    pop = NavTransitions.MiuixDefault,
                    predictivePop = predictivePop,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            NavDisplay(
                backStack = backStack,
                transition = navTransition,
                onBack = { popTop() },
            ) {
                entry<AppRoute.Home> {
                    val navTransitionScope = LocalNavTransitionScope.current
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
                        onOpenOpenSource = {
                            if (backStack.lastOrNull() != AppRoute.OpenSource) {
                                backStack.add(AppRoute.OpenSource)
                            }
                        },
                        homeSnapshot = homeSnapshot,
                        onSnapshot = { snapshot -> homeSnapshot = snapshot },
                        homeListState = homeListState,
                        aboutListState = aboutListState,
                        allowAutoRefresh = !navTransitionScope.isRunning,
                    )
                }

                entry<AppRoute.ThemeSettings>(
                    swipeDismiss = swipeDismissForSubpage,
                ) {
                    BackHandler(enabled = !appearance.predictiveBackEnabled && backStack.size > 1) {
                        popTop()
                    }
                    ThemeSettingsScreen(
                        onBack = { popTop() },
                    )
                }

                entry<AppRoute.OpenSource>(
                    swipeDismiss = swipeDismissForSubpage,
                ) {
                    BackHandler(enabled = !appearance.predictiveBackEnabled && backStack.size > 1) {
                        popTop()
                    }
                    OpenSourceScreen(
                        onBack = { popTop() },
                    )
                }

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
