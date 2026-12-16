package com.cardpersonality.honor.ui.util

import android.content.Context

/**
 * App-level editor & appearance preferences (NOT part of the card config / config.json).
 * Persisted in SharedPreferences.
 */
object EditorPrefs {
    private const val PREFS = "card_personality_editor"
    private const val KEY_SNAP = "auto_snap"
    private const val KEY_EXPORT_SCALE = "export_scale"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_MIUIX_BLUR = "miuix_blur_enabled"
    private const val KEY_MIUIX_FLOATING_BAR = "miuix_floating_bottom_bar"
    private const val KEY_LIQUID_GLASS_BAR = "liquid_glass_bottom_bar"
    private const val KEY_BOTTOM_BAR_STYLE = "bottom_bar_style"
    private const val KEY_PREDICTIVE_BACK = "predictive_back_enabled"
    private const val KEY_SWIPE_BACK = "swipe_back_enabled"
    private const val KEY_UI_SCALE = "ui_scale"
    private const val KEY_SAVED_PALETTE = "saved_palette_colors"
    private const val KEY_UI_STYLE = "ui_style"
    private const val KEY_COUI_CONTOUR_GLOW = "coui_contour_glow"
    private const val KEY_MIUIX_GLASS = "miuix_glass_enabled"
    private const val KEY_MIUIX_BG_EFFECT_VARIANT = "miuix_bg_effect_variant"
    private const val KEY_MIUIX_BG_EFFECT_FULLSCREEN = "miuix_bg_effect_fullscreen"
    private const val KEY_MIUIX_MONET = "miuix_monet_enabled"
    private const val KEY_MIUIX_KEY_COLOR = "miuix_key_color"
    private const val KEY_MIUIX_PALETTE_STYLE = "miuix_palette_style"
    private const val KEY_MIUIX_COLOR_SPEC = "miuix_color_spec"
    private const val KEY_MIUIX_PURE_BLACK = "miuix_pure_black"

    const val SAVED_PALETTE_SLOTS = 14

