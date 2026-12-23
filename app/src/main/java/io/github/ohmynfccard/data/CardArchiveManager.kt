package io.github.ohmynfccard.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import io.github.ohmynfccard.BuildConfig
import io.github.ohmynfccard.FaceRenderer
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 处理卡片配置存储/导入/导出
 */
object CardArchiveManager {
    private const val TAG = "OH_MY_NFC_CARD_IMPORT"

    private const val MAX_ZIP_BYTES = 128L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 256
    private const val EXPORT_CACHE_DIR = "exports"

    private val fileStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val isoStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXX", Locale.US)

    /** 分享文件默认文件名 */
    fun defaultCardZipFileName(key: CardKey, title: String): String {
        val stamp = fileStampFormatter.format(Instant.now().atZone(ZoneId.systemDefault()))
        return cardZipFileName(key, title, stamp)
    }

    internal fun cardZipFileName(key: CardKey, title: String, stamp: String): String =
        "${safeExportBaseName(key, title)}_$stamp.zip"

    /** 导出 zip 卡面配置到指定位置 */
    fun exportCardZipToUri(
        ctx: Context,
        uri: Uri,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
    ): FaceRepository.ImportResult {
        logZipExport(ctx, key, title)
        return try {
            val out = ctx.contentResolver.openOutputStream(uri, "wt")
                ?: return FaceRepository.ImportResult(null, "无法打开目标文件")
            out.use { writeCardZip(ctx, key, cfg, title, it) }
            FaceRepository.ImportResult("saved")
        } catch (t: Throwable) {
            Log.e(TAG, "zip export to uri failed key=${OpLog.maskKey(key.fileKey)}", t)
            FaceRepository.ImportResult(null, "保存失败：" + CardAssetStore.friendlyImportError(t))
        }
    }

    /** 生成 zip 卡面配置 */
    fun exportCardZipToCache(
        ctx: Context,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
    ): FaceRepository.ImportResult {
        logZipExport(ctx, key, title)
        val dir = File(ctx.cacheDir, EXPORT_CACHE_DIR).apply { mkdirs() }
        val target = File(dir, defaultCardZipFileName(key, title))
        return try {
            target.outputStream().use { writeCardZip(ctx, key, cfg, title, it) }
            dir.listFiles()?.forEach { old ->
                if (old.isFile && old.absolutePath != target.absolutePath) {
                    try { old.delete() } catch (_: Throwable) {}
                }
            }
            FaceRepository.ImportResult(target.absolutePath)
        } catch (t: Throwable) {
            try { target.delete() } catch (_: Throwable) {}
            Log.e(TAG, "zip export to cache failed key=${OpLog.maskKey(key.fileKey)}", t)
            FaceRepository.ImportResult(null, "生成分享文件失败：" + CardAssetStore.friendlyImportError(t))
        }
    }

    private fun logZipExport(ctx: Context, key: CardKey, title: String) {
        OpLog.record(ctx, "zip", "export", "key=${OpLog.maskKey(key.fileKey)} title=$title")
    }

    private fun writeCardZip(
        ctx: Context,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
        out: OutputStream,
    ) {
        val now = Instant.now().atZone(ZoneId.systemDefault())
        val files = LinkedHashMap<String, File>()
        val source = cfg.imagePath?.let { File(it) }?.takeIf { it.isFile }
        if (source != null) {
            val ext = source.name.substringAfterLast('.', "jpg").lowercase()
            files["source/bg.$ext"] = source
        }
        cfg.stickers.mapNotNull { it.imagePath }.forEach { p ->
            val f = File(p)
            if (f.isFile) files["images/${f.name}"] = f
        }
        cfg.stickers.mapNotNull { it.customFontPath }.distinct().forEach { p ->
            val f = File(p)
            if (f.isFile) files["fonts/${f.name}"] = f
        }
        val configJson = FaceRepository.relativize(ctx, cfg).toJson().toString(2)
        val timestamp = isoStampFormatter.format(now)
        val manifest = buildString {
            appendLine("ohmynfccard export")
            appendLine("appVersion=${BuildConfig.VERSION_NAME}")
            appendLine("exportedAt=$timestamp")
            appendLine("cardKey=${key.fileKey}")
            appendLine("cardTitle=$title")
            appendLine("sourceImage=${cfg.imagePath?.let { File(it).name } ?: "-"}")
            appendLine("stickerCount=${cfg.stickers.size}")
            appendLine("configVersion=${cfg.version}")
            appendLine("files:")
            appendLine("  manifest.txt")
            appendLine("  config.json")
            files.keys.forEach { appendLine("  $it") }
        }
        writeZipStream(out, files, configJson, manifest)
    }

