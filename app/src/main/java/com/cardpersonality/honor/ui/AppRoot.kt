package com.cardpersonality.honor.ui

import android.app.Activity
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
import com.cardpersonality.honor.EditorActivity
import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.OpenSourceActivity
import com.cardpersonality.honor.ThemeSettingsActivity
import com.cardpersonality.honor.ui.theme.CardPersonalityTheme
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Pure Miuix root composable of 药做卡面 (hosted by [com.cardpersonality.honor.MainActivity]).
 *
 * Subpages (`ThemeSettingsActivity`, `OpenSourceActivity`, `EditorActivity`) run as dedicated
 * Android Activities so system edge back uses native `TYPE_CROSS_ACTIVITY` and `MainActivity`
 * back-to-home uses native `TYPE_RETURN_TO_HOME` predictive-back animations with the OS indicator.
 */
@Composable
fun CardPersonalityApp() {
    val ctx = LocalContext.current
    var homeSnapshot by remember { mutableStateOf<HomeSnapshot?>(null) }
    val homeListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()
    var selectedTab by remember { mutableIntStateOf(0) }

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
        if (!appearance.predictiveBackEnabled) {
            BackHandler(enabled = true) {
                (ctx as? Activity)?.finish()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            MainShellScreen(
                ctx = ctx,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onOpenEditor = { target ->
                    ctx.startActivity(
                        EditorActivity.createIntent(ctx, target)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                },
                onOpenThemeSettings = {
                    ctx.startActivity(
                        Intent(ctx, ThemeSettingsActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                },
                onOpenOpenSource = {
                    ctx.startActivity(
                        Intent(ctx, OpenSourceActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                },
                homeSnapshot = homeSnapshot,
                onSnapshot = { snapshot -> homeSnapshot = snapshot },
                homeListState = homeListState,
                aboutListState = aboutListState,
                allowAutoRefresh = true,
            )
        }
    }
}
