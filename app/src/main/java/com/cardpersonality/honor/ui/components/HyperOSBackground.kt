package com.cardpersonality.honor.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val HYPER_OS_AURORA_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float4 uBaseColor;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float4 uColor4;

float4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

    float t = uTime * 0.24;
    // Gentle organic flow warp matching HyperOS mesh gradient
    p += 0.08 * float2(
        sin(p.y * 2.4 + t * 1.1) + cos(p.x * 1.7 - t * 0.8),
        cos(p.x * 2.2 + t * 0.9) - sin(p.y * 1.9 + t * 0.7)
    );

    float2 c1 = float2(-0.32 * aspect + 0.16 * sin(t * 0.9), -0.34 + 0.14 * cos(t * 0.7));
    float2 c2 = float2( 0.34 * aspect + 0.15 * cos(t * 0.8), -0.04 + 0.18 * sin(t * 0.6));
    float2 c3 = float2(-0.22 * aspect + 0.18 * cos(t * 0.7),  0.30 + 0.15 * sin(t * 0.9));
    float2 c4 = float2( 0.30 * aspect + 0.14 * sin(t * 0.6),  0.34 + 0.14 * cos(t * 0.8));

    float w1 = exp(-dot(p - c1, p - c1) * 1.85);
    float w2 = exp(-dot(p - c2, p - c2) * 1.65);
    float w3 = exp(-dot(p - c3, p - c3) * 1.75);
    float w4 = exp(-dot(p - c4, p - c4) * 1.70);

    float3 col = uBaseColor.rgb;
    col = mix(col, uColor1.rgb, clamp(w1 * uColor1.a, 0.0, 1.0));
    col = mix(col, uColor2.rgb, clamp(w2 * uColor2.a, 0.0, 1.0));
    col = mix(col, uColor3.rgb, clamp(w3 * uColor3.a, 0.0, 1.0));
    col = mix(col, uColor4.rgb, clamp(w4 * uColor4.a, 0.0, 1.0));

    // Tiny triangular dither to eliminate 8-bit gradient banding
    float dither = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) * (1.5 / 255.0);
    return float4(clamp(col + dither, 0.0, 1.0), 1.0);
}
"""

private data class HyperOSPalette(
    val base: Color,
    val c1: Color,
    val c2: Color,
    val c3: Color,
    val c4: Color,
)

private val LIGHT_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFFF6F6FC),
    c1 = Color(0xFFC5BFFF), // soft periwinkle lavender (top-left)
    c2 = Color(0xFFF6CFE6), // blush pink (right-mid)
    c3 = Color(0xFFD6E6FF), // airy mist blue (lower-left)
    c4 = Color(0xFFC7E2FE), // sky azure (lower-right)
)

private val DARK_HYPER_OS_PALETTE = HyperOSPalette(
    base = Color(0xFF0A0D18),
    c1 = Color(0xFF281F52), // deep indigo-violet
    c2 = Color(0xFF3E1D41), // muted cosmic plum
    c3 = Color(0xFF14274E), // midnight blue
    c4 = Color(0xFF1A3152), // deep slate-blue
)

/**
 * Animated HyperOS-style flowing pastel mesh gradient background (Fig 1).
 * Uses GPU AGSL [RuntimeShader] on API 33+ and falls back to multi-radial Canvas gradients below 33.
 * Pauses animation automatically when lifecycle is not RESUMED and reads time only in Draw scope.
 */
@Composable
fun HyperOSDynamicBackground(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = if (isDark) DARK_HYPER_OS_PALETTE else LIGHT_HYPER_OS_PALETTE
    val alphaFactor = if (isDark) 0.78f else 0.72f
    var timeSec by remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos != 0L) {
                        val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        timeSec = (timeSec + dt) % (240f * PI.toFloat())
                    }
                    lastNanos = nanos
                }
            }
        }
    }

    val useAgsl = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }

    if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslAuroraBox(
            palette = palette,
            alphaFactor = alphaFactor,
            readTime = { timeSec },
            modifier = modifier,
        )
    } else {
        FallbackAuroraBox(
            palette = palette,
            alphaFactor = alphaFactor,
            readTime = { timeSec },
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslAuroraBox(
    palette: HyperOSPalette,
    alphaFactor: Float,
    readTime: () -> Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(HYPER_OS_AURORA_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Box(
        modifier = modifier.drawBehind {
            val t = readTime()
            shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uTime", t)
            shader.setFloatUniform("uBaseColor", palette.base.red, palette.base.green, palette.base.blue, 1f)
            shader.setFloatUniform("uColor1", palette.c1.red, palette.c1.green, palette.c1.blue, alphaFactor)
            shader.setFloatUniform("uColor2", palette.c2.red, palette.c2.green, palette.c2.blue, alphaFactor * 0.92f)
            shader.setFloatUniform("uColor3", palette.c3.red, palette.c3.green, palette.c3.blue, alphaFactor * 0.85f)
            shader.setFloatUniform("uColor4", palette.c4.red, palette.c4.green, palette.c4.blue, alphaFactor * 0.95f)
            drawRect(brush = brush)
        },
    )
}

@Composable
private fun FallbackAuroraBox(
    palette: HyperOSPalette,
    alphaFactor: Float,
    readTime: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawBehind {
            drawRect(color = palette.base)
            val t = readTime() * 0.24f
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.72f

            val p1 = Offset(
                x = w * (0.20f + 0.14f * sin(t * 0.9f)),
                y = h * (0.18f + 0.12f * cos(t * 0.7f)),
            )
            val p2 = Offset(
                x = w * (0.82f + 0.12f * cos(t * 0.8f)),
                y = h * (0.45f + 0.15f * sin(t * 0.6f)),
            )
            val p3 = Offset(
                x = w * (0.28f + 0.15f * cos(t * 0.7f)),
                y = h * (0.78f + 0.12f * sin(t * 0.9f)),
            )
            val p4 = Offset(
                x = w * (0.80f + 0.12f * sin(t * 0.6f)),
                y = h * (0.82f + 0.12f * cos(t * 0.8f)),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.c1.copy(alpha = alphaFactor * 0.85f), Color.Transparent),
                    center = p1,
                    radius = r,
                ),
                center = p1,
                radius = r,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.c2.copy(alpha = alphaFactor * 0.78f), Color.Transparent),
                    center = p2,
                    radius = r,
                ),
                center = p2,
                radius = r,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.c3.copy(alpha = alphaFactor * 0.72f), Color.Transparent),
                    center = p3,
                    radius = r,
                ),
                center = p3,
                radius = r,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.c4.copy(alpha = alphaFactor * 0.82f), Color.Transparent),
                    center = p4,
                    radius = r,
                ),
                center = p4,
                radius = r,
            )
        },
    )
}
