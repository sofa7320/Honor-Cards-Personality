package com.cardpersonality.honor.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.cardpersonality.honor.ui.util.EditorPrefs
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class DesignSystem(val label: String) {
    MIUIX("Miuix"),
    MATERIAL_EXPRESSIVE("Material 3 Expressive"),
}

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class M3PaletteStyle(val label: String, val miuixStyle: ThemePaletteStyle) {
    TONAL_SPOT("Tonal Spot", ThemePaletteStyle.TonalSpot),
    VIBRANT("Vibrant", ThemePaletteStyle.Vibrant),
    EXPRESSIVE("Expressive", ThemePaletteStyle.Expressive),
    NEUTRAL("Neutral", ThemePaletteStyle.Neutral),
    FIDELITY("Fidelity", ThemePaletteStyle.Fidelity),
    MONOCHROME("Monochrome", ThemePaletteStyle.Monochrome),
    CONTENT("Content", ThemePaletteStyle.Content),
    RAINBOW("Rainbow", ThemePaletteStyle.Rainbow),
    FRUIT_SALAD("Fruit Salad", ThemePaletteStyle.FruitSalad),
}

enum class M3ColorSpec(val label: String, val specVersion: ColorSpec.SpecVersion, val miuixSpec: ThemeColorSpec) {
    EXPRESSIVE_2025("Expressive (2025)", ColorSpec.SpecVersion.SPEC_2025, ThemeColorSpec.Spec2025),
    STANDARD_2021("Standard (2021)", ColorSpec.SpecVersion.SPEC_2021, ThemeColorSpec.Spec2021),
}

@Stable
class AppAppearanceState(private val ctx: Context) {
    var designSystem by mutableStateOf(DesignSystem.entries[EditorPrefs.getDesignSystem(ctx)])
        private set

    var themeMode by mutableStateOf(AppThemeMode.entries[EditorPrefs.getThemeModeIndex(ctx)])
        private set

    var miuixBlurEnabled by mutableStateOf(EditorPrefs.isMiuixBlurEnabled(ctx))
        private set

    var miuixFloatingBottomBar by mutableStateOf(EditorPrefs.isMiuixFloatingBottomBar(ctx))
        private set

    var m3SeedColor by mutableStateOf(EditorPrefs.getM3SeedColor(ctx))
        private set

    var m3PaletteStyle by mutableStateOf(M3PaletteStyle.entries[EditorPrefs.getM3PaletteStyle(ctx)])
        private set

    var m3ColorSpec by mutableStateOf(M3ColorSpec.entries[EditorPrefs.getM3ColorSpec(ctx)])
        private set

    var predictiveBackEnabled by mutableStateOf(EditorPrefs.isPredictiveBackEnabled(ctx))
        private set

    var swipeBackEnabled by mutableStateOf(EditorPrefs.isSwipeBackEnabled(ctx))
        private set

    var uiScale by mutableFloatStateOf(EditorPrefs.getUiScale(ctx))
        private set

    fun updateDesignSystem(value: DesignSystem) {
        if (designSystem != value) {
            designSystem = value
            EditorPrefs.setDesignSystem(ctx, value.ordinal)
        }
    }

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

    fun updateMiuixFloatingBottomBar(value: Boolean) {
        if (miuixFloatingBottomBar != value) {
            miuixFloatingBottomBar = value
            EditorPrefs.setMiuixFloatingBottomBar(ctx, value)
        }
    }

    fun updateM3SeedColor(value: Int?) {
        if (m3SeedColor != value) {
            m3SeedColor = value
            EditorPrefs.setM3SeedColor(ctx, value)
        }
    }

    fun updateM3PaletteStyle(value: M3PaletteStyle) {
        if (m3PaletteStyle != value) {
            m3PaletteStyle = value
            EditorPrefs.setM3PaletteStyle(ctx, value.ordinal)
        }
    }

