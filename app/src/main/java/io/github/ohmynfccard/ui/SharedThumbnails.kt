package io.github.ohmynfccard.ui

import android.content.Context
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

/** Shared thumbnail / launcher-icon composables reused by both Miuix and COUI screens. */
/**
 * Reads the real launcher icon (the same AdaptiveIconDrawable the desktop uses); avoids drawing a
 * look-alike vector and works with adaptive icons that Compose painterResource cannot decode.
 */
@Composable
internal fun rememberLauncherIconBitmap(ctx: Context): ImageBitmap? {
    return remember(ctx) {
        runCatching {
            val drawable = ctx.packageManager.getApplicationIcon(ctx.packageName)
            val size = 256
            val bitmap = android.graphics.Bitmap.createBitmap(
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(bitmap)
            if (drawable is android.graphics.drawable.AdaptiveIconDrawable) {
                drawable.setBounds(0, 0, size, size)
                val maskPath: android.graphics.Path? = if (
                    android.os.Build.VERSION.SDK_INT >= 33
                ) {
                    runCatching { drawable.iconMask }.getOrNull()
                } else {
                    null
                }
                canvas.save()
                if (maskPath != null && !maskPath.isEmpty) {
                    val bounds = android.graphics.RectF()
                    maskPath.computeBounds(bounds, true)
                    if (bounds.width() > 0f && bounds.height() > 0f) {
                        val scaleX = size / bounds.width()
                        val scaleY = size / bounds.height()
                        val matrix = android.graphics.Matrix()
                        matrix.setScale(scaleX, scaleY)
                        matrix.postTranslate(-bounds.left * scaleX, -bounds.top * scaleY)
                        maskPath.transform(matrix)
                    }
                    canvas.clipPath(maskPath)
                }
                drawable.background?.let { layer ->
                    layer.setBounds(0, 0, size, size)
                    layer.draw(canvas)
                }
                drawable.foreground?.let { layer ->
                    layer.setBounds(0, 0, size, size)
                    layer.draw(canvas)
                }
                canvas.restore()
            } else {
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
            }
            bitmap.asImageBitmap()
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
 */
private object ThumbnailBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    fun get(key: String): ImageBitmap? = cache.get(key)?.takeIf { it.width > 0 && it.height > 0 }

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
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
    val cacheKey = "card|${card.key.fileKey}|${cfg.version}|${cfg.hasCustomFace}|" +
        "${card.lastSeen}|${card.faceUrl}|$thumbTargetPx|$refreshToken"
    val bitmap by produceState<ImageBitmap?>(
        initialValue = ThumbnailBitmapCache.get(cacheKey),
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
            ThumbnailBitmapCache.put(cacheKey, loaded)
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
    val cacheKey = "type|$type|${cfg.version}|${cfg.hasCustomFace}|$walletPackage|$refreshToken"
    val bitmap by produceState<ImageBitmap?>(
        initialValue = if (cfg.hasCustomFace) ThumbnailBitmapCache.get(cacheKey) else null,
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
            ThumbnailBitmapCache.put(cacheKey, loaded)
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