    /** Auto-snap of dragged stickers / the source image. Default: enabled. */
    fun isSnapEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_SNAP, true)

    fun setSnapEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SNAP, enabled).apply()
    }

    /** Round 25: export quality multiplier 1x..10x (0 = not chosen / adaptive default). */
    fun getExportScale(ctx: Context): Int =
        prefs(ctx).getInt(KEY_EXPORT_SCALE, 0).coerceIn(0, 10)

    fun setExportScale(ctx: Context, scale: Int) {
        prefs(ctx).edit().putInt(KEY_EXPORT_SCALE, scale.coerceIn(1, 10)).apply()
    }

    /**
     * Theme mode index (0..2): System, Light, Dark.
     * Coerces legacy Monet indices (3..5) via modulo 3 so Miuix never enables Monet.
     */
    fun getThemeModeIndex(ctx: Context): Int {
        val raw = prefs(ctx).getInt(KEY_THEME_MODE, 0).coerceIn(0, 5)
        return raw % 3
    }

    fun setThemeModeIndex(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_THEME_MODE, index.coerceIn(0, 2)).apply()
    }

    fun isMiuixBlurEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_BLUR, false)

    fun setMiuixBlurEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_BLUR, enabled).apply()
    }

    fun getBottomBarStyleIndex(ctx: Context): Int {
        val p = prefs(ctx)
        if (p.contains(KEY_BOTTOM_BAR_STYLE)) {
            return p.getInt(KEY_BOTTOM_BAR_STYLE, 0).coerceIn(0, 2)
        }
        return when {
            p.getBoolean(KEY_LIQUID_GLASS_BAR, false) -> 2
            p.getBoolean(KEY_MIUIX_FLOATING_BAR, false) -> 1
            else -> 0
        }
    }

    fun setBottomBarStyleIndex(ctx: Context, index: Int) {
        val v = index.coerceIn(0, 2)
        prefs(ctx).edit()
            .putInt(KEY_BOTTOM_BAR_STYLE, v)
            .putBoolean(KEY_MIUIX_FLOATING_BAR, v == 1)
            .putBoolean(KEY_LIQUID_GLASS_BAR, v == 2)
            .apply()
    }

    fun isPredictiveBackEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_PREDICTIVE_BACK, true)

    fun setPredictiveBackEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_PREDICTIVE_BACK, enabled).apply()
    }

    fun isSwipeBackEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_SWIPE_BACK, true)

    fun setSwipeBackEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SWIPE_BACK, enabled).apply()
    }

    fun getUiScale(ctx: Context): Float =
        prefs(ctx).getFloat(KEY_UI_SCALE, 1.0f).coerceIn(0.75f, 1.15f)

    fun setUiScale(ctx: Context, scale: Float) {
        prefs(ctx).edit().putFloat(KEY_UI_SCALE, scale.coerceIn(0.75f, 1.15f)).apply()
    }

    /** UI design system preference (0 = AUTO by wallet, 1 = MIUIX, 2 = COUI). */
    fun getUiStyleIndex(ctx: Context): Int =
        prefs(ctx).getInt(KEY_UI_STYLE, 0).coerceIn(0, 2)

    fun setUiStyleIndex(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_UI_STYLE, index.coerceIn(0, 2)).apply()
    }

    fun isCouiContourGlowEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_COUI_CONTOUR_GLOW, true)

    fun setCouiContourGlowEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_COUI_CONTOUR_GLOW, enabled).apply()
    }

    fun isMiuixGlassEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_GLASS, true)

    fun setMiuixGlassEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_GLASS, enabled).apply()
    }

    /** Miuix About BgEffect variant index (0 = OS2, 1 = OS3). */
    fun getMiuixBgEffectVariantIndex(ctx: Context): Int =
        prefs(ctx).getInt(KEY_MIUIX_BG_EFFECT_VARIANT, 1).coerceIn(0, 1)

    fun setMiuixBgEffectVariantIndex(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_MIUIX_BG_EFFECT_VARIANT, index.coerceIn(0, 1)).apply()
    }

    /** Whether Miuix About BgEffect stays full-screen visible while scrolling down. */
    fun isMiuixBgEffectFullScreen(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_BG_EFFECT_FULLSCREEN, false)

    fun setMiuixBgEffectFullScreen(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_BG_EFFECT_FULLSCREEN, enabled).apply()
    }

    /** Whether Miuix uses Material dynamic color (Monet) palettes. */
    fun isMiuixMonetEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_MONET, false)

    fun setMiuixMonetEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_MONET, enabled).apply()
    }

    /** Miuix Monet seed color ARGB; 0 = default (follow system dynamic palette). */
    fun getMiuixKeyColor(ctx: Context): Int =
        prefs(ctx).getInt(KEY_MIUIX_KEY_COLOR, 0)

    fun setMiuixKeyColor(ctx: Context, colorArgb: Int) {
        prefs(ctx).edit().putInt(KEY_MIUIX_KEY_COLOR, colorArgb).apply()
    }

    /** Miuix Monet palette style enum name (e.g. TonalSpot, Vibrant, Cmf). */
    fun getMiuixPaletteStyle(ctx: Context): String =
        prefs(ctx).getString(KEY_MIUIX_PALETTE_STYLE, "TonalSpot") ?: "TonalSpot"

    fun setMiuixPaletteStyle(ctx: Context, style: String) {
        prefs(ctx).edit().putString(KEY_MIUIX_PALETTE_STYLE, style).apply()
    }

    /** Miuix Monet color spec enum name (Spec2021 / Spec2025). */
    fun getMiuixColorSpec(ctx: Context): String =
        prefs(ctx).getString(KEY_MIUIX_COLOR_SPEC, "Spec2025") ?: "Spec2025"

    fun setMiuixColorSpec(ctx: Context, spec: String) {
        prefs(ctx).edit().putString(KEY_MIUIX_COLOR_SPEC, spec).apply()
    }

    /** Whether Miuix uses pure black background in dark Monet mode. */
    fun isMiuixPureBlack(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_PURE_BLACK, false)

    fun setMiuixPureBlack(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_PURE_BLACK, enabled).apply()
    }

    /** Persistent 14-slot (2 rows x 7 columns) user color palette for the editor color sheet. */
    fun getSavedPaletteColors(ctx: Context): List<Int?> {
        val raw = prefs(ctx).getString(KEY_SAVED_PALETTE, null).orEmpty()
        if (raw.isEmpty()) return List(SAVED_PALETTE_SLOTS) { null }
        val parts = raw.split(',')
        return List(SAVED_PALETTE_SLOTS) { idx ->
            parts.getOrNull(idx)?.takeIf { it.isNotBlank() }?.toIntOrNull()
        }
    }

    fun setSavedPaletteColor(ctx: Context, slotIndex: Int, colorArgb: Int?) {
        if (slotIndex !in 0 until SAVED_PALETTE_SLOTS) return
        val updated = getSavedPaletteColors(ctx).toMutableList()
        updated[slotIndex] = colorArgb
        val encoded = updated.joinToString(",") { it?.toString() ?: "" }
        prefs(ctx).edit().putString(KEY_SAVED_PALETTE, encoded).apply()
    }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
