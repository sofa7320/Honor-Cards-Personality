package com.cardpersonality.honor.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.cardpersonality.honor.data.WalletScope
import com.cardpersonality.honor.ui.WalletProbe
import com.cardpersonality.honor.ui.components.miuixTransitionBlur
import com.cardpersonality.honor.ui.util.EditorPrefs
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.theme.CouiPresets
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiDarkTheme
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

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

enum class AppUiStyle(val label: String) {
    AUTO("自动"),
    MIUIX("Miuix"),
    COUI("COUI"),
}

enum class ResolvedUiStyle(val displayName: String) {
    MIUIX("Miuix"),
    COUI("COUI"),
}

enum class MiuixBgEffectVariant(val label: String, val isOs3: Boolean) {
    OS2("OS2", false),
    OS3("OS3", true),
}

private fun isPackageInstalled(ctx: Context, packageName: String): Boolean {
    return try {
        @Suppress("DEPRECATION")
        ctx.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: Throwable) {
        false
    }
}

/**
 * Resolves the default UI design system by inspecting installed / active wallets:
 * - OPPO family (`WalletScope.OPPO_PACKAGES`): defaults to COUI (on API 31+)
 * - Honor / Xiaomi / unknown: defaults to Miuix
 * - Below Android 12 (API 31): COUI-Kit requires minSdk 31, so always falls back to Miuix.
 */
fun detectDefaultUiStyle(ctx: Context): ResolvedUiStyle {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return ResolvedUiStyle.MIUIX
    val hasOppo = WalletScope.OPPO_PACKAGES.any { isPackageInstalled(ctx, it) }
    if (!hasOppo) return ResolvedUiStyle.MIUIX
    val hasHonor = isPackageInstalled(ctx, WalletScope.HONOR)
    val hasXiaomi = isPackageInstalled(ctx, WalletScope.XIAOMI)
    if (!hasHonor && !hasXiaomi) return ResolvedUiStyle.COUI
    val activeWallet = runCatching { WalletProbe.query(ctx)?.activeWalletPackage }.getOrNull()
    return if (activeWallet != null && WalletScope.isOppo(activeWallet)) {
        ResolvedUiStyle.COUI
    } else {
        ResolvedUiStyle.MIUIX
    }
}

@Stable
class AppAppearanceState(private val ctx: Context) {
    var themeMode by mutableStateOf(AppThemeMode.entries[EditorPrefs.getThemeModeIndex(ctx)])
        private set

    var uiStyle by mutableStateOf(AppUiStyle.entries[EditorPrefs.getUiStyleIndex(ctx)])
        private set

    val couiSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val detectedAutoStyle: ResolvedUiStyle = detectDefaultUiStyle(ctx)

    val resolvedUiStyle: ResolvedUiStyle
        get() = if (!couiSupported) {
            ResolvedUiStyle.MIUIX
        } else {
            when (uiStyle) {
                AppUiStyle.AUTO -> detectedAutoStyle
                AppUiStyle.MIUIX -> ResolvedUiStyle.MIUIX
                AppUiStyle.COUI -> ResolvedUiStyle.COUI
            }
        }

    var miuixBlurEnabled by mutableStateOf(EditorPrefs.isMiuixBlurEnabled(ctx))
        private set

    var miuixGlassEnabled by mutableStateOf(EditorPrefs.isMiuixGlassEnabled(ctx))
        private set

    var miuixMonetEnabled by mutableStateOf(EditorPrefs.isMiuixMonetEnabled(ctx))
        private set

    var miuixKeyColor by mutableStateOf(EditorPrefs.getMiuixKeyColor(ctx))
        private set

    var miuixPaletteStyle by mutableStateOf(
        runCatching { ThemePaletteStyle.valueOf(EditorPrefs.getMiuixPaletteStyle(ctx)) }
            .getOrDefault(ThemePaletteStyle.TonalSpot),
    )
        private set

    var miuixColorSpec by mutableStateOf(
        runCatching { ThemeColorSpec.valueOf(EditorPrefs.getMiuixColorSpec(ctx)) }
            .getOrDefault(ThemeColorSpec.Spec2025),
    )
        private set

    var miuixPureBlack by mutableStateOf(EditorPrefs.isMiuixPureBlack(ctx))
        private set

