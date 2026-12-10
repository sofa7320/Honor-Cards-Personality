package com.cardpersonality.honor.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.cardpersonality.honor.ui.util.EditorPrefs
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

enum class AppThemeMode(val label: String, val miuixMode: ColorSchemeMode) {
    SYSTEM("跟随系统", ColorSchemeMode.System),
    LIGHT("浅色", ColorSchemeMode.Light),
    DARK("深色", ColorSchemeMode.Dark),
}

enum class AppBottomBarStyle(val label: String) {
    NORMAL("普通底栏"),
    FLOATING("悬浮底栏"),
    LIQUID_GLASS("液态玻璃底栏"),
}

@Stable
class AppAppearanceState(private val ctx: Context) {
    var themeMode by mutableStateOf(AppThemeMode.entries[EditorPrefs.getThemeModeIndex(ctx)])
        private set

    var miuixBlurEnabled by mutableStateOf(EditorPrefs.isMiuixBlurEnabled(ctx))
        private set

    var bottomBarStyle by mutableStateOf(AppBottomBarStyle.entries[EditorPrefs.getBottomBarStyleIndex(ctx)])
        private set

    val miuixFloatingBottomBar: Boolean
        get() = bottomBarStyle == AppBottomBarStyle.FLOATING

    val liquidGlassBottomBar: Boolean
        get() = bottomBarStyle == AppBottomBarStyle.LIQUID_GLASS

    var predictiveBackEnabled by mutableStateOf(EditorPrefs.isPredictiveBackEnabled(ctx))
        private set

    var swipeBackEnabled by mutableStateOf(EditorPrefs.isSwipeBackEnabled(ctx))
        private set

    var uiScale by mutableFloatStateOf(EditorPrefs.getUiScale(ctx))
        private set

    fun updateThemeMode(value: AppThemeMode) {
        if (themeMode != value) {
            themeMode = value
            EditorPrefs.setThemeModeIndex(ctx, value.ordinal)
        }
    }

    fun updateMiuixBlurEnabled(value: Boolean) {
        if (miuixBlurEnabled != value) {
            miuixBlurEnabled = value
            EditorPrefs.setMiuixBlurEnabled(ctx, value)
        }
    }

    fun updateBottomBarStyle(value: AppBottomBarStyle) {
        if (bottomBarStyle != value) {
            bottomBarStyle = value
            EditorPrefs.setBottomBarStyleIndex(ctx, value.ordinal)
        }
    }

    fun updatePredictiveBackEnabled(value: Boolean) {
        if (predictiveBackEnabled != value) {
            predictiveBackEnabled = value
            EditorPrefs.setPredictiveBackEnabled(ctx, value)
        }
    }

    fun updateSwipeBackEnabled(value: Boolean) {
        if (swipeBackEnabled != value) {
            swipeBackEnabled = value
            EditorPrefs.setSwipeBackEnabled(ctx, value)
        }
    }

    fun updateUiScale(value: Float) {
        val clamped = value.coerceIn(0.75f, 1.15f)
        if (uiScale != clamped) {
            uiScale = clamped
            EditorPrefs.setUiScale(ctx, clamped)
        }
    }
}

val LocalAppAppearanceState = staticCompositionLocalOf<AppAppearanceState> {
    error("LocalAppAppearanceState not provided")
}

/**
 * Process-wide singleton holder for [AppAppearanceState] so subpage Activities
 * (`ThemeSettingsActivity`, `OpenSourceActivity`, `EditorActivity`) and `MainActivity`
 * share live Compose state immediately when appearance settings change.
 */
object AppAppearanceStore {
    @Volatile
    private var instance: AppAppearanceState? = null

    fun get(ctx: Context): AppAppearanceState {
        return instance ?: synchronized(this) {
            instance ?: AppAppearanceState(ctx.applicationContext).also { instance = it }
        }
    }
}

/**
 * Applies the initial window background color matching the active light/dark theme before
 * `setContent` so Activity open/close and predictive-back transitions never flash white.
 */
fun applyInitialWindowBackground(activity: Activity) {
    val state = AppAppearanceStore.get(activity)
    val isDark = when (state.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> {
            val nightMask = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            nightMask == Configuration.UI_MODE_NIGHT_YES
        }
    }
    val argb = if (isDark) 0xFF000000.toInt() else 0xFFF7F7F7.toInt()
    activity.window?.setBackgroundDrawable(ColorDrawable(argb))
}

/**
 * Pure Miuix theme wrapper for 药做卡面.
 * Supports System / Light / Dark modes (strictly no Monet dynamic colors), global UI scaling,
 * and automatic system bar icon contrast synchronization.
 */
@Composable
fun CardPersonalityTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val appearanceState = remember(ctx) { AppAppearanceStore.get(ctx) }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, appearanceState.uiScale) {
        Density(baseDensity.density * appearanceState.uiScale, baseDensity.fontScale)
    }

    val controller = remember(appearanceState.themeMode) {
        ThemeController(colorSchemeMode = appearanceState.themeMode.miuixMode)
    }

    CompositionLocalProvider(
        LocalAppAppearanceState provides appearanceState,
        LocalDensity provides scaledDensity,
    ) {
        MiuixTheme(controller = controller) {
            val surface = MiuixTheme.colorScheme.surface
            val isLight = surface.luminance() > 0.5f
            SyncSystemBarContrast(isLight = isLight, surfaceArgb = surface.toArgb())
            content()
        }
    }
}

@Composable
private fun SyncSystemBarContrast(isLight: Boolean, surfaceArgb: Int) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            activity.window?.setBackgroundDrawable(ColorDrawable(surfaceArgb))
            val insetsController = WindowCompat.getInsetsController(activity.window, view)
            insetsController.isAppearanceLightStatusBars = isLight
            insetsController.isAppearanceLightNavigationBars = isLight
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
