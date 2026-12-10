package com.cardpersonality.honor.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val HYPER_OS_FLUID_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float4 uBaseColor;
uniform float4 uPinkCloud;
uniform float4 uBlueCloud;
uniform float4 uVioletCloud;
uniform float4 uHighlight;

float ribbonGlow(float2 d, float angle, float rx, float ry) {
    float cs = cos(angle);
    float sn = sin(angle);
    float2 r = float2(d.x * cs - d.y * sn, d.x * sn + d.y * cs);
    return exp(-(r.x * r.x * rx + r.y * r.y * ry));
}

float4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // Slow, calm ~26s full cycle matching the reference HyperOS recordings
    float t = uTime * 0.24;

    // Smooth low-frequency fluid domain warp
    float2 warp = float2(
        sin(uv.y * 2.6 + t * 0.75) * 0.14 + cos(uv.x * 2.1 - t * 0.55) * 0.08,
        cos(uv.x * 2.4 - t * 0.65) * 0.13 - sin(uv.y * 2.0 + t * 0.50) * 0.07
    );
    float2 pw = p + warp;

    // Pink & sky-blue sweep in opposite phase (~PI apart) so upper hero smoothly alternates pink <-> blue
    float2 cPink = float2(
        0.34 * aspect * sin(t * 0.60 + 0.35) - 0.06,
        -0.36 * cos(t * 0.55) - 0.06
    );
    float2 cBlue = float2(
        0.36 * aspect * sin(t * 0.60 + 3.40) + 0.05,
        -0.38 * cos(t * 0.55 + 3.05) - 0.08
    );
    float2 cViolet = float2(
        0.32 * aspect * sin(t * 0.48 + 1.85),
        0.28 * cos(t * 0.42 + 1.40)
    );
    float2 cWhite = float2(
        0.34 * aspect * cos(t * 0.52 + 0.80) + 0.12,
        -0.30 * sin(t * 0.46 + 0.50) - 0.14
    );

    float pinkBreath = 0.78 + 0.22 * cos(t * 0.55);
    float blueBreath = 0.78 - 0.22 * cos(t * 0.55);

    float wViolet = uVioletCloud.a * ribbonGlow(pw - cViolet, 0.35 + t * 0.08, 1.55, 2.05);
    float wPink   = uPinkCloud.a   * pinkBreath * ribbonGlow(pw - cPink,   0.48 + t * 0.10, 1.35, 1.85);
    float wBlue   = uBlueCloud.a   * blueBreath * ribbonGlow(pw - cBlue,  -0.52 - t * 0.09, 1.40, 1.90);
    float wWhite  = uHighlight.a   * ribbonGlow(pw - cWhite, -0.35 + t * 0.07, 1.50, 1.95);

    // Layer softly over bright pearl base while keeping luminous ice-white breathing zones
    float3 col = uBaseColor.rgb;
    col = mix(col, uVioletCloud.rgb, clamp(wViolet, 0.0, 0.68));
    col = mix(col, uBlueCloud.rgb,   clamp(wBlue,   0.0, 0.78));
    col = mix(col, uPinkCloud.rgb,   clamp(wPink,   0.0, 0.80));
    col = mix(col, uHighlight.rgb,   clamp(wWhite,  0.0, 0.62));

    // Tiny triangular dither to eliminate 8-bit gradient banding
    float dither = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) * (1.4 / 255.0);
    return float4(clamp(col + dither, 0.0, 1.0), 1.0);
}
"""

private data class HyperOSPalette(
    val base: Color,
    val pink: Color,
    val blue: Color,
    val violet: Color,
    val highlight: Color,
    val highlightStrength: Float,
)

// Calibrated from the 3 HyperOS About reference clips (videos/HnVideoEditor_2026_12_10_1557*.mp4)
private val LIGHT_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFFFAF9FF),
    pink = Color(0xFFF3BEE6),
    blue = Color(0xFFA2C4FF),
    violet = Color(0xFFDDC2FA),
    highlight = Color(0xFFFFFFFF),
    highlightStrength = 0.60f,
)

private val DARK_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFF080B14),
    pink = Color(0xFF5E2457),
    blue = Color(0xFF193B80),
    violet = Color(0xFF3D2574),
    highlight = Color.Transparent,
    highlightStrength = 0f,
)

/**
 * Lifecycle-aware clock for the HyperOS fluid gradient (pauses cleanly when disabled or not RESUMED).
 */
@Composable
fun rememberHyperOSClock(enabled: Boolean = true): State<Float> {
    val timeSec = remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, enabled) {
        if (!enabled) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos != 0L) {
                        val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        timeSec.floatValue = (timeSec.floatValue + dt) % (360f * PI.toFloat())
                    }
                    lastNanos = nanos
                }
            }
        }
    }
    return timeSec
}

/**
 * Computes a harmonious hero-title accent tint synced smoothly to the upper-half aurora dominance,
 * shifting between indigo-blue and plum-rose across the slow breathing cycle.
 */
fun hyperOSHeroTitleColor(timeSec: Float, isDark: Boolean): Color {
    val pinkWeight = (cos(timeSec * 0.24f * 0.55f) * 0.5f + 0.5f).coerceIn(0f, 1f)
    return if (isDark) {
        val sky = Color(0xFFC2D7FF)
        val rose = Color(0xFFF3C4E8)
        lerp(sky, rose, pinkWeight)
    } else {
        val indigo = Color(0xFF4259A8)
        val plum = Color(0xFF7D3D87)
        lerp(indigo, plum, pinkWeight)
    }
}

/**
 * Video-calibrated HyperOS flowing pastel mesh gradient background.
 * Uses GPU AGSL [RuntimeShader] on API 33+ and falls back to multi-radial Canvas gradients below 33.
 */
@Composable
fun HyperOSDynamicBackground(
    isDark: Boolean,
    readTime: () -> Float,
    modifier: Modifier = Modifier,
) {
    val palette = if (isDark) DARK_HYPER_OS_PALETTE else LIGHT_HYPER_OS_PALETTE
    val useAgsl = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }

    if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslFluidAuroraBox(
            palette = palette,
            isDark = isDark,
            readTime = readTime,
            modifier = modifier,
        )
    } else {
        FallbackFluidAuroraBox(
            palette = palette,
            isDark = isDark,
            readTime = readTime,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslFluidAuroraBox(
    palette: HyperOSPalette,
    isDark: Boolean,
    readTime: () -> Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(HYPER_OS_FLUID_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }
    val strength = if (isDark) 0.85f else 0.90f

    Box(
        modifier = modifier.drawBehind {
            shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uTime", readTime())
            shader.setFloatUniform("uBaseColor", palette.base.red, palette.base.green, palette.base.blue, 1f)
            shader.setFloatUniform("uPinkCloud", palette.pink.red, palette.pink.green, palette.pink.blue, strength)
            shader.setFloatUniform("uBlueCloud", palette.blue.red, palette.blue.green, palette.blue.blue, strength)
            shader.setFloatUniform("uVioletCloud", palette.violet.red, palette.violet.green, palette.violet.blue, strength * 0.82f)
            shader.setFloatUniform(
                "uHighlight",
                palette.highlight.red,
                palette.highlight.green,
                palette.highlight.blue,
                palette.highlightStrength,
            )
            drawRect(brush = brush)
        },
    )
}

@Composable
private fun FallbackFluidAuroraBox(
    palette: HyperOSPalette,
    isDark: Boolean,
    readTime: () -> Float,
    modifier: Modifier = Modifier,
) {
    val alpha = if (isDark) 0.76f else 0.72f
    Box(
        modifier = modifier.drawBehind {
            drawRect(color = palette.base)
            val t = readTime() * 0.24f
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.68f

            val clouds = listOf(
                palette.violet to Offset(w * (0.5f + 0.32f * sin(t * 0.48f + 1.85f)), h * (0.5f + 0.28f * cos(t * 0.42f + 1.40f))),
                palette.blue to Offset(w * (0.55f + 0.36f * sin(t * 0.60f + 3.40f)), h * (0.42f - 0.38f * cos(t * 0.55f + 3.05f))),
                palette.pink to Offset(w * (0.44f + 0.34f * sin(t * 0.60f + 0.35f)), h * (0.44f - 0.36f * cos(t * 0.55f))),
            )
            clouds.forEach { (col, center) ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(col.copy(alpha = alpha), Color.Transparent),
                        center = center,
                        radius = r,
                    ),
                    center = center,
                    radius = r,
                )
            }
        },
    )
}
