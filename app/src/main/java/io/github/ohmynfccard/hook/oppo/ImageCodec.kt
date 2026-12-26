package io.github.ohmynfccard.hook.oppo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/** 压缩为 JPEG */
internal fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray? {
    return try {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    } catch (_: Throwable) {
        null
    }
}

/** 好友模块约束：源图长边不超过 1600，JPEG 从 q88 逐级降到不超过 700KB。 */
internal fun shrink(bytes: ByteArray): ByteArray? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > HookState.MAX_FACE_LONG_SIDE * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide > HookState.MAX_FACE_LONG_SIDE) {
            val scale = HookState.MAX_FACE_LONG_SIDE.toFloat() / longSide
            val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        var quality = 88
        var out: ByteArray? = null
        while (quality >= 40) {
            val candidate = encodeJpeg(bitmap, quality) ?: break
            if (candidate.size <= HookState.MAX_FACE_BYTES || quality == 40) {
                out = candidate
                break
            }
            quality -= 8
        }
        bitmap.recycle()
        out
    } catch (_: Throwable) {
        null
    }
}
