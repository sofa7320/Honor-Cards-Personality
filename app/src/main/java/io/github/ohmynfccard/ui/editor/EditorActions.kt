package io.github.ohmynfccard.ui.editor

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.ohmynfccard.FaceRenderer
import io.github.ohmynfccard.data.BuiltinTransitPreset
import io.github.ohmynfccard.data.FaceRepository
import io.github.ohmynfccard.data.StickerKind
import io.github.ohmynfccard.data.StickerPresetStore
import io.github.ohmynfccard.data.StickerSpec
import io.github.ohmynfccard.data.TUnionCornerOverride
import io.github.ohmynfccard.data.UserStickerPreset
import io.github.ohmynfccard.ui.util.EditorPrefs
import io.github.ohmynfccard.ui.util.FaceUrlFallback
import io.github.ohmynfccard.ui.util.OppoFaceUrlPush
import io.github.ohmynfccard.ui.util.OriginalSnapshotRefresh
import io.github.ohmynfccard.ui.util.PlaceholderFace
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * IO / side-effect actions for the editor: saving, image & font import, ZIP export/import,
 * preset CRUD and original-face restoration. Holds launchers registered by
 * [rememberEditorActions] and mutates [EditorSessionState] / [EditorOverlayState] /
 * [EditorPresetState] just like the inlined editor code used to.
 */