    var miuixBgEffectVariant by mutableStateOf(
        MiuixBgEffectVariant.entries[EditorPrefs.getMiuixBgEffectVariantIndex(ctx)],
    )
        private set

    var miuixBgEffectFullScreen by mutableStateOf(EditorPrefs.isMiuixBgEffectFullScreen(ctx))
        private set

    var couiContourGlowEnabled by mutableStateOf(EditorPrefs.isCouiContourGlowEnabled(ctx))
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

    fun updateUiStyle(value: AppUiStyle) {
        val target = if (!couiSupported && value == AppUiStyle.COUI) AppUiStyle.MIUIX else value
        if (uiStyle != target) {
            uiStyle = target
            EditorPrefs.setUiStyleIndex(ctx, target.ordinal)
        }
    }

    fun updateMiuixBlurEnabled(value: Boolean) {
        if (miuixBlurEnabled != value) {
            miuixBlurEnabled = value
            EditorPrefs.setMiuixBlurEnabled(ctx, value)
        }
    }

    fun updateMiuixGlassEnabled(value: Boolean) {
        if (miuixGlassEnabled != value) {
            miuixGlassEnabled = value
            EditorPrefs.setMiuixGlassEnabled(ctx, value)
        }
    }

    fun updateMiuixMonetEnabled(value: Boolean) {
        if (miuixMonetEnabled != value) {
            miuixMonetEnabled = value
            EditorPrefs.setMiuixMonetEnabled(ctx, value)
        }
    }

    fun updateMiuixKeyColor(value: Int) {
        if (miuixKeyColor != value) {
            miuixKeyColor = value
            EditorPrefs.setMiuixKeyColor(ctx, value)
        }
    }

    fun updateMiuixPaletteStyle(value: ThemePaletteStyle) {
        if (miuixPaletteStyle != value) {
            miuixPaletteStyle = value
            EditorPrefs.setMiuixPaletteStyle(ctx, value.name)
        }
    }

    fun updateMiuixColorSpec(value: ThemeColorSpec) {
        if (miuixColorSpec != value) {
            miuixColorSpec = value
            EditorPrefs.setMiuixColorSpec(ctx, value.name)
        }
    }

    fun updateMiuixPureBlack(value: Boolean) {
        if (miuixPureBlack != value) {
            miuixPureBlack = value
            EditorPrefs.setMiuixPureBlack(ctx, value)
        }
    }

    fun updateMiuixBgEffectVariant(value: MiuixBgEffectVariant) {
        if (miuixBgEffectVariant != value) {
            miuixBgEffectVariant = value
            EditorPrefs.setMiuixBgEffectVariantIndex(ctx, value.ordinal)
        }
    }

    fun updateMiuixBgEffectFullScreen(value: Boolean) {
        if (miuixBgEffectFullScreen != value) {
            miuixBgEffectFullScreen = value
            EditorPrefs.setMiuixBgEffectFullScreen(ctx, value)
        }
    }

