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
    private const val KEY_DESIGN_SYSTEM = "design_system"
    private const val KEY_MIUIX_BLUR = "miuix_blur_enabled"
    private const val KEY_MIUIX_FLOATING_BAR = "miuix_floating_bottom_bar"
    private const val KEY_M3_SEED_COLOR = "m3_seed_color"
    private const val KEY_M3_PALETTE_STYLE = "m3_palette_style"
    private const val KEY_M3_COLOR_SPEC = "m3_color_spec"
    private const val KEY_PREDICTIVE_BACK = "predictive_back_enabled"
    private const val KEY_SWIPE_BACK = "swipe_back_enabled"
    private const val KEY_UI_SCALE = "ui_scale"
    private const val KEY_SAVED_PALETTE = "saved_palette_colors"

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

    /** Design system: 0 = Miuix, 1 = Material 3 Expressive. */
    fun getDesignSystem(ctx: Context): Int =
        prefs(ctx).getInt(KEY_DESIGN_SYSTEM, 0).coerceIn(0, 1)

    fun setDesignSystem(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_DESIGN_SYSTEM, index.coerceIn(0, 1)).apply()
    }

    /**
     * Theme mode index (0..2): System, Light, Dark.
     * Coerces legacy v0.2.26 Monet indices (3..5) down via modulo 3 so Miuix never enables Monet.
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

    fun isMiuixFloatingBottomBar(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_MIUIX_FLOATING_BAR, false)

    fun setMiuixFloatingBottomBar(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_MIUIX_FLOATING_BAR, enabled).apply()
    }

    /** Material 3 Expressive Monet seed color ARGB; null = default (system/wallpaper accent). */
    fun getM3SeedColor(ctx: Context): Int? {
        val raw = prefs(ctx).getInt(KEY_M3_SEED_COLOR, 0)
        return if (raw == 0) null else raw
    }

    fun setM3SeedColor(ctx: Context, argb: Int?) {
        prefs(ctx).edit().putInt(KEY_M3_SEED_COLOR, argb ?: 0).apply()
    }

    /** Material 3 Expressive palette style index (0..8). */
    fun getM3PaletteStyle(ctx: Context): Int =
        prefs(ctx).getInt(KEY_M3_PALETTE_STYLE, 0).coerceIn(0, 8)

    fun setM3PaletteStyle(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_M3_PALETTE_STYLE, index.coerceIn(0, 8)).apply()
    }

    /** Material 3 Expressive color spec: 0 = Expressive (2025), 1 = Standard (2021). */
    fun getM3ColorSpec(ctx: Context): Int =
        prefs(ctx).getInt(KEY_M3_COLOR_SPEC, 0).coerceIn(0, 1)

    fun setM3ColorSpec(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_M3_COLOR_SPEC, index.coerceIn(0, 1)).apply()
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