    fun exportCardPng(
        ctx: Context,
        key: CardKey,
        cfg: CardFaceConfig,
        title: String,
        walletPackage: String? = null,
    ): FaceRepository.ImportResult {
        OpLog.record(ctx, "png", "export", "key=${OpLog.maskKey(key.fileKey)} title=$title")
        if (cfg.imagePath == null && cfg.stickers.isEmpty()) {
            return FaceRepository.ImportResult(null, "请先选择底图或添加贴纸后再导出")
        }
        var bitmap: Bitmap? = null
        return try {
            bitmap = FaceRenderer.render(ctx, cfg, walletPackage = walletPackage)
                ?: return FaceRepository.ImportResult(null, "渲染卡面失败，请检查底图后重试")
            val stamp = fileStampFormatter.format(Instant.now().atZone(ZoneId.systemDefault()))
            val safeTitle = safeExportBaseName(key, title)
            val fileName = "${safeTitle}_$stamp.png"
            writeToDownloads(ctx, fileName, "image/png") { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("PNG 编码失败")
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "png export failed key=${OpLog.maskKey(key.fileKey)}", t)
            FaceRepository.ImportResult(null, "导出失败：" + CardAssetStore.friendlyImportError(t))
        } finally {
            bitmap?.recycle()
        }
    }