    fun updateCouiContourGlowEnabled(value: Boolean) {
        if (couiContourGlowEnabled != value) {
            couiContourGlowEnabled = value
            EditorPrefs.setCouiContourGlowEnabled(ctx, value)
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

val LocalResolvedUiStyle = staticCompositionLocalOf {
    ResolvedUiStyle.MIUIX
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
 * Applies the initial window background color matching the active light/dark & UI theme before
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
    val argb = when (state.resolvedUiStyle) {
        ResolvedUiStyle.COUI -> if (isDark) CouiPresets.Dark.background.toArgb() else CouiPresets.Light.background.toArgb()
        ResolvedUiStyle.MIUIX -> if (isDark) 0xFF000000.toInt() else 0xFFF7F7F7.toInt()
    }
    activity.window?.setBackgroundDrawable(ColorDrawable(argb))
}

@Composable
fun rememberAppMiuixController(appearance: AppAppearanceState, dark: Boolean): ThemeController {
    val monet = appearance.miuixMonetEnabled
    val keyColor = appearance.miuixKeyColor
    val paletteStyle = appearance.miuixPaletteStyle
    val colorSpec = appearance.miuixColorSpec
    return remember(monet, keyColor, paletteStyle, colorSpec, dark) {
        ThemeController(
            colorSchemeMode = when {
                monet && dark -> ColorSchemeMode.MonetDark
                monet -> ColorSchemeMode.MonetLight
                dark -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.Light
            },
            keyColor = keyColor.takeIf { it != 0 }?.let(::Color),
            paletteStyle = paletteStyle,
            colorSpec = colorSpec,
            isDark = dark,
        )
    }
}

fun Colors.withPureBlackBackground(): Colors = copy(background = Color.Black, surface = Color.Black)

/**
 * Dual-theme root wrapper for 药做卡面:
 * - [ResolvedUiStyle.MIUIX]: Miuix theme with optional Material You (Monet) palette
 * - [ResolvedUiStyle.COUI]: Native COUI-Kit 17.0.1 theme (API 31+, root window backdrop + contour glow)
 */
@Composable
fun CardPersonalityTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val appearanceState = remember(ctx) { AppAppearanceStore.get(ctx) }
    val resolvedStyle = appearanceState.resolvedUiStyle
    val systemDark = isSystemInDarkTheme()
    val isDark = when (appearanceState.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, appearanceState.uiScale) {
        Density(baseDensity.density * appearanceState.uiScale, baseDensity.fontScale)
    }

    val miuixController = rememberAppMiuixController(appearanceState, isDark)
    val targetRootBg = when (resolvedStyle) {
        ResolvedUiStyle.COUI -> CouiPageDefaults.themeColors(dark = isDark).background
        ResolvedUiStyle.MIUIX -> {
            if (appearanceState.miuixPureBlack && appearanceState.miuixMonetEnabled && isDark) {
                Color.Black
            } else {
                miuixController.currentColors().surface
            }
        }
    }
    val animatedRootBg by animateColorAsState(
        targetValue = targetRootBg,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "uiStyleRootBg",
    )

    val styleTransitionBlur = remember { Animatable(0f) }
    var lastResolvedStyle by remember { mutableStateOf(resolvedStyle) }
    LaunchedEffect(resolvedStyle) {
        if (lastResolvedStyle != resolvedStyle) {
            lastResolvedStyle = resolvedStyle
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                styleTransitionBlur.snapTo(5f)
                styleTransitionBlur.animateTo(
                    0f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                )
            } else {
                styleTransitionBlur.snapTo(0f)
            }
        }
    }

    CompositionLocalProvider(
        LocalAppAppearanceState provides appearanceState,
        LocalDensity provides scaledDensity,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(animatedRootBg)
                .miuixTransitionBlur { styleTransitionBlur.value },
        ) {
            AnimatedContent(
                targetState = resolvedStyle,
                transitionSpec = {
                    (fadeIn(tween(durationMillis = 300, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.982f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        )) togetherWith
                        (fadeOut(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                            scaleOut(
                                targetScale = 1.016f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            ))
                },
                modifier = Modifier.fillMaxSize(),
                label = "uiStyleCrossfade",
            ) { style ->
                val isCurrentTarget = style == resolvedStyle
                CompositionLocalProvider(LocalResolvedUiStyle provides style) {
                    if (style == ResolvedUiStyle.COUI) {
                        CouiTheme(darkTheme = isDark) {
                            CompositionLocalProvider(
                                LocalCouiDarkTheme provides isDark,
                                LocalCouiContourGlowEnabled provides appearanceState.couiContourGlowEnabled,
                            ) {
                                val pageBg = CouiPageDefaults.themeColors(dark = isDark).background
                                if (isCurrentTarget) {
                                    SyncSystemBarContrast(isLight = !isDark, surfaceArgb = pageBg.toArgb())
                                }
                                ProvideCouiMenuBackdrop { windowSource ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(pageBg)
                                            .then(windowSource),
                                    ) {
                                        content()
                                    }
                                }
                            }
                        }
                    } else {
                        MiuixTheme(controller = miuixController) {
                            val baseColors = MiuixTheme.colorScheme
                            val colors = if (appearanceState.miuixPureBlack && appearanceState.miuixMonetEnabled && isDark) {
                                baseColors.withPureBlackBackground()
                            } else {
                                baseColors
                            }
                            MiuixTheme(colors = colors) {
                                val surface = MiuixTheme.colorScheme.surface
                                val isLight = surface.luminance() > 0.5f
                                if (isCurrentTarget) {
                                    SyncSystemBarContrast(isLight = isLight, surfaceArgb = surface.toArgb())
                                }
                                content()
                            }
                        }
                    }
                }
            }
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
