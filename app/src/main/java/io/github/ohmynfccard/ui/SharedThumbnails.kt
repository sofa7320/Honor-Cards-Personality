package io.github.ohmynfccard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.ui.components.MiuixSymbolIcon
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.github.ohmynfccard.ui.CardTypeUi
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import io.github.ohmynfccard.FaceImageLoader
import io.github.ohmynfccard.data.CardFaceConfig
import io.github.ohmynfccard.data.CardInfo
import io.github.ohmynfccard.data.CardKey
import io.github.ohmynfccard.data.FaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.squircle.squircleBorder

/** 
 * 应用图标 compose
 */
@Composable
internal fun rememberLauncherIconBitmap(ctx: Context): ImageBitmap? {
    return remember(ctx) {
        runCatching {
            val drawable = ctx.packageManager.getApplicationIcon(ctx.packageName)
            val artwork = if (drawable is AdaptiveIconDrawable) {
                drawable.foreground ?: drawable
            } else {
                drawable
            }
            val size = 256
            val naturalSize = maxOf(artwork.intrinsicWidth, artwork.intrinsicHeight)
            val rasterSize = naturalSize.coerceIn(size, 512)
            val raw = Bitmap.createBitmap(rasterSize, rasterSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(raw)
            artwork.setBounds(0, 0, rasterSize, rasterSize)
            artwork.draw(canvas)

            var left = rasterSize
            var top = rasterSize
            var right = -1
            var bottom = -1
            val pixels = IntArray(rasterSize * rasterSize)
            raw.getPixels(pixels, 0, rasterSize, 0, 0, rasterSize, rasterSize)
            for (y in 0 until rasterSize) {
                val row = y * rasterSize
                for (x in 0 until rasterSize) {
                    if ((pixels[row + x] ushr 24) > 8) {
                        if (x < left) left = x
                        if (x > right) right = x
                        if (y < top) top = y
                        if (y > bottom) bottom = y
                    }
                }
            }
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            if (right >= left && bottom >= top) {
                val cropped = Bitmap.createBitmap(raw, left, top, right - left + 1, bottom - top + 1)
                Canvas(out).drawBitmap(
                    cropped,
                    null,
                    Rect(0, 0, size, size),
                    Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG),
                )
            } else {
                Canvas(out).drawBitmap(
                    raw,
                    null,
                    Rect(0, 0, size, size),
                    Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG),
                )
            }
            out.asImageBitmap()
        }.getOrNull()
    }
}

/**
 * Last decoded thumbnail bitmaps keyed by inputs that affect the rendered face.
 *
 * Tab switches dispose and recreate [HomeScreen] (and its [produceState]), so without this cache
 * every row restarts from `null` and flashes the default type icon until the IO load completes.
 * Keeping the last bitmap lets returning tabs render the real thumbnail on the first frame; keys
 * still include config version / refresh token so edits invalidate naturally.
 *
 * Because the transient keys (refresh token / config version) can change between frames while the
 * same card is being reshown, an extra "latest by stable identity" layer backs the first frame:
 * re-entering the home tab starts with a fresh controller whose refresh token differs from the
 * one cached before the viewer left, which used to miss the exact key and flash the dark
 * placeholder for a frame. The stable entry keeps the previous bitmap visible until the new load
 * finishes (stale-while-revalidate).
 */
private object ThumbnailBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(64)
    private val latestByStableKey = LruCache<String, ImageBitmap>(64)

    fun get(key: String): ImageBitmap? = cache.get(key)?.takeIf { it.width > 0 && it.height > 0 }

    fun getLatest(stableKey: String): ImageBitmap? =
        latestByStableKey.get(stableKey)?.takeIf { it.width > 0 && it.height > 0 }

    fun put(key: String, stableKey: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
        latestByStableKey.put(stableKey, bitmap)
    }
}