    fun importCardZip(ctx: Context, uri: Uri): FaceRepository.CardZipImport {
        OpLog.record(ctx, "zip", "import", OpLog.maskUrl(uri.toString()))
        val resolver = ctx.contentResolver
        val tempRoot = File(ctx.cacheDir, "zip_import_" + UUID.randomUUID().toString().take(8))
        return try {
            tempRoot.mkdirs()
            val rootCanonical = tempRoot.canonicalFile
            var entryCount = 0
            var total = 0L
            val opened = resolver.openInputStream(uri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }
                        val name = entry.name.replace('\\', '/').trimStart('/')
                        if (name.isEmpty() || name.contains("..")) {
                            return FaceRepository.CardZipImport(null, "压缩包路径非法")
                        }
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            return FaceRepository.CardZipImport(null, "压缩包文件过多（最多 $MAX_ZIP_ENTRIES 个）")
                        }
                        val target = File(tempRoot, name)
                        val canonical = target.canonicalFile
                        if (!canonical.path.startsWith(rootCanonical.path + File.separator)) {
                            return FaceRepository.CardZipImport(null, "压缩包路径非法")
                        }
                        canonical.parentFile?.mkdirs()
                        canonical.outputStream().use { os ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_ZIP_BYTES) {
                                    return FaceRepository.CardZipImport(null, "压缩包过大（最大 128MB）")
                                }
                                os.write(buffer, 0, read)
                            }
                        }
                        zip.closeEntry()
                    }
                }
                true
            } ?: false
            if (!opened) return FaceRepository.CardZipImport(null, "无法读取所选文件")

            val configFile = File(tempRoot, FaceRepository.CONFIG_FILE).takeIf { it.isFile }
                ?: tempRoot.walkTopDown()
                    .maxDepth(2)
                    .firstOrNull { it.isFile && it.name == FaceRepository.CONFIG_FILE }
                ?: return FaceRepository.CardZipImport(null, "压缩包缺少 config.json（不是本模块导出的卡面包）")
            val json = runCatching { JSONObject(configFile.readText(Charsets.UTF_8)) }.getOrNull()
                ?: return FaceRepository.CardZipImport(null, "config.json 解析失败")
            val raw = runCatching { CardFaceConfig.fromJson(json) }.getOrNull()
                ?: return FaceRepository.CardZipImport(null, "config.json 内容无效")

            val imagesDir = File(ctx.filesDir, FaceRepository.IMAGE_DIR).apply { mkdirs() }
            val fontsDir = CardAssetStore.fontsDir(ctx).apply { mkdirs() }
            val stamp = UUID.randomUUID().toString().take(6)
            val copied = HashMap<String, String>()

            fun copyAsset(entryPath: String?, targetDir: File, folder: String): String? {
                if (entryPath.isNullOrEmpty()) return null
                copied[entryPath]?.let { return it }
                val base = entryPath.substringAfterLast('/').ifBlank { "asset" }
                val candidates = listOf(
                    File(tempRoot, entryPath),
                    File(tempRoot, "source/$base"),
                    File(tempRoot, "images/$base"),
                    File(tempRoot, "fonts/$base"),
                )
                val source = candidates.firstOrNull { it.isFile } ?: return null
                val safeBase = base.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
                val target = File(targetDir, "zip_${stamp}_$safeBase")
                source.copyTo(target, overwrite = true)
                val rel = "$folder/${target.name}"
                copied[entryPath] = rel
                return rel
            }

            var newImagePath = copyAsset(raw.imagePath, imagesDir, FaceRepository.IMAGE_DIR)
            if (newImagePath == null) {
                val sourceEntry = File(tempRoot, "source").listFiles()
                    ?.firstOrNull { it.isFile }
                if (sourceEntry != null) {
                    val target = File(imagesDir, "zip_${stamp}_${sourceEntry.name}")
                    sourceEntry.copyTo(target, overwrite = true)
                    newImagePath = "${FaceRepository.IMAGE_DIR}/${target.name}"
                }
            }

            if (raw.imagePath != null && newImagePath == null) {
                return FaceRepository.CardZipImport(null, "压缩包缺少源图（source/）")
            }

            var missingStickerAssets = 0
            val stickers = raw.stickers.mapNotNull { spec ->
                when {
                    spec.kind == StickerKind.IMAGE && !spec.imagePath.isNullOrEmpty() -> {
                        val imported = copyAsset(spec.imagePath, imagesDir, FaceRepository.IMAGE_DIR)
                        if (imported == null) {
                            missingStickerAssets++
                            null
                        } else {
                            spec.copy(imagePath = imported)
                        }
                    }
                    else -> spec
                }
            }.map { spec ->
                if (!spec.customFontPath.isNullOrEmpty()) {
                    val imported = copyAsset(spec.customFontPath, fontsDir, FaceRepository.FONT_DIR)
                    if (imported != null) spec.copy(customFontPath = imported) else spec
                } else {
                    spec
                }
            }
            if (missingStickerAssets > 0) {
                return FaceRepository.CardZipImport(null, "压缩包缺少 $missingStickerAssets 个贴纸图片（images/）")
            }

            val relativeCfg = FaceRepository.relativize(
                ctx,
                raw.copy(imagePath = newImagePath, stickers = stickers),
            )
            FaceRepository.CardZipImport(FaceRepository.absolutize(ctx, relativeCfg))
        } catch (t: Throwable) {
            Log.e(TAG, "zip import failed uri=${OpLog.maskUrl(uri.toString())}", t)
            FaceRepository.CardZipImport(null, "导入失败：" + CardAssetStore.friendlyImportError(t))
        } finally {
            try { tempRoot.deleteRecursively() } catch (_: Throwable) {}
        }
    }

    private fun writeToDownloads(
        ctx: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit,
    ): FaceRepository.ImportResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/${FaceRepository.DOWNLOAD_EXPORT_DIR}")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        writer(out)
                        out.flush()
                    } ?: throw IOException("无法打开输出流")
                    val done = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(uri, done, null, null)
                    return FaceRepository.ImportResult("Download/${FaceRepository.DOWNLOAD_EXPORT_DIR}/$fileName")
                } catch (t: Throwable) {
                    Log.e(TAG, "MediaStore download write failed, trying fallback dir", t)
                    try { resolver.delete(uri, null, null) } catch (_: Throwable) {}
                }
            }
        }
        val legacyPublic = runCatching {
            @Suppress("DEPRECATION")
            val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dir = File(base, FaceRepository.DOWNLOAD_EXPORT_DIR).apply { mkdirs() }
            val out = File(dir, fileName)
            out.outputStream().use { stream ->
                writer(stream)
                stream.flush()
            }
            out.absolutePath
        }.getOrNull()
        if (legacyPublic != null) return FaceRepository.ImportResult(legacyPublic)

        val dir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "exports").apply { mkdirs() }
        val out = File(dir, fileName)
        out.outputStream().use { stream ->
            writer(stream)
            stream.flush()
        }
        return FaceRepository.ImportResult(out.absolutePath)
    }

    private fun safeExportBaseName(key: CardKey, title: String): String =
        title.ifBlank { key.fileKey }
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .take(40)
            .ifBlank { "card" }

    private fun writeZipStream(
        out: OutputStream,
        files: Map<String, File>,
        configJson: String,
        manifest: String,
    ) {
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            put("manifest.txt", manifest.toByteArray(Charsets.UTF_8))
            put("config.json", configJson.toByteArray(Charsets.UTF_8))
            files.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