    fun updateM3ColorSpec(value: M3ColorSpec) {
        if (m3ColorSpec != value) {
            m3ColorSpec = value
            EditorPrefs.setM3ColorSpec(ctx, value.ordinal)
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

private fun resolveSystemSeedColor(ctx: Context): Int {
    if (Build.VERSION.SDK_INT >= 31) {
        val color = runCatching {
            ContextCompat.getColor(ctx, android.R.color.system_accent1_500)
        }.getOrNull()
        if (color != null && color != 0) return color
    }
    return 0xFF3482FF.toInt()
}

private fun buildM3ColorScheme(
    seedArgb: Int,
    isDark: Boolean,
    style: M3PaletteStyle,
    spec: M3ColorSpec,
): ColorScheme {
    val hct = Hct.fromInt(seedArgb)
    val specVer = spec.specVersion
    val platform = DynamicScheme.Platform.PHONE
    val scheme: DynamicScheme = when (style) {
        M3PaletteStyle.TONAL_SPOT -> SchemeTonalSpot(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.VIBRANT -> SchemeVibrant(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.EXPRESSIVE -> SchemeExpressive(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.NEUTRAL -> SchemeNeutral(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.FIDELITY -> SchemeFidelity(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.MONOCHROME -> SchemeMonochrome(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.CONTENT -> SchemeContent(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.RAINBOW -> SchemeRainbow(hct, isDark, 0.0, specVer, platform)
        M3PaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(hct, isDark, 0.0, specVer, platform)
    }

    return if (isDark) {
        darkColorScheme(
            primary = Color(scheme.primary),
            onPrimary = Color(scheme.onPrimary),
            primaryContainer = Color(scheme.primaryContainer),
            onPrimaryContainer = Color(scheme.onPrimaryContainer),
            inversePrimary = Color(scheme.inversePrimary),
            secondary = Color(scheme.secondary),
            onSecondary = Color(scheme.onSecondary),
            secondaryContainer = Color(scheme.secondaryContainer),
            onSecondaryContainer = Color(scheme.onSecondaryContainer),
            tertiary = Color(scheme.tertiary),
            onTertiary = Color(scheme.onTertiary),
            tertiaryContainer = Color(scheme.tertiaryContainer),
            onTertiaryContainer = Color(scheme.onTertiaryContainer),
            background = Color(scheme.background),
            onBackground = Color(scheme.onBackground),
            surface = Color(scheme.surface),
            onSurface = Color(scheme.onSurface),
            surfaceVariant = Color(scheme.surfaceVariant),
            onSurfaceVariant = Color(scheme.onSurfaceVariant),
            surfaceTint = Color(scheme.surfaceTint),
            inverseSurface = Color(scheme.inverseSurface),
            inverseOnSurface = Color(scheme.inverseOnSurface),
            error = Color(scheme.error),
            onError = Color(scheme.onError),
            errorContainer = Color(scheme.errorContainer),
            onErrorContainer = Color(scheme.onErrorContainer),
            outline = Color(scheme.outline),
            outlineVariant = Color(scheme.outlineVariant),
            scrim = Color(scheme.scrim),
            surfaceBright = Color(scheme.surfaceBright),
            surfaceDim = Color(scheme.surfaceDim),
            surfaceContainer = Color(scheme.surfaceContainer),
            surfaceContainerHigh = Color(scheme.surfaceContainerHigh),
            surfaceContainerHighest = Color(scheme.surfaceContainerHighest),
            surfaceContainerLow = Color(scheme.surfaceContainerLow),
            surfaceContainerLowest = Color(scheme.surfaceContainerLowest),
            primaryFixed = Color(scheme.primaryFixed),
            primaryFixedDim = Color(scheme.primaryFixedDim),
            onPrimaryFixed = Color(scheme.onPrimaryFixed),
            onPrimaryFixedVariant = Color(scheme.onPrimaryFixedVariant),
            secondaryFixed = Color(scheme.secondaryFixed),
            secondaryFixedDim = Color(scheme.secondaryFixedDim),
            onSecondaryFixed = Color(scheme.onSecondaryFixed),
            onSecondaryFixedVariant = Color(scheme.onSecondaryFixedVariant),
            tertiaryFixed = Color(scheme.tertiaryFixed),
            tertiaryFixedDim = Color(scheme.tertiaryFixedDim),
            onTertiaryFixed = Color(scheme.onTertiaryFixed),
            onTertiaryFixedVariant = Color(scheme.onTertiaryFixedVariant),
        )
    } else {
        lightColorScheme(
            primary = Color(scheme.primary),
            onPrimary = Color(scheme.onPrimary),
            primaryContainer = Color(scheme.primaryContainer),
            onPrimaryContainer = Color(scheme.onPrimaryContainer),
            inversePrimary = Color(scheme.inversePrimary),
            secondary = Color(scheme.secondary),
            onSecondary = Color(scheme.onSecondary),
            secondaryContainer = Color(scheme.secondaryContainer),
            onSecondaryContainer = Color(scheme.onSecondaryContainer),
            tertiary = Color(scheme.tertiary),
            onTertiary = Color(scheme.onTertiary),
            tertiaryContainer = Color(scheme.tertiaryContainer),
            onTertiaryContainer = Color(scheme.onTertiaryContainer),
            background = Color(scheme.background),
            onBackground = Color(scheme.onBackground),
            surface = Color(scheme.surface),
            onSurface = Color(scheme.onSurface),
            surfaceVariant = Color(scheme.surfaceVariant),
            onSurfaceVariant = Color(scheme.onSurfaceVariant),
            surfaceTint = Color(scheme.surfaceTint),
            inverseSurface = Color(scheme.inverseSurface),
            inverseOnSurface = Color(scheme.inverseOnSurface),
            error = Color(scheme.error),
            onError = Color(scheme.onError),
            errorContainer = Color(scheme.errorContainer),
            onErrorContainer = Color(scheme.onErrorContainer),
            outline = Color(scheme.outline),
            outlineVariant = Color(scheme.outlineVariant),
            scrim = Color(scheme.scrim),
            surfaceBright = Color(scheme.surfaceBright),
            surfaceDim = Color(scheme.surfaceDim),
            surfaceContainer = Color(scheme.surfaceContainer),
            surfaceContainerHigh = Color(scheme.surfaceContainerHigh),
            surfaceContainerHighest = Color(scheme.surfaceContainerHighest),
            surfaceContainerLow = Color(scheme.surfaceContainerLow),
            surfaceContainerLowest = Color(scheme.surfaceContainerLowest),
            primaryFixed = Color(scheme.primaryFixed),
            primaryFixedDim = Color(scheme.primaryFixedDim),
            onPrimaryFixed = Color(scheme.onPrimaryFixed),
            onPrimaryFixedVariant = Color(scheme.onPrimaryFixedVariant),
            secondaryFixed = Color(scheme.secondaryFixed),
            secondaryFixedDim = Color(scheme.secondaryFixedDim),
            onSecondaryFixed = Color(scheme.onSecondaryFixed),
            onSecondaryFixedVariant = Color(scheme.onSecondaryFixedVariant),
            tertiaryFixed = Color(scheme.tertiaryFixed),
            tertiaryFixedDim = Color(scheme.tertiaryFixedDim),
            onTertiaryFixed = Color(scheme.onTertiaryFixed),
            onTertiaryFixedVariant = Color(scheme.onTertiaryFixedVariant),
        )
    }
}

/**
 * Dual-design-system theme wrapper for 药做卡面:
 * - Miuix mode: strictly System / Light / Dark (never Monet dynamic colors).
 * - Material 3 Expressive mode: Monet seed + palette style + color spec + Expressive motion scheme.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CardPersonalityTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val appearanceState = remember(ctx) { AppAppearanceState(ctx) }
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

    CompositionLocalProvider(
        LocalAppAppearanceState provides appearanceState,
        LocalDensity provides scaledDensity,
    ) {
        when (appearanceState.designSystem) {
            DesignSystem.MIUIX -> {
                // Strictly no Monet in Miuix theme.
                val miuixMode = when (appearanceState.themeMode) {
                    AppThemeMode.SYSTEM -> ColorSchemeMode.System
                    AppThemeMode.LIGHT -> ColorSchemeMode.Light
                    AppThemeMode.DARK -> ColorSchemeMode.Dark
                }
                val controller = remember(miuixMode) { ThemeController(colorSchemeMode = miuixMode) }
                MiuixTheme(controller = controller) {
                    val m3Fallback = if (isDark) {
                        darkColorScheme(
                            primary = MiuixTheme.colorScheme.primary,
                            surface = MiuixTheme.colorScheme.surface,
                            background = MiuixTheme.colorScheme.surface,
                        )
                    } else {
                        lightColorScheme(
                            primary = MiuixTheme.colorScheme.primary,
                            surface = MiuixTheme.colorScheme.surface,
                            background = MiuixTheme.colorScheme.surface,
                        )
                    }
                    MaterialTheme(colorScheme = m3Fallback) {
                        val isLight = MiuixTheme.colorScheme.surface.luminance() > 0.5f
                        SyncSystemBarContrast(isLight = isLight)
                        content()
                    }
                }
            }

            DesignSystem.MATERIAL_EXPRESSIVE -> {
                val effectiveSeed = appearanceState.m3SeedColor ?: remember(ctx, systemDark) {
                    resolveSystemSeedColor(ctx)
                }
                val m3Scheme = remember(
                    effectiveSeed,
                    isDark,
                    appearanceState.m3PaletteStyle,
                    appearanceState.m3ColorSpec,
                ) {
                    buildM3ColorScheme(
                        seedArgb = effectiveSeed,
                        isDark = isDark,
                        style = appearanceState.m3PaletteStyle,
                        spec = appearanceState.m3ColorSpec,
                    )
                }
                val monetMiuixController = remember(
                    effectiveSeed,
                    isDark,
                    appearanceState.m3PaletteStyle,
                    appearanceState.m3ColorSpec,
                ) {
                    ThemeController(
                        colorSchemeMode = if (isDark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
                        keyColor = Color(effectiveSeed),
                        colorSpec = appearanceState.m3ColorSpec.miuixSpec,
                        paletteStyle = appearanceState.m3PaletteStyle.miuixStyle,
                    )
                }
                MaterialExpressiveTheme(
                    colorScheme = m3Scheme,
                    motionScheme = MotionScheme.expressive(),
                ) {
                    MiuixTheme(controller = monetMiuixController) {
                        val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
                        SyncSystemBarContrast(isLight = isLight)
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncSystemBarContrast(isLight: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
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