@Composable
internal fun CardFaceRowThumbnail(
    ctx: Context,
    card: CardInfo,
    cfg: CardFaceConfig,
    refreshToken: Int,
    borderColor: Color? = null,
) {
    val density = LocalDensity.current
    val thumbTargetPx = with(density) { 120.dp.toPx().toInt() }.coerceIn(96, 640)
    val stableKey = "card|${card.key.fileKey}|${cfg.hasCustomFace}|$thumbTargetPx"
    val cacheKey = "$stableKey|${cfg.version}|${card.lastSeen}|${card.faceUrl}|$refreshToken"
    val bitmap by produceState<ImageBitmap?>(
        initialValue = ThumbnailBitmapCache.get(cacheKey)
            ?: ThumbnailBitmapCache.getLatest(stableKey),
        cacheKey,
    ) {
        val loaded = withContext(Dispatchers.IO) {
            val wallet = card.walletPackage.takeIf { it.isNotBlank() }
            var file = if (cfg.hasCustomFace) {
                FaceRepository.exportFileFor(ctx, card.type, card.key.id, wallet)
            } else {
                FaceRepository.ensureOriginalFace(ctx, card)
            }
            if (file == null && !card.faceUrl.isNullOrBlank()) {
                file = io.github.ohmynfccard.ui.util.FaceUrlFallback.ensureDownloaded(
                    ctx, card.type, card.key.id, card.faceUrl,
                )
            }
            file?.let { f ->
                FaceImageLoader.load(f.absolutePath, thumbTargetPx)?.asImageBitmap()
            }
        }
        if (loaded != null) {
            ThumbnailBitmapCache.put(cacheKey, stableKey, loaded)
            value = loaded
        } else {
            value = null
        }
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .width(104.dp)
            .height(64.dp)
            .squircleClip(11.dp)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF343A46), Color(0xFF1C1F26)),
                ),
            )
            .squircleBorder(
                width = 0.5.dp,
                color = borderColor ?: MiuixTheme.colorScheme.outline.copy(alpha = 0.45f),
                cornerRadius = 11.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiuixSymbolIcon(
                symbol = CardTypeUi.icon(card.type),
                contentDescription = null,
                tint = Color(0x88FFFFFF),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
internal fun TypeDefaultThumbnail(
    ctx: Context,
    type: String,
    cfg: CardFaceConfig,
    refreshToken: Int,
    walletPackage: String? = null,
    placeholderBg: Color? = null,
    borderColor: Color? = null,
    iconTint: Color? = null,
) {
    val stableKey = "type|$type|${cfg.hasCustomFace}|$walletPackage"
    val cacheKey = "$stableKey|${cfg.version}|$refreshToken"
    val bitmap by produceState<ImageBitmap?>(
        initialValue = if (cfg.hasCustomFace) {
            ThumbnailBitmapCache.get(cacheKey) ?: ThumbnailBitmapCache.getLatest(stableKey)
        } else {
            null
        },
        cacheKey,
    ) {
        val loaded = withContext(Dispatchers.IO) {
            if (!cfg.hasCustomFace) {
                null
            } else {
                FaceRepository.exportFileFor(ctx, type, CardKey.TYPE_DEFAULT_ID, walletPackage)
                    ?.let { file ->
                        FaceImageLoader.load(file.absolutePath, 320)?.asImageBitmap()
                    }
            }
        }
        if (loaded != null) {
            ThumbnailBitmapCache.put(cacheKey, stableKey, loaded)
            value = loaded
        } else {
            value = null
        }
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .width(104.dp)
            .height(64.dp)
            .squircleClip(11.dp)
            .background(placeholderBg ?: MiuixTheme.colorScheme.secondaryVariant)
            .squircleBorder(
                width = 0.5.dp,
                color = borderColor ?: MiuixTheme.colorScheme.outline.copy(alpha = 0.45f),
                cornerRadius = 11.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiuixSymbolIcon(
                symbol = CardTypeUi.icon(type),
                contentDescription = null,
                tint = iconTint ?: MiuixTheme.colorScheme.onSecondaryVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
