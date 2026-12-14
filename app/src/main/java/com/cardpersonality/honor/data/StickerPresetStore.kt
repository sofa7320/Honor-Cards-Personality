package com.cardpersonality.honor.data

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.FaceGeometry
import org.json.JSONArray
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
 * Persistence, asset materialization, and ZIP import/export for sticker-only layout presets:
 *  - User custom presets stored atomically in `<filesDir>/sticker_presets/presets.json` with
 *    independent asset copies in `<filesDir>/sticker_presets/assets/`.
 *  - Built-in China T-Union transit card presets materialized directly from real official PNG
 *    logos bundled under `assets/transit_logos/` into standard card image stickers so they work
 *    seamlessly with preview, edit, render, and export.
 *  - Portable `.zip` export (`Download/honor_cards_personality/preset_<name>_<stamp>.zip`) and
 *    zip-slip / size-guarded `.zip` import (supports both `preset.json` and full card `config.json`).
 */
object StickerPresetStore {
    private const val TAG = "CARD_PERSONALITY_PRESET"
    private const val ROOT_DIR = "sticker_presets"
    private const val ASSETS_DIR = "assets"
    private const val PRESETS_FILE = "presets.json"
    private const val ARCHIVE_PRESET_JSON = "preset.json"

    private const val MAX_ZIP_BYTES = 64L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 128

    private val lock = Any()
    private val fileStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val isoStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXX", Locale.US)

    private var cachedFileStamp: Long = Long.MIN_VALUE
    private var cachedPresets: List<UserStickerPreset> = emptyList()

    data class PresetZipImport(
        val preset: UserStickerPreset?,
        val error: String? = null,
    ) {
        val ok: Boolean get() = preset != null
    }

    private fun rootDir(ctx: Context): File =
        File(ctx.filesDir, ROOT_DIR).apply { mkdirs() }

    private fun assetsDir(ctx: Context): File =
        File(rootDir(ctx), ASSETS_DIR).apply { mkdirs() }

    private fun presetsFile(ctx: Context): File =
        File(rootDir(ctx), PRESETS_FILE)

