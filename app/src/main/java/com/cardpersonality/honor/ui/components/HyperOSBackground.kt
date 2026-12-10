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

    float t = uTime * 0.72;

    // Smooth diagonal fluid wave distortion mimicking HyperOS aurora silk
    float2 q = float2(
        sin(p.y * 2.4 + t * 0.95) + 0.45 * cos(p.x * 2.0 - t * 0.70),
        cos(p.x * 2.2 - t * 0.85) - 0.45 * sin(p.y * 1.9 + t * 0.75)
    );
    float2 pw = p + 0.11 * q;

    // 3 separated sweeping ribbons ~120deg apart in phase so pink, sky-blue & lavender never collapse into one flat tone
    float2 cPink = float2(
        0.48 * aspect * sin(t * 0.65),
        0.46 * cos(t * 0.48) - 0.08
    );
    float2 cBlue = float2(
        0.48 * aspect * sin(t * 0.65 + 2.15),
        0.46 * cos(t * 0.48 + 2.05) - 0.04
    );
    float2 cViolet = float2(
        0.44 * aspect * sin(t * 0.65 + 4.30),
        0.44 * cos(t * 0.48 + 4.10) - 0.06
    );

    float wPink   = uPinkCloud.a   * ribbonGlow(pw - cPink,   0.55 + t * 0.15, 2.6, 3.8);
    float wBlue   = uBlueCloud.a   * ribbonGlow(pw - cBlue,  -0.65 - t * 0.12, 2.4, 3.6);
    float wViolet = uVioletCloud.a * ribbonGlow(pw - cViolet, 0.25 + t * 0.10, 2.8, 3.9);

    // Layer cleanly over the bright pearl base without normalizing away highlights
    float3 col = uBaseColor.rgb;
    col = mix(col, uVioletCloud.rgb, clamp(wViolet, 0.0, 0.78));
    col = mix(col, uBlueCloud.rgb,   clamp(wBlue,   0.0, 0.82));
    col = mix(col, uPinkCloud.rgb,   clamp(wPink,   0.0, 0.84));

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
)

// Calibrated directly from screen-20261210-145751.mp4 keyframes
private val LIGHT_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFFFAF9FF),   // crisp airy pearl white (#FFF4FD ~ #F9F5FE)
    pink = Color(0xFFF3AEDD),   // luminous sakura rose (#E7B8DB ~ #FCD8F1)
    blue = Color(0xFFA7C4FE),   // airy cornflower sky blue (#BDC9FA ~ #BCCDFA)
    violet = Color(0xFFD2BEFC), // soft orchid lavender (#D2C2F8 ~ #E6DBFE)
)

private val DARK_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFF0A0D18),
    pink = Color(0xFF5D2354),
    blue = Color(0xFF1B3A7C),
    violet = Color(0xFF422878),
)

/**
 * Lifecycle-aware clock for the HyperOS fluid gradient (pauses cleanly when not RESUMED).
 */
@Composable
fun rememberHyperOSClock(): State<Float> {
    val timeSec = remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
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
 * Computes a harmonious hero-title accent tint synced smoothly to the fluid aurora phase,
 * matching the color-shifting brand title observed in the reference recording.
 */
fun hyperOSHeroTitleColor(timeSec: Float, isDark: Boolean): Color {
    val phase = ((sin(timeSec * 0.72f * 0.65f) * 0.5f + 0.5f)).coerceIn(0f, 1f)
    val subPhase = ((cos(timeSec * 0.72f * 0.48f) * 0.5f + 0.5f)).coerceIn(0f, 1f)
    return if (isDark) {
        val violet = Color(0xFFDDD2FF)
        val rose = Color(0xFFF6CBE9)
        val sky = Color(0xFFC6DBFF)
        lerp(lerp(violet, rose, phase), sky, subPhase * 0.45f)
    } else {
        val violet = Color(0xFF694897)
        val rose = Color(0xFF8C397A)
        val cobalt = Color(0xFF3A52A4)
        lerp(lerp(violet, rose, phase), cobalt, subPhase * 0.45f)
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
    val strength = if (isDark) 0.85f else 0.88f

    Box(
        modifier = modifier.drawBehind {
            shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uTime", readTime())
            shader.setFloatUniform("uBaseColor", palette.base.red, palette.base.green, palette.base.blue, 1f)
            shader.setFloatUniform("uPinkCloud", palette.pink.red, palette.pink.green, palette.pink.blue, strength)
            shader.setFloatUniform("uBlueCloud", palette.blue.red, palette.blue.green, palette.blue.blue, strength)
            shader.setFloatUniform("uVioletCloud", palette.violet.red, palette.violet.green, palette.violet.blue, strength * 0.86f)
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
    val alpha = if (isDark) 0.78f else 0.74f
    Box(
        modifier = modifier.drawBehind {
            drawRect(color = palette.base)
            val t = readTime() * 0.72f
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.62f

            val clouds = listOf(
                palette.violet to Offset(w * (0.5f + 0.44f * sin(t * 0.65f + 4.30f)), h * (0.44f + 0.36f * cos(t * 0.48f + 4.10f))),
                palette.blue to Offset(w * (0.5f + 0.46f * sin(t * 0.65f + 2.15f)), h * (0.46f + 0.36f * cos(t * 0.48f + 2.05f))),
                palette.pink to Offset(w * (0.5f + 0.46f * sin(t * 0.65f)), h * (0.42f + 0.36f * cos(t * 0.48f))),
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
