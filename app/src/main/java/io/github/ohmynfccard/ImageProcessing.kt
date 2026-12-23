package io.github.ohmynfccard

import android.graphics.Bitmap
import android.util.Log
import android.util.LruCache
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Streaming Lanczos3 (a=3) resampler with sRGB<->linear lookup tables.
 *
 * - No full-image FloatArray: one source row is read with [Bitmap.getPixels], horizontally
 *   filtered into a row buffer, then vertically accumulated into one output row.
 * - sRGB<->linear uses 256-entry / 4096-entry LUTs instead of per-pixel `pow()`.
 * - When the source is more than 2x the target, an integer box pre-shrink runs first.
 * - v0.2.32: zero-allocation sliding-window row eviction in [convolve].
 */
object Lanczos3 {

    private const val A = 3f
    private const val LUT_SIZE = 4096

    private val SRGB_TO_LINEAR = FloatArray(256) { i ->
        val c = i / 255f
        if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.2).toFloat()
    }
    private val LINEAR_TO_SRGB = IntArray(LUT_SIZE + 1) { i ->
        val c = i.toFloat() / LUT_SIZE
        val s = if (c <= 0.0031308f) {
            c * 12.92f
        } else {
            (1.055f * Math.pow(c.toDouble(), 1.0 / 2.2) - 0.055f).toFloat()
        }
        (s * 255f + 0.5f).toInt().coerceIn(0, 255)
    }

    fun scale(src: Bitmap, dstWidth: Int, dstHeight: Int, linearLight: Boolean = true): Bitmap {
        if (dstWidth <= 0 || dstHeight <= 0) return src
        if (src.width == dstWidth && src.height == dstHeight) return src
        if (src.width <= 0 || src.height <= 0) return src
        return try {
            val pre = boxPreShrink(src, dstWidth, dstHeight)
            val out = convolve(pre, dstWidth, dstHeight, linearLight)
            if (pre !== src && pre !== out) try { pre.recycle() } catch (_: Throwable) {}
            out
        } catch (t: Throwable) {
            Log.w(
                "OH_MY_NFC_CARD_PERF",
                "lanczos fallback ${src.width}x${src.height}->${dstWidth}x$dstHeight ${t.javaClass.simpleName}",
            )
            try {
                Bitmap.createScaledBitmap(src, dstWidth, dstHeight, true)
            } catch (_: Throwable) {
                src
            }
        }
    }

    /** Integer box pre-shrink so convolution runs at <= ~2x target size. */
    private fun boxPreShrink(src: Bitmap, dstW: Int, dstH: Int): Bitmap {
        val factor = minOf(src.width / (dstW * 2), src.height / (dstH * 2))
        if (factor < 2) return src
        val outW = (src.width / factor).coerceAtLeast(1)
        val outH = (src.height / factor).coerceAtLeast(1)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val row = IntArray(src.width)
        val sums = IntArray(outW * 4)
        val outRow = IntArray(outW)
        val divisor = factor * factor
        for (oy in 0 until outH) {
            java.util.Arrays.fill(sums, 0)
            for (ay in 0 until factor) {
                val sy = (oy * factor + ay).coerceAtMost(src.height - 1)
                src.getPixels(row, 0, src.width, 0, sy, src.width, 1)
                for (ox in 0 until outW) {
                    val base = ox * 4
                    for (ax in 0 until factor) {
                        val sx = (ox * factor + ax).coerceAtMost(src.width - 1)
                        val p = row[sx]
                        sums[base] += (p ushr 24) and 0xFF
                        sums[base + 1] += (p ushr 16) and 0xFF
                        sums[base + 2] += (p ushr 8) and 0xFF
                        sums[base + 3] += p and 0xFF
                    }
                }
            }
            for (ox in 0 until outW) {
                val base = ox * 4
                val a = sums[base] / divisor
                val r = sums[base + 1] / divisor
                val g = sums[base + 2] / divisor
                val b = sums[base + 3] / divisor
                outRow[ox] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            out.setPixels(outRow, 0, outW, 0, oy, outW, 1)
        }
        return out
    }

    private fun convolve(src: Bitmap, dstW: Int, dstH: Int, linearLight: Boolean): Bitmap {
        val sw = src.width
        val sh = src.height

        val xScale = sw.toDouble() / dstW
        val xSupport = A * maxOf(1.0, xScale)
        val xStart = IntArray(dstW)
        val xWeights = arrayOfNulls<FloatArray>(dstW)
        for (dx in 0 until dstW) {
            val center = (dx + 0.5) * xScale - 0.5
            val start = floor(center - xSupport).toInt()
            val end = ceil(center + xSupport).toInt()
            val w = FloatArray(end - start + 1)
            var sum = 0f
            for (sx in start..end) {
                val value = kernel(((sx - center) / xSupport).toFloat())
                w[sx - start] = value
                sum += value
            }
            if (sum != 0f) for (i in w.indices) w[i] /= sum
            xStart[dx] = start
            xWeights[dx] = w
        }

        val yScale = sh.toDouble() / dstH
        val ySupport = A * maxOf(1.0, yScale)
        val yStart = IntArray(dstH)
        val yWeights = arrayOfNulls<FloatArray>(dstH)
        for (dy in 0 until dstH) {
            val center = (dy + 0.5) * yScale - 0.5
            val start = floor(center - ySupport).toInt()
            val end = ceil(center + ySupport).toInt()
            val w = FloatArray(end - start + 1)
            var sum = 0f
            for (sy in start..end) {
                val value = kernel(((sy - center) / ySupport).toFloat())
                w[sy - start] = value
                sum += value
            }
            if (sum != 0f) for (i in w.indices) w[i] /= sum
            yStart[dy] = start
            yWeights[dy] = w
        }

        val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val srcRow = IntArray(sw)
        val hCache = HashMap<Int, FloatArray>()
        val accum = FloatArray(dstW * 4)
        val outRow = IntArray(dstW)

        for (dy in 0 until dstH) {
            val start = yStart[dy]
            val weights = yWeights[dy]!!
            if (dy > 0) {
                val minKeep = start
                val it = hCache.keys.iterator()
                while (it.hasNext()) {
                    if (it.next() < minKeep) it.remove()
                }
            }
            java.util.Arrays.fill(accum, 0f)
            for (k in weights.indices) {
                val sy = (start + k).coerceIn(0, sh - 1)
                val w = weights[k]
                val h = hCache[sy] ?: horizontalRow(
                    src, srcRow, sw, dstW, xStart, xWeights, sy, linearLight,
                ).also { hCache[sy] = it }
                var i = 0
                while (i < accum.size) {
                    accum[i] += h[i] * w
                    i++
                }
            }
            var x = 0
            while (x < dstW) {
                val b = x * 4
                val a = accum[b + 3].coerceIn(0f, 1f)
                val r = accum[b].coerceIn(0f, 1f)
                val g = accum[b + 1].coerceIn(0f, 1f)
                val bl = accum[b + 2].coerceIn(0f, 1f)
                val ri = if (linearLight) LINEAR_TO_SRGB[(r * LUT_SIZE).toInt().coerceIn(0, LUT_SIZE)] else (r * 255f).toInt()
                val gi = if (linearLight) LINEAR_TO_SRGB[(g * LUT_SIZE).toInt().coerceIn(0, LUT_SIZE)] else (g * 255f).toInt()
                val bi = if (linearLight) LINEAR_TO_SRGB[(bl * LUT_SIZE).toInt().coerceIn(0, LUT_SIZE)] else (bl * 255f).toInt()
                outRow[x] = ((a * 255f + 0.5f).toInt() shl 24) or (ri shl 16) or (gi shl 8) or bi
                x++
            }
            out.setPixels(outRow, 0, dstW, 0, dy, dstW, 1)
        }
        return out
    }

    private fun horizontalRow(
        src: Bitmap,
        srcRow: IntArray,
        sw: Int,
        dstW: Int,
        xStart: IntArray,
        xWeights: Array<FloatArray?>,
        sy: Int,
        linearLight: Boolean,
    ): FloatArray {
        src.getPixels(srcRow, 0, sw, 0, sy, sw, 1)
        val result = FloatArray(dstW * 4)
        for (dx in 0 until dstW) {
            val start = xStart[dx]
            val weights = xWeights[dx]!!
            var r = 0f
            var g = 0f
            var b = 0f
            var a = 0f
            for (k in weights.indices) {
                val sx = (start + k).coerceIn(0, sw - 1)
                val p = srcRow[sx]
                val w = weights[k]
                val pr = (p ushr 16) and 0xFF
                val pg = (p ushr 8) and 0xFF
                val pb = p and 0xFF
                val pa = (p ushr 24) and 0xFF
                if (linearLight) {
                    r += SRGB_TO_LINEAR[pr] * w
                    g += SRGB_TO_LINEAR[pg] * w
                    b += SRGB_TO_LINEAR[pb] * w
                } else {
                    r += pr * w
                    g += pg * w
                    b += pb * w
                }
                a += pa * w
            }
            val base = dx * 4
            result[base] = r
            result[base + 1] = g
            result[base + 2] = b
            result[base + 3] = a / 255f
            if (!linearLight) {
                result[base] /= 255f
                result[base + 1] /= 255f
                result[base + 2] /= 255f
            }
        }
        return result
    }

    private fun kernel(t: Float): Float {
        val x = abs(t)
        if (x >= A) return 0f
        return if (x < 1e-6f) {
            1f
        } else {
            val pix = Math.PI.toFloat() * x
            (sin(pix) / pix) * (sin(pix / A) / (pix / A))
        }
    }
}