@Stable
internal class EditorActions(
    private val ctx: Context,
    private val target: EditorTarget,
    private val state: EditorSessionState,
    private val overlays: EditorOverlayState,
    private val presets: EditorPresetState,
    private val scope: CoroutineScope,
) {
    var onDone: () -> Unit = {}

    var sourcePicker: ActivityResultLauncher<PickVisualMediaRequest>? = null
    var stickerPicker: ActivityResultLauncher<PickVisualMediaRequest>? = null
    var fontPicker: ActivityResultLauncher<Array<String>>? = null
    var cardZipPicker: ActivityResultLauncher<Array<String>>? = null
    var cardZipSaveLauncher: ActivityResultLauncher<String>? = null
    var presetZipPicker: ActivityResultLauncher<Array<String>>? = null

    fun setSnapEnabled(value: Boolean) {
        if (state.snapEnabled == value) return
        state.snapEnabled = value
        EditorPrefs.setSnapEnabled(ctx, value)
    }

    fun ensureBaseImageThen(action: (String?) -> Unit) {
        if (state.cfg.imagePath != null) {
            action(null)
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { FaceRepository.useOriginalAsSource(ctx, target.key.type, target.key.id) }
                    .getOrElse { t ->
                        FaceRepository.ImportResult(
                            null,
                            t.javaClass.simpleName + (t.message?.let { "：" + it.take(80) } ?: ""),
                        )
                    }
            }
            if (result.ok) {
                state.cfg = state.cfg.copy(
                    imagePath = result.path,
                    scale = 1f,
                    offsetX = 0f,
                    offsetY = 0f,
                    flipX = false,
                    flipY = false,
                )
                action(null)
            } else {
                Toast.makeText(
                    ctx,
                    "无法获取钱包当前卡面：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
                action(result.error ?: "未知错误")
            }
        }
    }

    fun save(thenExit: Boolean = true) {
        if (state.saving) return
        state.saving = true
        scope.launch {
            val cfgToSave = if (state.cfg.imagePath == null && state.placeholderFacePath != null) {
                state.cfg.copy(imagePath = state.placeholderFacePath)
            } else {
                state.cfg
            }
            val saveOk = withContext(Dispatchers.IO) {
                runCatching {
                    FaceRenderer.setExportScale(state.exportScale)
                    FaceRepository.saveCard(ctx, target.key, cfgToSave, target.walletPackage)
                    try {
                        OppoFaceUrlPush.push(ctx, target.key, target.walletPackage, target.faceUrl)
                    } catch (_: Throwable) {
                    }
                    if (cfgToSave.imagePath != null) {
                        val export = FaceRepository.exportFileFor(
                            ctx, target.key.type, target.key.id, target.walletPackage,
                        )
                        export != null && export.isFile && export.length() > 0L
                    } else {
                        true
                    }
                }.getOrDefault(false)
            }
            if (!saveOk) {
                state.saving = false
                Toast.makeText(
                    ctx,
                    "保存失败：卡面渲染失败，请重试或更换图片",
                    Toast.LENGTH_LONG,
                ).show()
                return@launch
            }
            state.saving = false
            overlays.showExitDialog = false
            Toast.makeText(ctx, "已保存，切换回钱包即可生效", Toast.LENGTH_SHORT).show()
            if (thenExit) onDone()
        }
    }

    fun discardAndExit() {
        overlays.showExitDialog = false
        onDone()
    }

    fun restoreOriginalFace() {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    FaceRepository.clearCard(ctx, target.key, target.walletPackage)
                    FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
                }
            }
            val stillCustom = withContext(Dispatchers.IO) {
                FaceRepository.hasCustomFace(ctx, target.key.type, target.key.id, target.walletPackage)
            }
            Toast.makeText(
                ctx,
                if (stillCustom) {
                    "已删除本卡自定义，当前仍使用类型默认卡面"
                } else {
                    "已恢复钱包原始卡面"
                },
                Toast.LENGTH_SHORT,
            ).show()
            onDone()
        }
    }

    fun pickSource() {
        sourcePicker?.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun pickSticker() {
        stickerPicker?.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun openFontImporter() {
        runCatching {
            fontPicker?.launch(arrayOf("font/*", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    fun pickCardZip() {
        runCatching {
            cardZipPicker?.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    fun pickPresetZip() {
        runCatching {
            presetZipPicker?.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    fun onSourcePicked(uri: Uri?) {
        if (uri == null) return
        state.imageImporting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.importSourceImageOutcome(ctx, uri)
            }
            state.imageImporting = false
            if (result.ok) {
                state.cfg = state.cfg.copy(
                    imagePath = result.path,
                    scale = 1f,
                    offsetX = 0f,
                    offsetY = 0f,
                )
            } else {
                Toast.makeText(
                    ctx,
                    "图片导入失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun onStickerPicked(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.importStickerImageOutcome(ctx, uri)
            }
            val path = result.path
            if (path != null) {
                ensureBaseImageThen { baseError ->
                    if (baseError == null) {
                        val spec = StickerSpec(
                            id = newStickerId(),
                            kind = StickerKind.IMAGE,
                            imagePath = path,
                            cx = 0.5f,
                            cy = 0.5f,
                            w = 0.5f,
                        )
                        state.cfg = state.cfg.copy(stickers = listOf(spec) + state.cfg.stickers)
                        state.selectedSticker.value = spec.id
                    }
                }
            } else {
                Toast.makeText(
                    ctx,
                    "贴图导入失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun onFontPicked(uri: Uri?) {
        if (uri == null) return
        val stickerId = state.selectedSticker.value
        state.fontImporting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.importFontOutcome(ctx, uri)
            }
            state.fontImporting = false
            val path = result.path
            if (path != null && stickerId != null) {
                state.updateSticker(stickerId) {
                    it.copy(fontFamily = "custom", customFontPath = path)
                }
                overlays.showFontPicker = false
                Toast.makeText(ctx, "字体已导入", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    ctx,
                    "字体导入失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun openExportZipDialog() {
        if (state.exportZipRunning) return
        overlays.showExportZipDialog = true
    }

    fun dismissExportZipDialog() {
        overlays.showExportZipDialog = false
    }

    fun saveCardZip() {
        overlays.showExportZipDialog = false
        if (state.exportZipRunning) return
        val launcher = cardZipSaveLauncher
        if (launcher == null) {
            Toast.makeText(ctx, "无法打开文件保存器", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            launcher.launch(FaceRepository.defaultCardZipFileName(target.key, target.title))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件保存器", Toast.LENGTH_SHORT).show()
        }
    }

    fun onCardZipSaveUri(uri: Uri?) {
        if (uri == null || state.exportZipRunning) return
        state.exportZipRunning = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        FaceRepository.exportCardZipToUri(
                            ctx, uri, target.key, state.cfg, target.title,
                        )
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        FaceRepository.ImportResult(
                            null,
                            "保存失败：" + t.javaClass.simpleName +
                                (t.message?.let { "：" + it.take(120) } ?: ""),
                        )
                    }
                }
                if (result.ok) {
                    Toast.makeText(ctx, "卡面配置已保存", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(ctx, result.error ?: "保存失败", Toast.LENGTH_LONG).show()
                }
            } finally {
                state.exportZipRunning = false
            }
        }
    }

    fun shareCardZip() {
        overlays.showExportZipDialog = false
        if (state.exportZipRunning) return
        state.exportZipRunning = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        FaceRepository.exportCardZipToCache(ctx, target.key, state.cfg, target.title)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        FaceRepository.ImportResult(
                            null,
                            "生成分享文件失败：" + t.javaClass.simpleName +
                                (t.message?.let { "：" + it.take(120) } ?: ""),
                        )
                    }
                }
                val error = if (result.ok && result.path != null) {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            ctx, "${ctx.packageName}.fileprovider", File(result.path),
                        )
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val chooser = Intent.createChooser(send, "分享卡面配置")
                        if (ctx !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(chooser)
                    }.exceptionOrNull()?.let { t ->
                        "分享失败：" + (t.message?.take(120) ?: t.javaClass.simpleName)
                    }
                } else {
                    result.error ?: "生成分享文件失败"
                }
                if (error != null) {
                    Toast.makeText(ctx, error, Toast.LENGTH_LONG).show()
                }
            } finally {
                state.exportZipRunning = false
            }
        }
    }

    fun exportCurrentCardPng() {
        if (state.exportPngRunning) return
        state.exportPngRunning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    FaceRenderer.setExportScale(state.exportScale)
                    FaceRepository.exportCardPng(ctx, target.key, state.cfg, target.title, target.walletPackage)
                }.getOrElse { t ->
                    FaceRepository.ImportResult(
                        null,
                        t.javaClass.simpleName + (t.message?.let { "：" + it.take(120) } ?: ""),
                    )
                }
            }
            state.exportPngRunning = false
            if (result.ok) {
                Toast.makeText(ctx, "已导出纯图片卡面：" + result.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (result.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun onCardZipPicked(uri: Uri?) {
        if (uri == null || state.importZipRunning) return
        state.importZipRunning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.importCardZip(ctx, uri)
            }
            state.importZipRunning = false
            val imported = result.config
            if (imported != null) {
                try {
                    withContext(Dispatchers.IO) {
                        FaceRenderer.setExportScale(state.exportScale)
                        FaceRepository.saveCard(ctx, target.key, imported, target.walletPackage)
                        OppoFaceUrlPush.push(ctx, target.key, target.walletPackage, target.faceUrl)
                        FaceRepository.notifyWalletConfigChanged(ctx)
                    }
                } catch (_: Throwable) {
                }
                state.cfg = imported
                state.baseline = imported
                state.hasStoredCustomFace = true
                state.selectedSticker.value = null
                Toast.makeText(ctx, "已导入卡面并保存", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(
                    ctx,
                    "导入失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun onPresetZipPicked(uri: Uri?) {
        if (uri == null || presets.presetBusy) return
        presets.presetBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                StickerPresetStore.importPresetZip(ctx, uri)
            }
            val refreshed = withContext(Dispatchers.IO) {
                StickerPresetStore.listUserPresets(ctx)
            }
            presets.userStickerPresets = refreshed
            presets.presetBusy = false
            if (result.ok && result.preset != null) {
                presets.stickerPresetInitialTab = 1
                Toast.makeText(
                    ctx,
                    "已导入预设「${result.preset.name}」（${result.preset.stickers.size} 个贴纸）",
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(
                    ctx,
                    "导入预设失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun applyStickersToCard(
        label: String,
        newStickers: List<StickerSpec>,
        replaceExisting: Boolean,
    ) {
        ensureBaseImageThen { baseError ->
            if (baseError == null) {
                val combined = if (replaceExisting) {
                    newStickers
                } else {
                    newStickers + state.cfg.stickers
                }
                state.cfg = state.cfg.copy(stickers = combined)
                state.selectedSticker.value = null
                presets.showStickerPresets = false
                Toast.makeText(ctx, "已应用“$label”贴纸预设", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun applyBuiltinTransitPreset(
        preset: BuiltinTransitPreset,
        cornerOverride: TUnionCornerOverride,
        replaceExisting: Boolean,
    ) {
        if (presets.presetBusy) return
        presets.presetBusy = true
        scope.launch {
            val stickers = withContext(Dispatchers.IO) {
                runCatching {
                    StickerPresetStore.materializeBuiltinStickers(ctx, preset, cornerOverride)
                }.getOrNull()
            }
            presets.presetBusy = false
            if (!stickers.isNullOrEmpty()) {
                applyStickersToCard(preset.title, stickers, replaceExisting)
            } else {
                Toast.makeText(ctx, "生成预设贴纸失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun applyUserStickerPreset(
        preset: UserStickerPreset,
        replaceExisting: Boolean,
    ) {
        if (presets.presetBusy) return
        presets.presetBusy = true
        scope.launch {
            val stickers = withContext(Dispatchers.IO) {
                runCatching {
                    StickerPresetStore.materializeUserStickers(ctx, preset)
                }.getOrNull()
            }
            presets.presetBusy = false
            if (!stickers.isNullOrEmpty()) {
                applyStickersToCard(preset.name, stickers, replaceExisting)
            } else {
                Toast.makeText(ctx, "应用自定义预设失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exportUserStickerPreset(preset: UserStickerPreset) {
        if (presets.presetBusy) return
        presets.presetBusy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                StickerPresetStore.exportPresetZip(ctx, preset)
            }
            presets.presetBusy = false
            if (res.ok) {
                Toast.makeText(ctx, "已导出贴纸预设：" + res.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (res.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun exportCurrentStickersPreset() {
        if (presets.presetBusy) return
        presets.presetBusy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                StickerPresetStore.exportStickersAsPresetZip(
                    ctx = ctx,
                    name = "${target.title}_贴纸",
                    stickers = state.cfg.stickers,
                )
            }
            presets.presetBusy = false
            if (res.ok) {
                Toast.makeText(ctx, "已导出当前贴纸预设：" + res.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (res.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun savePreset(name: String, note: String) {
        if (presets.presetBusy || state.cfg.stickers.isEmpty()) return
        presets.presetBusy = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    StickerPresetStore.saveUserPreset(ctx, name, state.cfg.stickers, note)
                }.getOrNull()
            }
            presets.userStickerPresets = withContext(Dispatchers.IO) {
                StickerPresetStore.listUserPresets(ctx)
            }
            presets.presetBusy = false
            if (saved != null) {
                Toast.makeText(ctx, "已保存贴纸预设「${saved.name}」", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "保存贴纸预设失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun renameUserPreset(preset: UserStickerPreset, newName: String) {
        scope.launch {
            withContext(Dispatchers.IO) {
                StickerPresetStore.renameUserPreset(ctx, preset.id, newName)
            }
            presets.userStickerPresets = withContext(Dispatchers.IO) {
                StickerPresetStore.listUserPresets(ctx)
            }
        }
    }

    fun deleteUserPreset(preset: UserStickerPreset) {
        scope.launch {
            withContext(Dispatchers.IO) {
                StickerPresetStore.deleteUserPreset(ctx, preset.id)
            }
            presets.userStickerPresets = withContext(Dispatchers.IO) {
                StickerPresetStore.listUserPresets(ctx)
            }
            Toast.makeText(ctx, "已删除预设", Toast.LENGTH_SHORT).show()
        }
    }

    fun useCurrentFaceAsSource() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.useOriginalAsSource(ctx, target.key.type, target.key.id)
            }
            if (result.ok) {
                state.cfg = state.cfg.copy(
                    imagePath = result.path,
                    scale = 1f,
                    offsetX = 0f,
                    offsetY = 0f,
                )
                Toast.makeText(ctx, "已将当前卡面设为底图", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    ctx,
                    "无法使用当前卡面：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun useSampleImage() {
        if (state.imageImporting) return
        state.imageImporting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.importSampleImageOutcome(ctx)
            }
            state.imageImporting = false
            if (result.ok) {
                state.cfg = state.cfg.copy(
                    imagePath = result.path,
                    scale = 1f,
                    offsetX = 0f,
                    offsetY = 0f,
                )
            } else {
                Toast.makeText(
                    ctx,
                    "示例图片载入失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun addTextSticker(text: String, color: Int) {
        ensureBaseImageThen { baseError ->
            if (baseError == null) {
                val spec = StickerSpec(
                    id = newStickerId(),
                    kind = StickerKind.TEXT,
                    text = text,
                    color = color,
                    sizeDp = 24f,
                    cx = 0.5f,
                    cy = 0.35f,
                )
                state.cfg = state.cfg.copy(stickers = listOf(spec) + state.cfg.stickers)
                state.selectedSticker.value = spec.id
            }
            overlays.showAddText = false
        }
    }

    fun applyStickerColor(req: ColorPickerRequest, color: Int) {
        state.updateSticker(req.stickerId) {
            when (req.target) {
                "glow" -> it.copy(glowColor = color)
                "stroke" -> it.copy(strokeColor = color)
                else -> it.copy(color = color)
            }
        }
    }

    fun renameSticker(id: String, newName: String) {
        state.updateSticker(id) { it.copy(name = newName.ifBlank { null }) }
    }
}

/**
 * Registers the system pickers used by the editor and wires them to [EditorActions].
 * Must be called from composition; launchers are assigned onto the remembered action object.
 */
@Composable
internal fun rememberEditorActions(
    ctx: Context,
    target: EditorTarget,
    state: EditorSessionState,
    overlays: EditorOverlayState,
    presets: EditorPresetState,
    scope: CoroutineScope,
    onDone: () -> Unit,
): EditorActions {
    val actions = remember(ctx, target, state, overlays, presets, scope) {
        EditorActions(ctx, target, state, overlays, presets, scope)
    }
    actions.onDone = onDone

    val sourcePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        actions.onSourcePicked(it)
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        actions.onStickerPicked(it)
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        actions.onFontPicked(it)
    }
    val cardZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        actions.onCardZipPicked(it)
    }
    val cardZipSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> actions.onCardZipSaveUri(uri) }
    val presetZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        actions.onPresetZipPicked(it)
    }
    actions.sourcePicker = sourcePicker
    actions.stickerPicker = stickerPicker
    actions.fontPicker = fontPicker
    actions.cardZipPicker = cardZipPicker
    actions.cardZipSaveLauncher = cardZipSaveLauncher
    actions.presetZipPicker = presetZipPicker
    return actions
}

private suspend fun loadWalletFace(ctx: Context, target: EditorTarget): Pair<String?, Boolean> =
    withContext(Dispatchers.IO) {
        runCatching {
            val card = FaceRepository.cards(ctx)
                .firstOrNull { it.key.fileKey == target.key.fileKey }
            val existing = if (card != null) {
                FaceRepository.ensureOriginalFace(ctx, card)
            } else {
                FaceRepository.originalSnapshotFile(ctx, target.key.type, target.key.id)
            }
            if (existing != null) {
                existing.absolutePath to false
            } else {
                val downloaded = FaceUrlFallback.ensureDownloaded(
                    ctx, target.key.type, target.key.id, target.faceUrl,
                )
                (downloaded?.absolutePath) to
                    (downloaded == null && !target.faceUrl.isNullOrBlank())
            }
        }.getOrElse { null to false }
    }

/**
 * Original-face acquisition effects: seeds wallet snapshot, polls until the wallet returns a face
 * (with timeout), retries on resume, and fills a placeholder when unavailable.
 */
@Composable
internal fun EditorOriginalFaceEffects(
    ctx: Context,
    target: EditorTarget,
    state: EditorSessionState,
) {
    LaunchedEffect(target.key, target.walletPackage) {
        // 仅在无内容可显示时才向钱包重新获取卡面
        if (!state.hasStoredCustomFace && state.originalFacePath == null) {
            withContext(Dispatchers.IO) {
                try {
                    OriginalSnapshotRefresh.refreshIfNeeded(
                        ctx, target.key.type, target.key.id,
                    )
                } catch (_: Throwable) {
                }
            }
        }
    }

    LaunchedEffect(target.key, target.walletPackage, target.faceUrl) {
        // 确保后台 IO/IPC 不会影响首帧的渲染
        delay(220L)
        if (state.originalFacePath == null) {
            try {
                withContext(Dispatchers.IO) {
                    FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
                }
            } catch (_: Throwable) {
            }
        }
        val loaded = loadWalletFace(ctx, target)
        if (loaded.first != null) {
            state.originalFacePath = loaded.first
            state.faceUrlFallbackFailed = false
            state.placeholderFacePath = null
        } else {
            val oldPath = state.originalFacePath
            val oldProbe = if (oldPath == null) {
                false
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { File(oldPath).let { it.isFile && it.length() > 0L } }
                        .getOrDefault(false)
                }
            }
            if (!oldProbe) {
                // 若缓存指向的卡面图片不存在，回退到从钱包获取的遮罩层
                state.originalFacePath = null
                state.acquisitionTimedOut = false
                state.faceUrlFallbackFailed = loaded.second
                state.placeholderFacePath = withContext(Dispatchers.IO) {
                    PlaceholderFace.ensure(
                        ctx, target.key.type, target.key.id, target.title,
                    )?.absolutePath
                }
            }
        }
    }

    LaunchedEffect(target.key, target.walletPackage, state.originalFacePath) {
        if (state.originalFacePath != null) return@LaunchedEffect
        repeat(10) {
            delay(1500)
            try {
                withContext(Dispatchers.IO) {
                    FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
                }
            } catch (_: Throwable) {
            }
            val found = loadWalletFace(ctx, target).first
            if (found != null) {
                if (state.cfg.imagePath == null) {
                    state.originalFacePath = found
                    state.faceUrlFallbackFailed = false
                    state.placeholderFacePath = null
                }
                return@LaunchedEffect
            }
        }
        state.acquisitionTimedOut = true
    }

    val editorLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(editorLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.resumeRetryTick++
        }
        editorLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { editorLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(state.resumeRetryTick) {
        if (state.resumeRetryTick == 0 || state.originalFacePath != null) return@LaunchedEffect
        try {
            withContext(Dispatchers.IO) {
                FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
            }
        } catch (_: Throwable) {
        }
        val found = loadWalletFace(ctx, target).first
        if (found != null && state.cfg.imagePath == null) {
            state.originalFacePath = found
            state.faceUrlFallbackFailed = false
            state.placeholderFacePath = null
        }
    }
}
