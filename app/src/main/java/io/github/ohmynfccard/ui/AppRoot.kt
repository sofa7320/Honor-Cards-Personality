package io.github.ohmynfccard.ui

import io.github.ohmynfccard.ui.editor.EditorTarget
import io.github.ohmynfccard.ui.miuix.MainShellScreen

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.ohmynfccard.EditorActivity
import io.github.ohmynfccard.FaceTypefaces
import io.github.ohmynfccard.InjectionStatusActivity
import io.github.ohmynfccard.OpenSourceActivity
import io.github.ohmynfccard.ThemeSettingsActivity
import io.github.ohmynfccard.ui.coui.CouiMainShellScreen
import io.github.ohmynfccard.ui.theme.AppAppearanceStore
import io.github.ohmynfccard.ui.theme.OhMyNfcCardTheme
import io.github.ohmynfccard.ui.theme.LocalAppAppearanceState
import io.github.ohmynfccard.ui.theme.LocalResolvedUiStyle
import io.github.ohmynfccard.ui.theme.ResolvedUiStyle
import com.itos.coui.layout.CouiPageDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Dual-theme root composable of 药做卡面 (hosted by [io.github.ohmynfccard.MainActivity]).
 *
 * Switches between Miuix and COUI-Kit 17.0.1 based on wallet auto-detection or user preference,
 * while keeping subpages (`ThemeSettingsActivity`, `OpenSourceActivity`, `EditorActivity`) as
 * dedicated Activities for native `TYPE_CROSS_ACTIVITY` / `TYPE_RETURN_TO_HOME` predictive back.
 */
@Composable
fun OhMyNfcCardApp() {
    val ctx = LocalContext.current
    var homeSnapshot by remember { mutableStateOf<HomeSnapshot?>(null) }
    val miuixHomeListState = rememberLazyListState()
    val couiHomeListState = rememberLazyListState()
    val miuixAboutListState = rememberLazyListState()
    val couiAboutListState = rememberLazyListState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val appAppearance = remember(ctx) { AppAppearanceStore.get(ctx) }
    var lastSyncedStyle by remember { mutableStateOf(appAppearance.resolvedUiStyle) }

    // Mirror scroll offsets ONCE per UI style change while keeping distinct LazyListState
    // instances so AnimatedContent crossfade never double-attaches one state to two LazyColumns.
    LaunchedEffect(appAppearance.resolvedUiStyle) {
        val target = appAppearance.resolvedUiStyle
        if (lastSyncedStyle != target) {
            val (srcHome, dstHome) = if (target == ResolvedUiStyle.COUI) {
                miuixHomeListState to couiHomeListState
            } else {
                couiHomeListState to miuixHomeListState
            }
            val (srcAbout, dstAbout) = if (target == ResolvedUiStyle.COUI) {
                miuixAboutListState to couiAboutListState
            } else {
                couiAboutListState to miuixAboutListState
            }
            try {
                dstHome.scrollToItem(
                    srcHome.firstVisibleItemIndex,
                    srcHome.firstVisibleItemScrollOffset,
                )
            } catch (_: Throwable) {
            }
            try {
                dstAbout.scrollToItem(
                    srcAbout.firstVisibleItemIndex,
                    srcAbout.firstVisibleItemScrollOffset,
                )
            } catch (_: Throwable) {
            }
            lastSyncedStyle = target
        }
    }

    // Pre-warm system font resolution off the main thread so opening the Editor after cold start
    // does not stutter while scanning/resolving CJK & Latin font families.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                FaceTypefaces.BUILT_IN_FAMILIES
                FaceTypefaces.resolve(null, null, 700, false)
            } catch (_: Throwable) {
            }
        }
    }

    OhMyNfcCardTheme {
        val appearance = LocalAppAppearanceState.current
        val resolvedStyle = LocalResolvedUiStyle.current
        if (!appearance.predictiveBackEnabled) {
            BackHandler(enabled = true) {
                (ctx as? Activity)?.finish()
            }
        }

        val rootBg = if (resolvedStyle == ResolvedUiStyle.COUI) {
            CouiPageDefaults.themeColors().background
        } else {
            MiuixTheme.colorScheme.surface
        }

        val openEditor: (EditorTarget) -> Unit = { target ->
            ctx.startActivity(
                EditorActivity.createIntent(ctx, target)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        val openThemeSettings: () -> Unit = { ctx.launchSubpage(ThemeSettingsActivity::class.java) }
        val openOpenSource: () -> Unit = { ctx.launchSubpage(OpenSourceActivity::class.java) }
        val openInjectionStatus: () -> Unit = {
            ctx.launchSubpage(InjectionStatusActivity::class.java)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBg),
        ) {
            if (resolvedStyle == ResolvedUiStyle.COUI) {
                CouiMainShellScreen(
                    ctx = ctx,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onOpenEditor = openEditor,
                    onOpenThemeSettings = openThemeSettings,
                    onOpenOpenSource = openOpenSource,
                    onOpenInjectionStatus = openInjectionStatus,
                    homeSnapshot = homeSnapshot,
                    onSnapshot = { snapshot -> homeSnapshot = snapshot },
                    homeListState = couiHomeListState,
                    aboutListState = couiAboutListState,
                    allowAutoRefresh = true,
                )
            } else {
                MainShellScreen(
                    ctx = ctx,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onOpenEditor = openEditor,
                    onOpenThemeSettings = openThemeSettings,
                    onOpenOpenSource = openOpenSource,
                    onOpenInjectionStatus = openInjectionStatus,
                    homeSnapshot = homeSnapshot,
                    onSnapshot = { snapshot -> homeSnapshot = snapshot },
                    homeListState = miuixHomeListState,
                    aboutListState = miuixAboutListState,
                    allowAutoRefresh = true,
                )
            }
        }
    }
}

/** Launches a single-top subpage Activity so repeated taps reuse the existing instance. */
private fun Context.launchSubpage(activityClass: Class<*>) {
    startActivity(
        Intent(this, activityClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}
