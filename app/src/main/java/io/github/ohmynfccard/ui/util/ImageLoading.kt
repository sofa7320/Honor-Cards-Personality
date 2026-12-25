package io.github.ohmynfccard.ui.util

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.ohmynfccard.FaceImageLoader
import io.github.ohmynfccard.data.StickerKind
import io.github.ohmynfccard.data.StickerSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Loads the source face image for the live preview (off the main thread). */
@Composable
fun rememberFaceImageBitmap(path: String?, maxDimension: Int = 2048): ImageBitmap? {
    // Non-blocking memory cache seed so returning/re-opening the editor has zero first-frame hitch.
    val cachedInitial = remember(path, maxDimension) {
        FaceImageLoader.peekCached(path, maxDimension)?.asImageBitmap()
    }
    val state by produceState<ImageBitmap?>(initialValue = cachedInitial, path, maxDimension) {
        if (path.isNullOrEmpty()) {
            value = null
            return@produceState
        }
        // 多次尝试避免某次卡面图片获取失败导致黑屏
        repeat(4) { attempt ->
            val loaded = withContext(Dispatchers.IO) {
                // 在 I/O 线程上检查 fileStamp
                val stamp = FaceImageLoader.fileStamp(path)
                if (stamp == 0L) null else FaceImageDecoder.decode(path, maxDimension)?.asImageBitmap()
            }
            if (loaded != null) {
                value = loaded
                return@produceState
            }
            if (attempt < 3) delay(180L * (attempt + 1))
        }
        value = null
    }
    return state
}

/** Loads all image-sticker bitmaps for a config (keyed by sticker id). */
@Composable
fun rememberStickerBitmaps(stickers: List<StickerSpec>): Map<String, ImageBitmap> {
    val paths = remember(stickers) {
        stickers.asSequence()
            .filter { it.kind == StickerKind.IMAGE && !it.imagePath.isNullOrEmpty() }
            .associate { it.id to it.imagePath!! }
    }
    val state by produceState<Map<String, ImageBitmap>>(initialValue = emptyMap(), paths) {
        if (paths.isEmpty()) {
            value = emptyMap()
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val out = HashMap<String, ImageBitmap>(paths.size)
            for ((id, path) in paths) {
                FaceImageDecoder.decode(path, 1024)?.let { out[id] = it.asImageBitmap() }
            }
            out
        }
    }
    return state
}

/** Minimal decoder used by the UI; the renderer has its own cache for provider-side use. */
internal object FaceImageDecoder {
    fun decode(path: String, maxDimension: Int): Bitmap? {
        io.github.ohmynfccard.FaceImageLoader.load(path, maxDimension)?.let { return it }
        // Round 26: fallback decode when the cached/Lanczos path fails (large or unusual images),
        // so the preview never silently stays empty.
        return try {
            val opts = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeFile(path, opts)
            var sample = 1
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                val longSide = maxOf(opts.outWidth, opts.outHeight)
                while (longSide / (sample * 2) >= maxDimension) sample *= 2
            }
            val decoded = android.graphics.BitmapFactory.decodeFile(
                path,
                android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
            android.util.Log.e(
                "OH_MY_NFC_CARD_PERF",
                "preview decode fallback path=$path max=$maxDimension ok=${decoded != null}",
            )
            decoded
        } catch (t: Throwable) {
            android.util.Log.e("OH_MY_NFC_CARD_PERF", "preview decode failed path=$path", t)
            null
        }
    }
}



