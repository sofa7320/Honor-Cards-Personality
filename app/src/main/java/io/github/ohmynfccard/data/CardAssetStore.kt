package io.github.ohmynfccard.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import io.github.ohmynfccard.FaceImageLoader
import io.github.ohmynfccard.FaceTypefaces
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max

/**
 * Manages local media assets owned by the panel: imported background/sticker bitmaps,
 * custom `.ttf`/`.otf` fonts, and wallet original-face snapshots (hook capture + CDN cache).
 *
 * Extracted from [FaceRepository] to keep config/report storage separate from bitmap & network IO.
 */
object CardAssetStore {
    private const val TAG = "OH_MY_NFC_CARD_IMPORT"

    /** Upper bound for an imported font file (32 MiB; large CJK fonts are commonly ~10 MiB). */
    private const val MAX_FONT_BYTES = 32L * 1024L * 1024L

    /** Upper bound for a single downloaded wallet CDN card-face image. */
    private const val MAX_DOWNLOAD_BYTES = 16 * 1024 * 1024

    // ------------------------------------------------------------------ image import

    fun importSourceImageOutcome(ctx: Context, uri: Uri): FaceRepository.ImportResult =
        importBitmap(ctx, uri, maxDimension = 2560, png = false, prefix = "img")

    fun importStickerImageOutcome(ctx: Context, uri: Uri): FaceRepository.ImportResult =
        importBitmap(ctx, uri, maxDimension = 1024, png = true, prefix = "stk")

    fun importSampleImageOutcome(ctx: Context): FaceRepository.ImportResult {
        return try {
            val resId = ctx.resources.getIdentifier("sample_face", "raw", ctx.packageName)
            if (resId == 0) return FaceRepository.ImportResult(null, "内置示例图缺失")
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bitmap = ctx.resources.openRawResource(resId).use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return FaceRepository.ImportResult(null, "内置示例图解码失败")
            val path = try {
                writeBitmapToImages(ctx, bitmap, png = false, prefix = "img_sample")
            } finally {
                bitmap.recycle()
            }
            if (path != null) {
                FaceRepository.ImportResult(path)
            } else {
                FaceRepository.ImportResult(null, "保存图片失败")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "sample import failed", t)
            FaceRepository.ImportResult(null, friendlyImportError(t))
        }
    }

