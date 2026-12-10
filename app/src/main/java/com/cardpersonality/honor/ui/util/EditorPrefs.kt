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