/**
 * Fast O(1)-per-pixel 3-pass separable box blur approximating a true Gaussian kernel.
 *
 * v0.2.32: uses a precomputed integer division LUT (`256 * window` entries) to eliminate millions
 * of integer divisions in the inner pixel loops while preserving bit-exact output.
 */
object BackgroundBlur {
    fun blur(src: Bitmap, radiusPx: Float): Bitmap {
        val r = radiusPx.roundToInt().coerceIn(0, 64)
        if (r <= 0 || src.width < 2 || src.height < 2) return src
        val w = src.width
        val h = src.height
        val pixA = IntArray(w * h)
        val pixB = IntArray(w * h)
        src.getPixels(pixA, 0, w, 0, 0, w, h)
        blurPixelsInPlace(pixA, pixB, w, h, r)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixA, 0, w, 0, 0, w, h)
        return out
    }

    /** Pure-JVM testable 3-pass sliding-window box blur on ARGB pixel buffers. */
    internal fun blurPixelsInPlace(pixA: IntArray, pixB: IntArray, w: Int, h: Int, radius: Int) {
        val rBox = radius.coerceIn(1, 64)
        val window = rBox * 2 + 1
        val divLut = IntArray(256 * window) { it / window }
        repeat(3) {
            boxBlurHorizontal(pixA, pixB, w, h, rBox, divLut)
            boxBlurVertical(pixB, pixA, w, h, rBox, divLut)
        }
    }

    private fun boxBlurHorizontal(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        r: Int,
        divLut: IntArray,
    ) {
        val maxX = w - 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var sa = 0
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = src[rowOffset + i.coerceIn(0, maxX)]
                sa += (c ushr 24) and 0xFF
                sr += (c ushr 16) and 0xFF
                sg += (c ushr 8) and 0xFF
                sb += c and 0xFF
            }
            for (x in 0 until w) {
                dst[rowOffset + x] =
                    (divLut[sa] shl 24) or (divLut[sr] shl 16) or (divLut[sg] shl 8) or divLut[sb]
                val addIdx = (x + r + 1).coerceAtMost(maxX)
                val subIdx = (x - r).coerceAtLeast(0)
                val add = src[rowOffset + addIdx]
                val sub = src[rowOffset + subIdx]
                sa += ((add ushr 24) and 0xFF) - ((sub ushr 24) and 0xFF)
                sr += ((add ushr 16) and 0xFF) - ((sub ushr 16) and 0xFF)
                sg += ((add ushr 8) and 0xFF) - ((sub ushr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        r: Int,
        divLut: IntArray,
    ) {
        val maxY = h - 1
        for (x in 0 until w) {
            var sa = 0
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = src[i.coerceIn(0, maxY) * w + x]
                sa += (c ushr 24) and 0xFF
                sr += (c ushr 16) and 0xFF
                sg += (c ushr 8) and 0xFF
                sb += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] =
                    (divLut[sa] shl 24) or (divLut[sr] shl 16) or (divLut[sg] shl 8) or divLut[sb]
                val addIdx = (y + r + 1).coerceAtMost(maxY)
                val subIdx = (y - r).coerceAtLeast(0)
                val add = src[addIdx * w + x]
                val sub = src[subIdx * w + x]
                sa += ((add ushr 24) and 0xFF) - ((sub ushr 24) and 0xFF)
                sr += ((add ushr 16) and 0xFF) - ((sub ushr 16) and 0xFF)
                sg += ((add ushr 8) and 0xFF) - ((sub ushr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }
}

/** Small bitmap cache for the Lanczos-scaled export background (source stamp + target size key). */
object ScaledFaceCache {
    private val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun clear() {
        try { cache.evictAll() } catch (_: Throwable) {}
    }

    fun get(path: String?, src: Bitmap, dstWidth: Int, dstHeight: Int): Bitmap {
        val key = (path ?: "") + "@" + FaceImageLoader.fileStamp(path) +
            "@" + dstWidth + "x" + dstHeight
        cache.get(key)?.let { if (!it.isRecycled) return it }
        val started = System.nanoTime()
        val scaled = runCatching { Lanczos3.scale(src, dstWidth, dstHeight) }.getOrDefault(src)
        Log.i(
            "OH_MY_NFC_CARD_PERF",
            "lanczos scale ${src.width}x${src.height}->${dstWidth}x$dstHeight " +
                "ms=${(System.nanoTime() - started) / 1_000_000}",
        )
        if (scaled !== src) try { cache.put(key, scaled) } catch (_: Throwable) {}
        return scaled
    }
}