    /** Lists all user-saved / imported sticker layout presets (newest first). */
    fun listUserPresets(ctx: Context): List<UserStickerPreset> = synchronized(lock) {
        val file = presetsFile(ctx)
        if (!file.isFile) {
            cachedFileStamp = Long.MIN_VALUE
            cachedPresets = emptyList()
            return emptyList()
        }
        val stamp = file.lastModified() * 31L + file.length()
        if (stamp == cachedFileStamp) {
            return cachedPresets
        }
        val parsed = runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val arr = root.optJSONArray("presets") ?: JSONArray()
            val out = ArrayList<UserStickerPreset>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                out.add(absolutizePreset(ctx, UserStickerPreset.fromJson(obj)))
            }
            out.sortedByDescending { it.createdAt }
        }.getOrElse {
            Log.e(TAG, "failed to read presets.json", it)
            emptyList()
        }
        cachedFileStamp = stamp
        cachedPresets = parsed
        parsed
    }

    /**
     * Saves the current card's stickers (layout, text, styles, image assets, custom fonts — NO
     * background) as a reusable user preset.
     */
    fun saveUserPreset(
        ctx: Context,
        name: String,
        stickers: List<StickerSpec>,
        note: String = "",
    ): UserStickerPreset = synchronized(lock) {
        val cleanName = name.trim().ifBlank { "自定义贴纸预设" }.take(40)
        val presetId = "up_" + UUID.randomUUID().toString().take(10)
        val presetAssetRoot = assetsDir(ctx)

        val copiedStickers = stickers.map { spec ->
            val copiedImg = copyToPresetAssets(spec.imagePath, presetAssetRoot, "img")
            val copiedFont = copyToPresetAssets(spec.customFontPath, presetAssetRoot, "font")
            spec.copy(
                id = "ps_" + UUID.randomUUID().toString().take(8),
                imagePath = copiedImg ?: spec.imagePath,
                customFontPath = copiedFont ?: spec.customFontPath,
            )
        }

        val preset = UserStickerPreset(
            id = presetId,
            name = cleanName,
            note = note.trim().take(80),
            createdAt = System.currentTimeMillis(),
            stickers = copiedStickers,
        )

        val current = listUserPresets(ctx).toMutableList()
        current.add(0, preset)
        writePresetsLocked(ctx, current)
        OpLog.record(ctx, "preset", "save", "id=$presetId stickers=${copiedStickers.size}")
        preset
    }

    fun renameUserPreset(ctx: Context, presetId: String, newName: String): Boolean = synchronized(lock) {
        val clean = newName.trim().take(40)
        if (clean.isEmpty()) return false
        val current = listUserPresets(ctx)
        if (current.none { it.id == presetId }) return false
        val updated = current.map { if (it.id == presetId) it.copy(name = clean) else it }
        writePresetsLocked(ctx, updated)
        true
    }

    fun deleteUserPreset(ctx: Context, presetId: String): Boolean = synchronized(lock) {
        val current = listUserPresets(ctx)
        val remaining = current.filterNot { it.id == presetId }
        if (remaining.size == current.size) return false
        writePresetsLocked(ctx, remaining)
        OpLog.record(ctx, "preset", "delete", "id=$presetId")
        true
    }

    /**
     * Materializes a built-in China T-Union transit card preset into independent, editable
     * [StickerSpec] items backed directly by the real official PNGs in `assets/transit_logos/`.
     */
    fun materializeBuiltinStickers(
        ctx: Context,
        preset: BuiltinTransitPreset,
        cornerOverride: TUnionCornerOverride = TUnionCornerOverride.DEFAULT,
        badgeOverride: TUnionBadgeOverride = TUnionBadgeOverride.DEFAULT,
    ): List<StickerSpec> {
        val imagesDir = File(ctx.filesDir, FaceRepository.IMAGE_DIR).apply { mkdirs() }
        val result = ArrayList<StickerSpec>(4)
        val marginX = 0.055f
        val marginY = 0.085f

        var primaryRightEdge = marginX
        var primaryCenterY = marginY + 0.09f

        // 1. Primary regional official logo PNG (anchored top-left, exact native aspect ratio)
        if (!preset.brandAsset.isNullOrBlank()) {
            val logoFile = ensureBundledTransitAsset(ctx, imagesDir, preset.brandAsset)
            val (wFrac, hFrac) = fitBoxPreservingAspect(logoFile, preset.brandMaxW, preset.brandMaxH)
            val cx = (marginX + wFrac / 2f).coerceIn(0.06f, 0.94f)
            val cy = (marginY + hFrac / 2f).coerceIn(0.08f, 0.92f)
            primaryRightEdge = marginX + wFrac
            primaryCenterY = cy
            result.add(
                StickerSpec(
                    id = freshStickerId(),
                    kind = StickerKind.IMAGE,
                    imagePath = logoFile.absolutePath,
                    name = preset.brandLabel.ifBlank { preset.title },
                    cx = cx,
                    cy = cy,
                    w = wFrac,
                    h = hFrac,
                ),
            )
        }

        // 2. Optional editable companion city/card text sticker (for emblem-only logos or custom city)
        if (!preset.companionText.isNullOrBlank()) {
            val text = preset.companionText
            val estHalfW = (text.length * 0.028f).coerceIn(0.08f, 0.24f)
            val textCx = if (!preset.brandAsset.isNullOrBlank()) {
                (primaryRightEdge + 0.025f + estHalfW).coerceIn(0.24f, 0.62f)
            } else {
                (marginX + estHalfW).coerceIn(0.14f, 0.40f)
            }
            result.add(
                StickerSpec(
                    id = freshStickerId(),
                    kind = StickerKind.TEXT,
                    text = text,
                    name = "$text（可编辑文字）",
                    color = 0xFFFFFFFF.toInt(),
                    sizeDp = if (text.length >= 6) 17f else 19f,
                    cx = textCx,
                    cy = primaryCenterY,
                    fontWeight = 800,
                    stroke = true,
                    strokeColor = 0xB80C1018.toInt(),
                    strokeWidth = 2.4f,
                ),
            )
        }

        // 3. Optional secondary co-brand official logo PNG (anchored bottom-left, e.g. 羊城通)
        if (!preset.secondaryBrandAsset.isNullOrBlank()) {
            val secFile = ensureBundledTransitAsset(ctx, imagesDir, preset.secondaryBrandAsset)
            val (swFrac, shFrac) = fitBoxPreservingAspect(secFile, 0.34f, 0.19f)
            result.add(
                StickerSpec(
                    id = freshStickerId(),
                    kind = StickerKind.IMAGE,
                    imagePath = secFile.absolutePath,
                    name = "${preset.brandLabel}（副标）",
                    cx = (marginX + swFrac / 2f).coerceIn(0.06f, 0.94f),
                    cy = (1f - marginY - shFrac / 2f).coerceIn(0.08f, 0.92f),
                    w = swFrac,
                    h = shFrac,
                ),
            )
        }

        // 4. Real official China T-Union ("交通联合") logo PNG anchored at target corner
        val corner = preset.resolveTUnionCorner(cornerOverride)
        val badgeStyle = preset.resolveTUnionStyle(badgeOverride)
        val tUnionFile = ensureBundledTransitAsset(ctx, imagesDir, badgeStyle.assetFile)
        val (twFrac, thFrac) = fitBoxPreservingAspect(tUnionFile, preset.tUnionMaxW, preset.tUnionMaxH)
        val tCx = when (corner) {
            TUnionCorner.TOP_RIGHT, TUnionCorner.BOTTOM_RIGHT -> 1f - marginX - twFrac / 2f
            TUnionCorner.TOP_LEFT, TUnionCorner.BOTTOM_LEFT -> marginX + twFrac / 2f
        }.coerceIn(0.06f, 0.94f)
        val tCy = when (corner) {
            TUnionCorner.TOP_RIGHT, TUnionCorner.TOP_LEFT -> marginY + thFrac / 2f
            TUnionCorner.BOTTOM_RIGHT, TUnionCorner.BOTTOM_LEFT -> 1f - marginY - thFrac / 2f
        }.coerceIn(0.08f, 0.92f)
        result.add(
            StickerSpec(
                id = freshStickerId(),
                kind = StickerKind.IMAGE,
                imagePath = tUnionFile.absolutePath,
                name = "交通联合（${badgeStyle.label}）",
                cx = tCx,
                cy = tCy,
                w = twFrac,
                h = thFrac,
            ),
        )

        return result
    }

    private fun ensureBundledTransitAsset(ctx: Context, imagesDir: File, assetFile: String): File {
        val assetPath = "${BuiltinTransitPresets.ASSET_DIR}/$assetFile"
        val dest = File(imagesDir, "transit_$assetFile")
        val bytes = ctx.assets.open(assetPath).use { it.readBytes() }
        if (!dest.isFile || dest.length() != bytes.size.toLong()) {
            val tmp = File(imagesDir, "transit_${assetFile}.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(dest)) {
                dest.writeBytes(bytes)
                tmp.delete()
            }
        }
        return dest
    }

    private fun fitBoxPreservingAspect(
        pngFile: File,
        maxW: Float,
        maxH: Float,
    ): Pair<Float, Float> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(pngFile.absolutePath, opts)
        val imgW = opts.outWidth.coerceAtLeast(1).toFloat()
        val imgH = opts.outHeight.coerceAtLeast(1).toFloat()
        val cardAspect = FaceGeometry.DESIGN_WIDTH / FaceGeometry.DESIGN_HEIGHT
        val imgRatio = imgH / imgW
        var wFrac = maxW
        var hFrac = wFrac * imgRatio * cardAspect
        if (hFrac > maxH) {
            hFrac = maxH
            wFrac = hFrac / (imgRatio * cardAspect)
        }
        return wFrac.coerceIn(0.06f, 0.65f) to hFrac.coerceIn(0.06f, 0.45f)
    }

    /**
     * Materializes a user-saved preset into fresh [StickerSpec] instances with assets copied into
     * `<filesDir>/images/` and `<filesDir>/fonts/` so the card remains completely self-contained.
     */
    fun materializeUserStickers(ctx: Context, preset: UserStickerPreset): List<StickerSpec> {
        val imagesDir = File(ctx.filesDir, FaceRepository.IMAGE_DIR).apply { mkdirs() }
        val fontsDir = CardAssetStore.fontsDir(ctx).apply { mkdirs() }
        return preset.stickers.map { spec ->
            val imgPath = spec.imagePath?.let { copyIntoDirStable(File(it), imagesDir, "pst") }
            val fontPath = spec.customFontPath?.let { copyIntoDirStable(File(it), fontsDir, "pst") }
            spec.copy(
                id = freshStickerId(),
                imagePath = imgPath ?: spec.imagePath,
                customFontPath = fontPath ?: spec.customFontPath,
            )
        }
    }

    /** Exports a user preset as a portable `.zip` into `Download/honor_cards_personality/`. */
    fun exportPresetZip(ctx: Context, preset: UserStickerPreset): FaceRepository.ImportResult {
        return exportStickersAsPresetZip(
            ctx = ctx,
            name = preset.name,
            stickers = preset.stickers,
            note = preset.note,
        )
    }

    /** Directly exports any sticker list as a portable sticker-preset `.zip` archive. */
    fun exportStickersAsPresetZip(
        ctx: Context,
        name: String,
        stickers: List<StickerSpec>,
        note: String = "",
    ): FaceRepository.ImportResult {
        if (stickers.isEmpty()) {
            return FaceRepository.ImportResult(null, "当前没有可导出的贴纸")
        }
        val cleanName = name.trim().ifBlank { "贴纸预设" }
        OpLog.record(ctx, "preset", "export", "name=$cleanName stickers=${stickers.size}")
        return try {
            val now = Instant.now().atZone(ZoneId.systemDefault())
            val stamp = fileStampFormatter.format(now)
            val safeName = safeBaseName(cleanName)
            val fileName = "preset_${safeName}_$stamp.zip"

            val files = LinkedHashMap<String, File>()
            val archiveStickers = stickers.map { spec ->
                var updated = spec
                spec.imagePath?.let { path ->
                    val f = File(path)
                    if (f.isFile) {
                        val entry = "images/${f.name}"
                        files[entry] = f
                        updated = updated.copy(imagePath = entry)
                    }
                }
                spec.customFontPath?.let { path ->
                    val f = File(path)
                    if (f.isFile) {
                        val entry = "fonts/${f.name}"
                        files[entry] = f
                        updated = updated.copy(customFontPath = entry)
                    }
                }
                updated
            }

            val exportedPreset = UserStickerPreset(
                id = "exp_" + UUID.randomUUID().toString().take(8),
                name = cleanName,
                note = note.trim(),
                createdAt = System.currentTimeMillis(),
                stickers = archiveStickers,
            )
            val presetJson = exportedPreset.toJson().toString(2)
            val manifest = buildString {
                appendLine("honor_cards_personality sticker_preset export")
                appendLine("formatVersion=${UserStickerPreset.FORMAT_VERSION}")
                appendLine("appVersion=${BuildConfig.VERSION_NAME}")
                appendLine("exportedAt=${isoStampFormatter.format(now)}")
                appendLine("presetName=$cleanName")
                appendLine("stickerCount=${archiveStickers.size}")
                appendLine("files:")
                appendLine("  manifest.txt")
                appendLine("  $ARCHIVE_PRESET_JSON")
                files.keys.forEach { appendLine("  $it") }
            }

            writeToDownloads(ctx, fileName, "application/zip") { out ->
                ZipOutputStream(out.buffered()).use { zip ->
                    fun putText(entryName: String, text: String) {
                        zip.putNextEntry(ZipEntry(entryName))
                        zip.write(text.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                    putText("manifest.txt", manifest)
                    putText(ARCHIVE_PRESET_JSON, presetJson)
                    files.forEach { (entryName, file) ->
                        zip.putNextEntry(ZipEntry(entryName))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "preset zip export failed", t)
            FaceRepository.ImportResult(null, "预设导出失败：" + CardAssetStore.friendlyImportError(t))
        }
    }

    /**
     * Imports a sticker layout preset `.zip` (supports native `preset.json` archives and also
     * gracefully extracts stickers-only from full card export `config.json` archives).
     */
    fun importPresetZip(ctx: Context, uri: Uri): PresetZipImport {
        OpLog.record(ctx, "preset", "import", OpLog.maskUrl(uri.toString()))
        val tempRoot = File(ctx.cacheDir, "preset_import_" + UUID.randomUUID().toString().take(8))
        return try {
            tempRoot.mkdirs()
            val rootCanonical = tempRoot.canonicalFile
            var entryCount = 0
            var totalBytes = 0L
            val opened = ctx.contentResolver.openInputStream(uri)?.use { input ->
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
                            return PresetZipImport(null, "压缩包路径非法")
                        }
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            return PresetZipImport(null, "压缩包文件过多（最多 $MAX_ZIP_ENTRIES 个）")
                        }
                        val target = File(tempRoot, name)
                        val canonical = target.canonicalFile
                        if (!canonical.path.startsWith(rootCanonical.path + File.separator)) {
                            return PresetZipImport(null, "压缩包路径非法")
                        }
                        canonical.parentFile?.mkdirs()
                        canonical.outputStream().use { os ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > MAX_ZIP_BYTES) {
                                    return PresetZipImport(null, "压缩包过大（最大 64MB）")
                                }
                                os.write(buffer, 0, read)
                            }
                        }
                        zip.closeEntry()
                    }
                }
                true
            } ?: false
            if (!opened) return PresetZipImport(null, "无法读取所选文件")

            val presetFile = File(tempRoot, ARCHIVE_PRESET_JSON).takeIf { it.isFile }
                ?: tempRoot.walkTopDown().maxDepth(2)
                    .firstOrNull { it.isFile && it.name == ARCHIVE_PRESET_JSON }
            val fallbackConfigFile = if (presetFile == null) {
                File(tempRoot, FaceRepository.CONFIG_FILE).takeIf { it.isFile }
                    ?: tempRoot.walkTopDown().maxDepth(2)
                        .firstOrNull { it.isFile && it.name == FaceRepository.CONFIG_FILE }
            } else {
                null
            }

            val parsedPreset = when {
                presetFile != null -> {
                    val json = runCatching { JSONObject(presetFile.readText(Charsets.UTF_8)) }.getOrNull()
                        ?: return PresetZipImport(null, "preset.json 解析失败")
                    runCatching { UserStickerPreset.fromJson(json) }.getOrNull()
                        ?: return PresetZipImport(null, "preset.json 内容无效")
                }
                fallbackConfigFile != null -> {
                    val json = runCatching { JSONObject(fallbackConfigFile.readText(Charsets.UTF_8)) }.getOrNull()
                        ?: return PresetZipImport(null, "config.json 解析失败")
                    val cfg = runCatching { CardFaceConfig.fromJson(json) }.getOrNull()
                        ?: return PresetZipImport(null, "config.json 内容无效")
                    UserStickerPreset(
                        id = "imp_" + UUID.randomUUID().toString().take(8),
                        name = "导入的卡面贴纸",
                        note = "从卡面压缩包提取（不含底图）",
                        stickers = cfg.stickers,
                    )
                }
                else -> return PresetZipImport(null, "压缩包缺少 preset.json（不是有效的贴纸预设包）")
            }

            if (parsedPreset.stickers.isEmpty()) {
                return PresetZipImport(null, "预设包中不包含任何贴纸")
            }

            val assetDir = assetsDir(ctx)
            val stamp = UUID.randomUUID().toString().take(6)
            val copied = HashMap<String, String>()

            fun copyArchiveAsset(entryPath: String?): String? {
                if (entryPath.isNullOrBlank()) return null
                copied[entryPath]?.let { return it }
                val base = entryPath.substringAfterLast('/').ifBlank { "asset" }
                val candidates = listOf(
                    File(tempRoot, entryPath),
                    File(tempRoot, "images/$base"),
                    File(tempRoot, "fonts/$base"),
                    File(tempRoot, base),
                )
                val source = candidates.firstOrNull { it.isFile } ?: return null
                val safeBase = base.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
                val dest = File(assetDir, "imp_${stamp}_$safeBase")
                source.copyTo(dest, overwrite = true)
                copied[entryPath] = dest.absolutePath
                return dest.absolutePath
            }

            var missingImages = 0
            val importedStickers = parsedPreset.stickers.mapNotNull { spec ->
                when {
                    spec.kind == StickerKind.IMAGE && !spec.imagePath.isNullOrBlank() -> {
                        val importedPath = copyArchiveAsset(spec.imagePath)
                        if (importedPath == null) {
                            missingImages++
                            null
                        } else {
                            spec.copy(imagePath = importedPath)
                        }
                    }
                    else -> spec
                }
            }.map { spec ->
                val fontPath = if (!spec.customFontPath.isNullOrBlank()) {
                    copyArchiveAsset(spec.customFontPath)
                } else {
                    null
                }
                spec.copy(
                    id = "ps_" + UUID.randomUUID().toString().take(8),
                    customFontPath = fontPath ?: spec.customFontPath,
                )
            }

            if (missingImages > 0) {
                return PresetZipImport(null, "预设包缺少 $missingImages 个贴纸图片文件")
            }

            val finalPreset = synchronized(lock) {
                val created = UserStickerPreset(
                    id = "up_" + UUID.randomUUID().toString().take(10),
                    name = parsedPreset.name.trim().ifBlank { "导入贴纸预设" }.take(40),
                    note = parsedPreset.note.trim().take(80),
                    createdAt = System.currentTimeMillis(),
                    stickers = importedStickers,
                )
                val list = listUserPresets(ctx).toMutableList()
                list.add(0, created)
                writePresetsLocked(ctx, list)
                created
            }
            PresetZipImport(finalPreset)
        } catch (t: Throwable) {
            Log.e(TAG, "preset zip import failed uri=$uri", t)
            PresetZipImport(null, "预设导入失败：" + CardAssetStore.friendlyImportError(t))
        } finally {
            runCatching { tempRoot.deleteRecursively() }
        }
    }

    // ---------------------------------------------------------------- internals

    private fun writePresetsLocked(ctx: Context, presets: List<UserStickerPreset>) {
        val arr = JSONArray()
        presets.forEach { preset ->
            arr.put(relativizePreset(ctx, preset).toJson())
        }
        val root = JSONObject().apply {
            put("formatVersion", UserStickerPreset.FORMAT_VERSION)
            put("updatedAt", System.currentTimeMillis())
            put("presets", arr)
        }
        val file = presetsFile(ctx)
        AtomicFiles.writeText(file, root.toString(2))
        cachedFileStamp = file.lastModified() * 31L + file.length()
        cachedPresets = presets.sortedByDescending { it.createdAt }
    }

    private fun relativizePreset(ctx: Context, preset: UserStickerPreset): UserStickerPreset {
        val base = ctx.filesDir.absolutePath.trimEnd('/') + "/"
        fun rel(path: String?): String? {
            if (path.isNullOrBlank()) return null
            return if (path.startsWith(base)) path.removePrefix(base) else path
        }
        return preset.copy(
            stickers = preset.stickers.map {
                it.copy(
                    imagePath = rel(it.imagePath),
                    customFontPath = rel(it.customFontPath),
                )
            },
        )
    }

    private fun absolutizePreset(ctx: Context, preset: UserStickerPreset): UserStickerPreset {
        fun abs(path: String?): String? {
            if (path.isNullOrBlank()) return null
            return if (path.startsWith("/")) path else File(ctx.filesDir, path).absolutePath
        }
        return preset.copy(
            stickers = preset.stickers.map {
                it.copy(
                    imagePath = abs(it.imagePath),
                    customFontPath = abs(it.customFontPath),
                )
            },
        )
    }

    private fun copyToPresetAssets(sourcePath: String?, targetDir: File, prefix: String): String? {
        if (sourcePath.isNullOrBlank()) return null
        val src = File(sourcePath)
        if (!src.isFile) return null
        return copyIntoDirStable(src, targetDir, prefix)
    }

    private fun copyIntoDirStable(src: File, targetDir: File, prefix: String): String? {
        if (!src.isFile) return null
        val ext = src.name.substringAfterLast('.', "png").lowercase().take(8)
        val hash = Hashing.sha256Hex("${src.name}|${src.length()}|${src.lastModified()}").take(16)
        val dest = File(targetDir, "${prefix}_$hash.$ext")
        if (!dest.isFile || dest.length() != src.length()) {
            src.copyTo(dest, overwrite = true)
        }
        return dest.absolutePath
    }

    private fun freshStickerId(): String = "s_" + UUID.randomUUID().toString().take(8)

    private fun safeBaseName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .take(36)
            .ifBlank { "preset" }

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
                    resolver.update(
                        uri,
                        ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                        null,
                        null,
                    )
                    return FaceRepository.ImportResult("Download/${FaceRepository.DOWNLOAD_EXPORT_DIR}/$fileName")
                } catch (t: Throwable) {
                    Log.e(TAG, "MediaStore download write failed, trying fallback dir", t)
                    runCatching { resolver.delete(uri, null, null) }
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
}
