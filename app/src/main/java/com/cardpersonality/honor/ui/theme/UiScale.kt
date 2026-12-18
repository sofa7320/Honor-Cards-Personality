package com.cardpersonality.honor.ui.theme

import kotlin.math.abs
import kotlin.math.roundToInt

/** Shared 4-point UI scale presets, snapping and labels for Miuix and COUI settings screens. */
internal object UiScale {
    val KEY_POINTS = listOf(0.75f, 0.85f, 1.0f, 1.15f)
    const val MIN = 0.75f
    const val MAX = 1.15f

    private const val STEPS_PER_UNIT = 20f

    fun snap(raw: Float): Float =
        ((raw * STEPS_PER_UNIT).roundToInt() / STEPS_PER_UNIT).coerceIn(MIN, MAX)

    fun isKeyPoint(value: Float): Boolean = KEY_POINTS.any { abs(value - it) < 0.005f }

    fun percentLabel(scale: Float): String = "${(scale * 100f).roundToInt()}%"

    fun presetLabel(preset: Float): String =
        if (abs(preset - 1f) < 0.001f) "100%（默认）" else percentLabel(preset)

    fun isSelected(current: Float, preset: Float): Boolean = abs(current - preset) < 0.01f
}