    private fun importBitmap(
        ctx: Context,
        uri: Uri,
        maxDimension: Int,
        png: Boolean,
        prefix: String,
    ): FaceRepository.ImportResult {
        return try {
            val resolver = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val opened = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
                true
            } ?: false
            if (!opened) {
                Log.e(TAG, "import failed uri=${OpLog.maskUrl(uri.toString())}: cannot open stream")
                return FaceRepository.ImportResult(null, "无法读取所选文件")
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                Log.e(TAG, "import failed uri=${OpLog.maskUrl(uri.toString())}: unsupported image (w=${bounds.outWidth}, h=${bounds.outHeight})")
                return FaceRepository.ImportResult(null, "不支持的图片格式")
            }
            var sample = 1
            val longSide = max(bounds.outWidth, bounds.outHeight)
            while (longSide / (sample * 2) >= maxDimension) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: run {
                Log.e(TAG, "import failed uri=${OpLog.maskUrl(uri.toString())}: decode returned null (sample=$sample)")
                return FaceRepository.ImportResult(null, "图片解码失败")
            }
            val path = try {
                writeBitmapToImages(ctx, bitmap, png = png, prefix = prefix)
            } finally {
                bitmap.recycle()
            }
            if (path == null) {
                Log.e(TAG, "import failed uri=${OpLog.maskUrl(uri.toString())}: could not write output")
                FaceRepository.ImportResult(null, "保存图片失败")
            } else {
                FaceRepository.ImportResult(path)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "import failed uri=${OpLog.maskUrl(uri.toString())}", t)
            FaceRepository.ImportResult(null, friendlyImportError(t))
        }
    }

    private fun writeBitmapToImages(
        ctx: Context,
        bitmap: Bitmap,
        png: Boolean,
        prefix: String,
    ): String? {
        return try {
            val dir = File(ctx.filesDir, FaceRepository.IMAGE_DIR).apply { mkdirs() }
            val name = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}." +
                if (png) "png" else "jpg"
            val out = File(dir, name)
            val ok = AtomicFiles.writeStream(out) { stream ->
                if (png) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                } else {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                }
            }
            if (ok && out.isFile && out.length() > 0L) out.absolutePath else null
        } catch (t: Throwable) {
            Log.e(TAG, "write imported bitmap failed", t)
            null
        }
    }

    // ------------------------------------------------------------------ original wallet face

    fun originalsDir(ctx: Context): File = File(ctx.filesDir, FaceRepository.ORIGINALS_DIR)

    fun cacheOriginalsDir(ctx: Context): File = File(ctx.filesDir, FaceRepository.CACHE_ORIGINAL_DIR)

    fun originalSnapshotFile(ctx: Context, type: String, id: String): File? {
        if (id == CardKey.TYPE_DEFAULT_ID) return null
        val sha = Hashing.sha256Hex(CardKey(type, id).fileKey)
        val hooked = File(originalsDir(ctx), "$sha.jpg")
        if (hooked.isFile && hooked.length() > 0L) return hooked
        val cached = File(cacheOriginalsDir(ctx), "$sha.jpg")
        return if (cached.isFile && cached.length() > 0L) cached else null
    }

    fun ensureOriginalFace(ctx: Context, card: CardInfo): File? {
        val hooked = originalSnapshotFile(ctx, card.type, card.key.id)
        val url = card.faceUrl
        if (url.isNullOrBlank() || card.key.id == CardKey.TYPE_DEFAULT_ID) return hooked
        val sha = Hashing.sha256Hex(card.key.fileKey)
        val downloaded = File(cacheOriginalsDir(ctx), "$sha.jpg")
        if (!downloaded.isFile || downloaded.length() <= 0L) {
            try {
                downloadFaceToFile(url, downloaded)
            } catch (t: Throwable) {
                Log.w(TAG, "original face download failed url=${OpLog.maskUrl(url)}", t)
            }
        }
        val hookSide = hooked?.let { longSideOf(it) } ?: 0
        val dlSide = if (downloaded.isFile) longSideOf(downloaded) else 0
        return when {
            dlSide > hookSide -> downloaded
            hooked != null -> hooked
            downloaded.isFile && downloaded.length() > 0L -> downloaded
            else -> null
        }
    }

    fun useOriginalAsSource(ctx: Context, type: String, id: String): FaceRepository.ImportResult {
        val sha = Hashing.sha256Hex(CardKey(type, id).fileKey)
        val candidates = listOfNotNull(
            File(originalsDir(ctx), "$sha.jpg").takeIf { it.isFile && it.length() > 0L },
            File(cacheOriginalsDir(ctx), "$sha.jpg").takeIf { it.isFile && it.length() > 0L },
        ).sortedByDescending { longSideOf(it) }
        val snapshot = candidates.firstOrNull()
            ?: return FaceRepository.ImportResult(null, "尚未获取到钱包当前卡面")
        return try {
            val dir = File(ctx.filesDir, FaceRepository.IMAGE_DIR).apply { mkdirs() }
            val ext = if (fileLooksLikePng(snapshot)) "png" else "jpg"
            val target = File(
                dir,
                "img_current_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext",
            )
            val ok = AtomicFiles.writeStream(target) { output ->
                snapshot.inputStream().use { input -> input.copyTo(output) }
            }
            if (ok && target.isFile && target.length() > 0L) {
                FaceRepository.ImportResult(target.absolutePath)
            } else {
                FaceRepository.ImportResult(null, "保存图片失败")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "use original as source failed", t)
            FaceRepository.ImportResult(null, friendlyImportError(t))
        }
    }

    private fun downloadFaceToFile(url: String, target: File) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code")
            }
            val bytes = connection.inputStream.use { stream ->
                val buffer = ByteArray(64 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DOWNLOAD_BYTES) throw IOException("face image too large")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
            var sample = 1
            val longSide = max(bounds.outWidth, bounds.outHeight)
            while (longSide / (sample * 2) >= 4096) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return
            try {
                AtomicFiles.writeStream(target) { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                }
                FaceImageLoader.evict(target.absolutePath)
            } finally {
                bitmap.recycle()
            }
        } finally {
            try { connection?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun longSideOf(file: File): Int {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            max(bounds.outWidth, bounds.outHeight).coerceAtLeast(0)
        } catch (_: Throwable) {
            0
        }
    }

    private fun fileLooksLikePng(file: File): Boolean {
        return try {
            val head = ByteArray(8)
            val n = file.inputStream().use { it.read(head) }
            n >= 4 &&
                head[0] == 0x89.toByte() &&
                head[1] == 0x50.toByte() &&
                head[2] == 0x4E.toByte() &&
                head[3] == 0x47.toByte()
        } catch (_: Throwable) {
            false
        }
    }

    // ------------------------------------------------------------------ custom fonts

    fun fontsDir(ctx: Context): File = File(ctx.filesDir, FaceRepository.FONT_DIR)

    fun importFontOutcome(ctx: Context, uri: Uri): FaceRepository.ImportResult {
        OpLog.record(ctx, "font", "import", OpLog.maskUrl(uri.toString()))
        var temp: File? = null
        return try {
            val resolver = ctx.contentResolver
            val extension = guessFontExtension(ctx, uri)
            val dir = fontsDir(ctx).apply { mkdirs() }
            val target = File(
                dir,
                "font_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension",
            )
            temp = AtomicFiles.tempFileFor(target)
            var total = 0L
            var tooLarge = false
            resolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FONT_BYTES) {
                            tooLarge = true
                            break
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return FaceRepository.ImportResult(null, "无法读取字体文件")
            if (tooLarge) {
                temp.delete()
                return FaceRepository.ImportResult(null, "字体文件过大（超过 32 MB）")
            }
            if (total <= 0L) {
                temp.delete()
                return FaceRepository.ImportResult(null, "字体文件为空")
            }
            if (runCatching { Typeface.createFromFile(temp) }.getOrNull() == null) {
                temp.delete()
                return FaceRepository.ImportResult(null, "不是有效的字体文件")
            }
            if (!AtomicFiles.replace(temp, target)) {
                temp.delete()
                return FaceRepository.ImportResult(null, "保存字体失败")
            }
            FaceTypefaces.invalidate()
            FaceRepository.ImportResult(target.absolutePath)
        } catch (t: Throwable) {
            Log.e(TAG, "font import failed uri=${OpLog.maskUrl(uri.toString())}", t)
            try { temp?.delete() } catch (_: Throwable) {}
            FaceRepository.ImportResult(null, friendlyImportError(t))
        }
    }

    private fun guessFontExtension(ctx: Context, uri: Uri): String {
        val name = runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        return if (name?.lowercase().orEmpty().endsWith(".otf")) "otf" else "ttf"
    }

    internal fun friendlyImportError(t: Throwable): String = when (t) {
        is SecurityException -> "无读取权限（SecurityException）"
        is OutOfMemoryError -> "图片过大（内存不足）"
        is IOException -> {
            val detail = t.message?.take(80)?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            "无法读取文件（IO：$detail）"
        }
        else -> t.javaClass.simpleName + (t.message?.let { "：" + it.take(80) } ?: "")
    }
}
