package com.cardpersonality.honor.ui

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardpersonality.honor.FaceGeometry
import com.cardpersonality.honor.FaceImageLoader
import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.data.BuiltinTransitPreset
import com.cardpersonality.honor.data.BuiltinTransitPresets
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerPresetStore
import com.cardpersonality.honor.data.StickerSpec
import com.cardpersonality.honor.data.TUnionCornerOverride
import com.cardpersonality.honor.data.UserStickerPreset
import com.cardpersonality.honor.ui.components.CardFacePreview
import com.cardpersonality.honor.ui.components.EditorArrowRow
import com.cardpersonality.honor.ui.components.EditorButton
import com.cardpersonality.honor.ui.components.EditorColorPicker
import com.cardpersonality.honor.ui.components.EditorColors
import com.cardpersonality.honor.ui.components.EditorDivider
import com.cardpersonality.honor.ui.components.EditorGroupCard
import com.cardpersonality.honor.ui.components.EditorIconButton
import com.cardpersonality.honor.ui.components.EditorIcons
import com.cardpersonality.honor.ui.components.EditorInlineSegmented
import com.cardpersonality.honor.ui.components.EditorScaffold
import com.cardpersonality.honor.ui.components.EditorSectionTitle
import com.cardpersonality.honor.ui.components.EditorSlider
import com.cardpersonality.honor.ui.components.EditorSwitch
import com.cardpersonality.honor.ui.components.EditorSwitchRow
import com.cardpersonality.honor.ui.components.EditorSymbolIcon
import com.cardpersonality.honor.ui.components.EditorTabStrip
import com.cardpersonality.honor.ui.components.EditorText
import com.cardpersonality.honor.ui.components.EditorTextField
import com.cardpersonality.honor.ui.components.LiquidGlassEditorTabs
import com.cardpersonality.honor.ui.components.PanelAction
import com.cardpersonality.honor.ui.components.PanelBottomSheet
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.components.RenameStickerPresetDialog
import com.cardpersonality.honor.ui.components.SaveStickerPresetDialog
import com.cardpersonality.honor.ui.components.StickerPresetBottomSheet
import com.cardpersonality.honor.ui.components.adaptiveShapeBackground
import com.cardpersonality.honor.ui.components.adaptiveShapeClip
import com.cardpersonality.honor.ui.components.captureLiquidGlassBackdrop
import com.cardpersonality.honor.ui.components.miuixTransitionBlur
import com.cardpersonality.honor.ui.components.rememberEditorColors
import com.cardpersonality.honor.ui.components.rememberLiquidGlassBackdrop
import com.cardpersonality.honor.ui.components.sameVisual
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.cardpersonality.honor.ui.util.EditorPrefs
import com.cardpersonality.honor.ui.util.Haptics
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.TopAppBarSurface
import com.kyant.backdrop.backdrops.LayerBackdrop as LiquidLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Image as ImageIcon
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the editor edits: one detected card, or the per-type default. */
data class EditorTarget(
    val key: CardKey,
    val title: String,
    val subtitle: String = "",
    val appElementIds: List<String> = emptyList(),
    /** Wallet package this card was detected in (null = infer from installed wallets). */
    val walletPackage: String? = null,
    /** Wallet's original face URL/path for this card (round 23: OPPO bridge URL fallback). */
    val faceUrl: String? = null,
)

/** Which colour of which sticker the colour picker bottom sheet is editing. */
private data class ColorPickerRequest(val stickerId: String, val target: String) {
    val label: String
        get() = when (target) {
            "glow" -> "发光颜色"
            "stroke" -> "描边颜色"
            else -> "文字颜色"
        }
}

private val STICKER_COLORS = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFF3482FF.toInt(),
    0xFFE94634.toInt(),
    0xFF34C759.toInt(),
    0xFFFFCC00.toInt(),
    0xFFFF8A00.toInt(),
    0xFFE6E6E6.toInt(),
)

/** 7 rainbow preset colours (红、橙、黄、绿、青、蓝、紫) for the custom colour bottom sheet. */
private val RAINBOW_PRESET_COLORS = listOf(
    0xFFE94634.toInt(), // 红
    0xFFFF8A00.toInt(), // 橙
    0xFFFFCC00.toInt(), // 黄
    0xFF34C759.toInt(), // 绿
    0xFF30B0C7.toInt(), // 青
    0xFF3482FF.toInt(), // 蓝
    0xFFAF52DE.toInt(), // 紫
)

private fun colorToHex(color: Int): String =
    if (android.graphics.Color.alpha(color) == 255) {
        String.format("#%06X", color and 0xFFFFFF)
    } else {
        String.format("#%08X", color)
    }

/**
 * Normalizes colour input so Chinese IMEs / pasted text also work:
 * full-width ＃／０-９／Ａ-Ｆ／ａ-ｆ are folded to ASCII, whitespace (incl. 全角空格) is removed.
 */
private fun normalizeHexInput(text: String): String {
    val out = StringBuilder(text.length)
    for (ch in text) {
        when {
            ch == '#' || ch == '＃' || ch == '﹟' -> out.append('#')
            ch in '０'..'９' -> out.append('0' + (ch - '０'))
            ch in 'Ａ'..'Ｆ' -> out.append('A' + (ch - 'Ａ'))
            ch in 'ａ'..'ｆ' -> out.append('a' + (ch - 'ａ'))
            ch == '　' || ch.isWhitespace() -> Unit
            else -> out.append(ch)
        }
    }
    return out.toString()
}

private fun parseHexColor(text: String): Int? {
    var hex = normalizeHexInput(text).trim()
    hex = hex.removePrefix("#").removePrefix("0x").removePrefix("0X")
    if (hex.length == 3) {
        hex = buildString {
            for (ch in hex) {
                append(ch)
                append(ch)
            }
        }
    }
    if (hex.length != 6 && hex.length != 8) return null
    if (!hex.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    return try {
        if (hex.length == 6) (0xFF000000L or hex.toLong(16)).toInt() else hex.toLong(16).toInt()
    } catch (_: Throwable) {
        null
    }
}

/** Stable console page identity used for Editor [AnimatedContent] transitions. */
private sealed interface EditorConsolePage {
    data class Workspace(val tab: Int) : EditorConsolePage
    data class TextStudio(val stickerId: String, val subTab: Int) : EditorConsolePage
    data class ImageStudio(val stickerId: String, val subTab: Int) : EditorConsolePage
}

/** Card-face editor with wallet-accurate preview, image crop, user elements and app elements. */
@Composable
fun EditorScreen(
    ctx: Context,
    target: EditorTarget,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearanceState.current
    val initial = remember(target.key) {
        FaceRepository.loadCard(ctx, target.key, target.walletPackage) ?: CardFaceConfig()
    }
    var cfg by remember(target.key) { mutableStateOf(initial) }
    var baseline by remember(target.key) { mutableStateOf(initial) }
    // Round 27B: live preview state — gestures update only this (no whole-editor recomposition);
    // committed back to cfg once the finger lifts.
    val previewCfgState = remember(target.key) { mutableStateOf(initial) }
    LaunchedEffect(cfg) {
        if (previewCfgState.value != cfg) previewCfgState.value = cfg
    }
    // Selection is kept in a State object that ONLY the preview/Elements wrappers read, so a tap
    // on a sticker does not recompose the whole editor (image tab, dialogs, etc.).
    val selectedSticker = remember { mutableStateOf<String?>(null) }
    var hasStoredCustomFace by remember(target.key) {
        mutableStateOf(FaceRepository.hasCustomFace(ctx, target.key.type, target.key.id, target.walletPackage))
    }
    var tab by remember { mutableIntStateOf(0) }
    var textSubTab by remember { mutableIntStateOf(0) }
    var imageSubTab by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var showAddText by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var imageImporting by remember { mutableStateOf(false) }
    // Synchronously seed from on-disk snapshot/cache so the "当前卡面" button is ready on frame 0
    // with zero 1-second flicker after cold start.
    var originalFacePath by remember(target.key) {
        mutableStateOf(
            FaceRepository.originalSnapshotFile(ctx, target.key.type, target.key.id)?.absolutePath,
        )
    }
    var faceUrlFallbackFailed by remember(target.key) { mutableStateOf(false) }
    var placeholderFacePath by remember(target.key) { mutableStateOf<String?>(null) }
    var acquisitionTimedOut by remember { mutableStateOf(false) }
    var resumeRetryTick by remember { mutableIntStateOf(0) }
    var snapEnabled by remember { mutableStateOf(EditorPrefs.isSnapEnabled(ctx)) }
    val initialExportScale = remember(target.key) {
        EditorPrefs.getExportScale(ctx).takeIf { it in 1..10 } ?: 4
    }
    var exportScale by remember(target.key) { mutableStateOf(initialExportScale) }
    LaunchedEffect(exportScale) {
        com.cardpersonality.honor.FaceRenderer.setExportScale(exportScale)
        EditorPrefs.setExportScale(ctx, exportScale)
    }
    var showFontPicker by remember { mutableStateOf(false) }
    var fontImporting by remember { mutableStateOf(false) }
    var exportZipRunning by remember { mutableStateOf(false) }
    var exportPngRunning by remember { mutableStateOf(false) }
    var importZipRunning by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }
    var showStickerPresets by remember { mutableStateOf(false) }
    var stickerPresetInitialTab by remember { mutableIntStateOf(0) }
    var userStickerPresets by remember { mutableStateOf<List<UserStickerPreset>>(emptyList()) }
    var presetBusy by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var renamePresetTarget by remember { mutableStateOf<UserStickerPreset?>(null) }
    var retainedRenamePreset by remember { mutableStateOf<UserStickerPreset?>(null) }
    var deletePresetTarget by remember { mutableStateOf<UserStickerPreset?>(null) }
    var retainedDeletePreset by remember { mutableStateOf<UserStickerPreset?>(null) }
    var renameStickerId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showStickerPresets) {
        if (showStickerPresets) {
            userStickerPresets = withContext(Dispatchers.IO) {
                StickerPresetStore.listUserPresets(ctx)
            }
        }
    }
    var retainedRenameSticker by remember { mutableStateOf<StickerSpec?>(null) }
    var colorPickerRequest by remember { mutableStateOf<ColorPickerRequest?>(null) }
    var retainedColorRequest by remember { mutableStateOf<ColorPickerRequest?>(null) }
    val tabScrolls = remember { mutableStateMapOf<Int, ScrollState>() }
    val activeStudioKind = selectedSticker.value?.let { id ->
        cfg.stickers.firstOrNull { it.id == id }?.kind
    }
    val scrollBucketKey = when (activeStudioKind) {
        StickerKind.TEXT -> 10 + textSubTab
        StickerKind.IMAGE -> 20 + imageSubTab
        else -> tab
    }
    val contentScroll = tabScrolls.getOrPut(scrollBucketKey) { ScrollState(0) }

    LaunchedEffect(target.key, target.walletPackage) {
        if (!hasStoredCustomFace) {
            withContext(Dispatchers.IO) {
                runCatching {
                    com.cardpersonality.honor.ui.util.OriginalSnapshotRefresh.refreshIfNeeded(
                        ctx, target.key.type, target.key.id,
                    )
                }
            }
        }
    }

    fun setSnapEnabled(value: Boolean) {
        if (snapEnabled == value) return
        snapEnabled = value
        EditorPrefs.setSnapEnabled(ctx, value)
    }

    fun updateSticker(id: String, block: (StickerSpec) -> StickerSpec) {
        cfg = cfg.copy(stickers = cfg.stickers.map { if (it.id == id) block(it) else it })
    }

    fun ensureBaseImageThen(action: (String?) -> Unit) {
        if (cfg.imagePath != null) {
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
                cfg = cfg.copy(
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

    val scaleDirty = exportScale != initialExportScale
    val dirty = scaleDirty || !cfg.sameVisual(baseline)

    fun save(thenExit: Boolean = true) {
        if (saving) return
        saving = true
        scope.launch {
            val cfgToSave = if (cfg.imagePath == null && placeholderFacePath != null) {
                cfg.copy(imagePath = placeholderFacePath)
            } else {
                cfg
            }
            val saveOk = withContext(Dispatchers.IO) {
                runCatching {
                    com.cardpersonality.honor.FaceRenderer.setExportScale(exportScale)
                    FaceRepository.saveCard(ctx, target.key, cfgToSave, target.walletPackage)
                    runCatching {
                        com.cardpersonality.honor.ui.util.OppoFaceUrlPush.push(
                            ctx, target.key, target.walletPackage, target.faceUrl,
                        )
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
                saving = false
                Toast.makeText(
                    ctx,
                    "保存失败：卡面渲染失败，请重试或更换图片",
                    Toast.LENGTH_LONG,
                ).show()
                return@launch
            }
            saving = false
            showExitDialog = false
            Toast.makeText(ctx, "已保存，切换回钱包即可生效", Toast.LENGTH_SHORT).show()
            if (thenExit) onDone()
        }
    }

    suspend fun loadWalletFace(): Pair<String?, Boolean> = withContext(Dispatchers.IO) {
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
                val downloaded =
                    com.cardpersonality.honor.ui.util.FaceUrlFallback.ensureDownloaded(
                        ctx, target.key.type, target.key.id, target.faceUrl,
                    )
                (downloaded?.absolutePath) to
                    (downloaded == null && !target.faceUrl.isNullOrBlank())
            }
        }.getOrElse { null to false }
    }

    LaunchedEffect(target.key, target.walletPackage, target.faceUrl) {
        // Let any opening Activity transition settle so background IO/IPC never hitches frame 1.
        delay(220L)
        runCatching {
            withContext(Dispatchers.IO) {
                FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
            }
        }
        val loaded = loadWalletFace()
        if (loaded.first != null) {
            originalFacePath = loaded.first
            faceUrlFallbackFailed = false
            placeholderFacePath = null
        } else if (originalFacePath == null) {
            faceUrlFallbackFailed = loaded.second
            placeholderFacePath = withContext(Dispatchers.IO) {
                com.cardpersonality.honor.ui.util.PlaceholderFace.ensure(
                    ctx, target.key.type, target.key.id, target.title,
                )?.absolutePath
            }
        }
    }

    LaunchedEffect(target.key, target.walletPackage) {
        if (originalFacePath != null) return@LaunchedEffect
        repeat(10) {
            kotlinx.coroutines.delay(1500)
            runCatching {
                withContext(Dispatchers.IO) {
                    FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
                }
            }
            val found = loadWalletFace().first
            if (found != null) {
                if (cfg.imagePath == null) {
                    originalFacePath = found
                    faceUrlFallbackFailed = false
                    placeholderFacePath = null
                }
                return@LaunchedEffect
            }
        }
        acquisitionTimedOut = true
    }

    val editorLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(editorLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeRetryTick++
        }
        editorLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { editorLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumeRetryTick) {
        if (resumeRetryTick == 0 || originalFacePath != null) return@LaunchedEffect
        runCatching {
            withContext(Dispatchers.IO) {
                FaceRepository.refreshOriginalSnapshots(ctx, target.key.type, target.key.id)
            }
        }
        val found = loadWalletFace().first
        if (found != null && cfg.imagePath == null) {
            originalFacePath = found
            faceUrlFallbackFailed = false
            placeholderFacePath = null
        }
    }

    val sourcePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            imageImporting = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    FaceRepository.importSourceImageOutcome(ctx, uri)
                }
                imageImporting = false
                if (result.ok) {
                    cfg = cfg.copy(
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
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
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
                            cfg = cfg.copy(stickers = listOf(spec) + cfg.stickers)
                            selectedSticker.value = spec.id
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
    }

    fun pickSource() = sourcePicker.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
    )

    fun pickSticker() = stickerPicker.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
    )

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val stickerId = selectedSticker.value
            fontImporting = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    FaceRepository.importFontOutcome(ctx, uri)
                }
                fontImporting = false
                val path = result.path
                if (path != null && stickerId != null) {
                    updateSticker(stickerId) {
                        it.copy(fontFamily = "custom", customFontPath = path)
                    }
                    showFontPicker = false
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
    }

    fun openFontImporter() {
        runCatching {
            fontPicker.launch(arrayOf("font/*", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportCurrentCardZip() {
        if (exportZipRunning) return
        exportZipRunning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    FaceRepository.exportCardZip(ctx, target.key, cfg, target.title)
                }.getOrElse { t ->
                    FaceRepository.ImportResult(
                        null,
                        t.javaClass.simpleName + (t.message?.let { "：" + it.take(120) } ?: ""),
                    )
                }
            }
            exportZipRunning = false
            if (result.ok) {
                Toast.makeText(ctx, "已导出可编辑卡面：" + result.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (result.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun exportCurrentCardPng() {
        if (exportPngRunning) return
        exportPngRunning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    com.cardpersonality.honor.FaceRenderer.setExportScale(exportScale)
                    FaceRepository.exportCardPng(ctx, target.key, cfg, target.title, target.walletPackage)
                }.getOrElse { t ->
                    FaceRepository.ImportResult(
                        null,
                        t.javaClass.simpleName + (t.message?.let { "：" + it.take(120) } ?: ""),
                    )
                }
            }
            exportPngRunning = false
            if (result.ok) {
                Toast.makeText(ctx, "已导出纯图片卡面：" + result.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (result.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    val zipImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !importZipRunning) {
            importZipRunning = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    FaceRepository.importCardZip(ctx, uri)
                }
                importZipRunning = false
                val imported = result.config
                if (imported != null) {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            com.cardpersonality.honor.FaceRenderer.setExportScale(exportScale)
                            FaceRepository.saveCard(ctx, target.key, imported, target.walletPackage)
                            com.cardpersonality.honor.ui.util.OppoFaceUrlPush.push(
                                ctx, target.key, target.walletPackage, target.faceUrl,
                            )
                            FaceRepository.notifyWalletConfigChanged(ctx)
                        }
                    }
                    cfg = imported
                    baseline = imported
                    hasStoredCustomFace = true
                    selectedSticker.value = null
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
    }

    fun pickCardZip() {
        runCatching {
            zipImportPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    val presetZipImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !presetBusy) {
            presetBusy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    StickerPresetStore.importPresetZip(ctx, uri)
                }
                val refreshed = withContext(Dispatchers.IO) {
                    StickerPresetStore.listUserPresets(ctx)
                }
                userStickerPresets = refreshed
                presetBusy = false
                if (result.ok && result.preset != null) {
                    stickerPresetInitialTab = 1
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
    }

    fun pickPresetZip() {
        runCatching {
            presetZipImportPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        }.onFailure {
            Toast.makeText(ctx, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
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
                    newStickers + cfg.stickers
                }
                cfg = cfg.copy(stickers = combined)
                selectedSticker.value = null
                showStickerPresets = false
                Toast.makeText(ctx, "已应用「$label」贴纸排版", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun applyBuiltinTransitPreset(
        preset: BuiltinTransitPreset,
        cornerOverride: TUnionCornerOverride,
        replaceExisting: Boolean,
    ) {
        if (presetBusy) return
        presetBusy = true
        scope.launch {
            val stickers = withContext(Dispatchers.IO) {
                runCatching {
                    StickerPresetStore.materializeBuiltinStickers(ctx, preset, cornerOverride)
                }.getOrNull()
            }
            presetBusy = false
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
        if (presetBusy) return
        presetBusy = true
        scope.launch {
            val stickers = withContext(Dispatchers.IO) {
                runCatching {
                    StickerPresetStore.materializeUserStickers(ctx, preset)
                }.getOrNull()
            }
            presetBusy = false
            if (!stickers.isNullOrEmpty()) {
                applyStickersToCard(preset.name, stickers, replaceExisting)
            } else {
                Toast.makeText(ctx, "应用自定义预设失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exportUserStickerPreset(preset: UserStickerPreset) {
        if (presetBusy) return
        presetBusy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                StickerPresetStore.exportPresetZip(ctx, preset)
            }
            presetBusy = false
            if (res.ok) {
                Toast.makeText(ctx, "已导出贴纸预设：" + res.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (res.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun exportCurrentStickersPreset() {
        if (presetBusy) return
        presetBusy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                StickerPresetStore.exportStickersAsPresetZip(
                    ctx = ctx,
                    name = "${target.title}_贴纸",
                    stickers = cfg.stickers,
                )
            }
            presetBusy = false
            if (res.ok) {
                Toast.makeText(ctx, "已导出当前贴纸预设：" + res.path, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(ctx, "导出失败：" + (res.error ?: "未知错误"), Toast.LENGTH_LONG).show()
            }
        }
    }

    fun useCurrentFaceAsSource() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FaceRepository.useOriginalAsSource(ctx, target.key.type, target.key.id)
            }
            if (result.ok) {
                cfg = cfg.copy(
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

    if (dirty || !appearance.predictiveBackEnabled) {
        BackHandler(enabled = true) {
            if (dirty) showExitDialog = true else onDone()
        }
    }

    val isCoui = LocalResolvedUiStyle.current == ResolvedUiStyle.COUI
    val editorColors = rememberEditorColors()
    val surfaceColor = editorColors.surface
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val editorBlurEnabled = !isCoui && appearance.miuixBlurEnabled && shaderSupported
    val miuixGlassEnabled = !isCoui && appearance.miuixGlassEnabled && shaderSupported
    val liquidGlassTabsEnabled = !isCoui && appearance.liquidGlassBottomBar && shaderSupported
    val isDark = editorColors.isDark
    val consoleBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val couiConsoleBackdrop = if (isCoui) rememberCouiBackdrop() else null
    val editorGlassBackdrop = rememberLiquidGlassBackdrop(surfaceColor)
    val consoleHeaderBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surfaceColor.copy(alpha = 0.72f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )
    val consoleHeaderGradient = remember {
        ProgressiveBlur.Top.copy(startFraction = 0.65f, endFraction = 1f)
    }
    var consoleHeaderHeightPx by remember { mutableIntStateOf(0) }
    val consoleHeaderHeightDp = with(LocalDensity.current) { consoleHeaderHeightPx.toDp() }
    EditorScaffold(
        title = target.title,
        subtitle = target.subtitle,
        saveLabel = if (saving) "保存中…" else "保存",
        saveEnabled = dirty && !saving,
        editorColors = editorColors,
        onBack = { if (dirty) showExitDialog = true else onDone() },
        onOpenLayers = { showLayersSheet = true },
        onSave = { save() },
        miuixGlassEnabled = miuixGlassEnabled,
        miuixBlurEnabled = editorBlurEnabled,
        overlays = {
            AddTextDialog(
                show = showAddText,
                editorColors = editorColors,
                onDismiss = { showAddText = false },
                onConfirm = { text, color ->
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
                            cfg = cfg.copy(stickers = listOf(spec) + cfg.stickers)
                            selectedSticker.value = spec.id
                        }
                        showAddText = false
                    }
                },
            )

            PanelDialog(
                show = showExitDialog,
                title = "您的修改尚未保存，确定离开吗？",
                summary = "可以保存后离开，也可以放弃本次修改。",
                onDismissRequest = { showExitDialog = false },
                actions = listOf(
                    listOf(
                        PanelAction(
                            text = if (saving) "保存中…" else "保存并离开",
                            onClick = { save(thenExit = true) },
                            enabled = !saving,
                            primary = true,
                        ),
                    ),
                    listOf(
                        PanelAction(
                            text = "不保存并离开",
                            onClick = {
                                showExitDialog = false
                                onDone()
                            },
                            enabled = !saving,
                        ),
                    ),
                    listOf(
                        PanelAction(
                            text = "继续编辑",
                            onClick = { showExitDialog = false },
                        ),
                    ),
                ),
            )

            PanelDialog(
                show = showRestoreDialog,
                title = "恢复原始卡面？",
                summary = "将删除本卡的自定义卡面与元素设置，钱包立即恢复钱包原始卡面。",
                onDismissRequest = { showRestoreDialog = false },
                actions = listOf(
                    listOf(
                        PanelAction(
                            text = "取消",
                            onClick = { showRestoreDialog = false },
                        ),
                        PanelAction(
                            text = "恢复",
                            primary = true,
                            onClick = {
                                showRestoreDialog = false
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            FaceRepository.clearCard(ctx, target.key, target.walletPackage)
                                            FaceRepository.refreshOriginalSnapshots(
                                                ctx, target.key.type, target.key.id,
                                            )
                                        }
                                    }
                                    val stillCustom = withContext(Dispatchers.IO) {
                                        FaceRepository.hasCustomFace(
                                            ctx, target.key.type, target.key.id, target.walletPackage,
                                        )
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
                            },
                        ),
                    ),
                ),
            )

            PanelBottomSheet(
                show = showFontPicker,
                title = "选择字体",
                scrollableContent = false,
                onDismissRequest = { showFontPicker = false },
            ) {
                FontPickerBottomSheetBody(
                    selectedState = selectedSticker,
                    cfg = cfg,
                    fontImporting = fontImporting,
                    editorColors = editorColors,
                    onApplyFamily = { stickerId, family, customPath ->
                        updateSticker(stickerId) {
                            it.copy(fontFamily = family, customFontPath = customPath)
                        }
                        showFontPicker = false
                    },
                    onImport = { openFontImporter() },
                    onClose = { showFontPicker = false },
                )
            }

            val activeColorReq = colorPickerRequest ?: retainedColorRequest
            val activeColorSticker = activeColorReq?.let { req ->
                cfg.stickers.firstOrNull { it.id == req.stickerId }
            }
            val activeInitialColor = if (activeColorReq != null && activeColorSticker != null) {
                when (activeColorReq.target) {
                    "glow" -> activeColorSticker.glowColor
                    "stroke" -> activeColorSticker.strokeColor
                    else -> if (activeColorSticker.color == -1) 0xFFFFFFFF.toInt() else activeColorSticker.color
                }
            } else {
                0xFFFFFFFF.toInt()
            }
            ColorPickerBottomSheet(
                show = colorPickerRequest != null && activeColorSticker != null,
                title = activeColorReq?.label ?: "选择颜色",
                initialColor = activeInitialColor,
                editorColors = editorColors,
                onDismiss = { colorPickerRequest = null },
                onApply = { color ->
                    val req = activeColorReq
                    if (req != null) {
                        updateSticker(req.stickerId) {
                            when (req.target) {
                                "glow" -> it.copy(glowColor = color)
                                "stroke" -> it.copy(strokeColor = color)
                                else -> it.copy(color = color)
                            }
                        }
                    }
                    colorPickerRequest = null
                },
            )

            val activeRenameSticker = renameStickerId?.let { id ->
                cfg.stickers.firstOrNull { it.id == id }
            } ?: retainedRenameSticker
            RenameStickerDialog(
                show = renameStickerId != null && activeRenameSticker != null,
                spec = activeRenameSticker,
                editorColors = editorColors,
                onDismiss = { renameStickerId = null },
                onConfirm = { newName ->
                    val id = renameStickerId
                    if (id != null) {
                        updateSticker(id) { it.copy(name = newName.ifBlank { null }) }
                    }
                    renameStickerId = null
                },
            )

            LayersBottomSheet(
                show = showLayersSheet,
                cfg = cfg,
                selectedState = selectedSticker,
                editorColors = editorColors,
                onDismiss = { showLayersSheet = false },
                onSelectSticker = { id ->
                    selectedSticker.value = id
                    showLayersSheet = false
                },
                onAddText = {
                    showLayersSheet = false
                    showAddText = true
                },
                onAddImage = {
                    showLayersSheet = false
                    pickSticker()
                },
                onRequestRename = { id ->
                    retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                    renameStickerId = id
                },
                onCfgChange = { cfg = it },
            )

            StickerPresetBottomSheet(
                show = showStickerPresets,
                initialTab = stickerPresetInitialTab,
                currentStickers = cfg.stickers,
                userPresets = userStickerPresets,
                busy = presetBusy,
                editorColors = editorColors,
                onDismiss = { showStickerPresets = false },
                onApplyBuiltin = { preset, cornerOverride, replaceExisting ->
                    applyBuiltinTransitPreset(preset, cornerOverride, replaceExisting)
                },
                onApplyUserPreset = { preset, replaceExisting ->
                    applyUserStickerPreset(preset, replaceExisting)
                },
                onRequestSaveCurrent = { showSavePresetDialog = true },
                onImportPresetZip = { pickPresetZip() },
                onExportUserPreset = { preset -> exportUserStickerPreset(preset) },
                onExportCurrentStickers = { exportCurrentStickersPreset() },
                onRequestRenameUserPreset = { preset ->
                    retainedRenamePreset = preset
                    renamePresetTarget = preset
                },
                onRequestDeleteUserPreset = { preset ->
                    retainedDeletePreset = preset
                    deletePresetTarget = preset
                },
            )

            SaveStickerPresetDialog(
                show = showSavePresetDialog,
                defaultName = target.title.takeIf { it.isNotBlank() }?.let { "${it}排版" } ?: "自定义贴纸预设",
                stickerCount = cfg.stickers.size,
                editorColors = editorColors,
                onDismiss = { showSavePresetDialog = false },
                onConfirm = { name, note ->
                    showSavePresetDialog = false
                    if (!presetBusy && cfg.stickers.isNotEmpty()) {
                        presetBusy = true
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching {
                                    StickerPresetStore.saveUserPreset(ctx, name, cfg.stickers, note)
                                }.getOrNull()
                            }
                            userStickerPresets = withContext(Dispatchers.IO) {
                                StickerPresetStore.listUserPresets(ctx)
                            }
                            presetBusy = false
                            if (saved != null) {
                                Toast.makeText(ctx, "已保存贴纸预设「${saved.name}」", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(ctx, "保存贴纸预设失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
            )

            val activeRenamePreset = renamePresetTarget ?: retainedRenamePreset
            RenameStickerPresetDialog(
                show = renamePresetTarget != null && activeRenamePreset != null,
                preset = activeRenamePreset,
                onDismiss = { renamePresetTarget = null },
                onConfirm = { newName ->
                    val targetPreset = renamePresetTarget
                    renamePresetTarget = null
                    if (targetPreset != null) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                StickerPresetStore.renameUserPreset(ctx, targetPreset.id, newName)
                            }
                            userStickerPresets = withContext(Dispatchers.IO) {
                                StickerPresetStore.listUserPresets(ctx)
                            }
                        }
                    }
                },
            )

            val activeDeletePreset = deletePresetTarget ?: retainedDeletePreset
            PanelDialog(
                show = deletePresetTarget != null && activeDeletePreset != null,
                title = "删除贴纸预设？",
                summary = "将永久删除自定义预设「${activeDeletePreset?.name.orEmpty()}」，不影响已应用的卡片。",
                onDismissRequest = { deletePresetTarget = null },
                actions = listOf(
                    listOf(
                        PanelAction(text = "取消", onClick = { deletePresetTarget = null }),
                        PanelAction(
                            text = "删除",
                            primary = true,
                            onClick = {
                                val targetPreset = deletePresetTarget
                                deletePresetTarget = null
                                if (targetPreset != null) {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            StickerPresetStore.deleteUserPreset(ctx, targetPreset.id)
                                        }
                                        userStickerPresets = withContext(Dispatchers.IO) {
                                            StickerPresetStore.listUserPresets(ctx)
                                        }
                                        Toast.makeText(ctx, "已删除预设", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                        ),
                    ),
                ),
            )
        },
    ) { innerPadding ->
        val previewImage = com.cardpersonality.honor.ui.util.rememberFaceImageBitmap(cfg.imagePath, 1280)
        val imageMissing = cfg.imagePath != null && previewImage == null
        val hasCurrentFace = originalFacePath != null
        val faceSpec = FaceGeometry.specFor(target.walletPackage)

        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned card preview at the top; below it, quick-bar + tabs float with blur over
            // the scrollable workbench console.
            Column(
                modifier = Modifier
                    .zIndex(1f)
                    .padding(top = innerPadding.calculateTopPadding() + 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PreviewWithSelection(
                        selectedState = selectedSticker,
                        cfg = cfg,
                        cfgState = previewCfgState,
                        walletPackage = target.walletPackage,
                        borderColor = editorColors.outline.copy(alpha = 0.35f),
                        accentColor = editorColors.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp),
                        backgroundImagePath = if (cfg.imagePath == null) {
                            originalFacePath ?: placeholderFacePath
                        } else {
                            null
                        },
                        snapEnabled = snapEnabled,
                        onCfgChange = { updated ->
                            cfg = updated
                            val current = selectedSticker.value
                            if (current != null && cfg.stickers.none { it.id == current }) {
                                selectedSticker.value = null
                            }
                        },
                        onStickerSelected = { selectedSticker.value = it },
                    )
                    if (cfg.imagePath == null) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .adaptiveShapeBackground(Color(0xA812141A), 14.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EditorSymbolIcon(
                                symbol = MiuixIcons.Symbol.Photos,
                                contentDescription = null,
                                tint = Color(0xEEFFFFFF),
                                modifier = Modifier.size(26.dp),
                            )
                            EditorText(
                                text = when {
                                    hasCurrentFace -> "钱包当前卡面"
                                    acquisitionTimedOut -> "钱包暂未返回该卡卡面"
                                    else -> "正在向钱包获取该卡卡面…"
                                },
                                style = editorColors.body1Style.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                            EditorText(
                                text = if (hasCurrentFace) {
                                    "以当前卡面为底图，或在下方选择新图片"
                                } else if (acquisitionTimedOut) {
                                    "可直接在下方选择图片；打开钱包渲染该卡后返回将自动更新"
                                } else {
                                    "已显示占位底图，可直接编辑或选择新图片"
                                },
                                style = editorColors.footnote2Style,
                                color = Color(0xCCFFFFFF),
                                textAlign = TextAlign.Center,
                            )
                            if (hasCurrentFace) {
                                Spacer(Modifier.height(2.dp))
                                EditorButton(
                                    onClick = { useCurrentFaceAsSource() },
                                    primary = true,
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    EditorText(
                                        text = "以当前卡面为底图",
                                        style = editorColors.footnote1Style,
                                        color = editorColors.onPrimary,
                                    )
                                }
                            }
                        }
                    } else if (imageMissing) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .adaptiveShapeBackground(Color(0xB812141A), 14.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EditorSymbolIcon(
                                symbol = MiuixIcons.Symbol.Error1,
                                contentDescription = null,
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size(26.dp),
                            )
                            EditorText(
                                text = "卡面图片不可用",
                                style = editorColors.body1Style.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )
                            EditorText(
                                text = "请在下方「底图」中重新选择",
                                style = editorColors.footnote2Style,
                                color = Color(0xCCFFFFFF),
                            )
                        }
                    }
                }
            }

            // Clipped to bounds so COUI overscroll never leaks above the workbench into the preview gap.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isCoui && couiConsoleBackdrop != null) {
                                Modifier
                                    .couiBackdrop(couiConsoleBackdrop)
                                    .background(surfaceColor)
                            } else {
                                Modifier
                            },
                        )
                        .then(if (editorBlurEnabled) Modifier.layerBackdrop(consoleBackdrop) else Modifier)
                        .then(if (liquidGlassTabsEnabled) Modifier.captureLiquidGlassBackdrop(editorGlassBackdrop) else Modifier),
                ) {
                    val scrollModifier = if (isCoui) {
                        Modifier
                            .fillMaxSize()
                            .couiVerticalScroll(contentScroll)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(contentScroll)
                            .scrollEndHaptic()
                    }
                    Column(
                        modifier = scrollModifier.padding(
                            top = consoleHeaderHeightDp,
                            bottom = innerPadding.calculateBottomPadding() + 28.dp,
                        ),
                    ) {
                        EditorConsoleBody(
                            selectedState = selectedSticker,
                            tab = tab,
                            textSubTab = textSubTab,
                            imageSubTab = imageSubTab,
                            motionBlurEnabled = if (isCoui) Build.VERSION.SDK_INT >= Build.VERSION_CODES.S else editorBlurEnabled,
                            ctx = ctx,
                            target = target,
                            cfg = cfg,
                            previewImage = previewImage,
                            imageImporting = imageImporting,
                            hasCurrentFace = originalFacePath != null,
                            hasStoredCustomFace = hasStoredCustomFace,
                            exportScale = exportScale,
                            faceSpec = faceSpec,
                            exportZipRunning = exportZipRunning,
                            exportPngRunning = exportPngRunning,
                            importZipRunning = importZipRunning,
                            editorColors = editorColors,
                            onPickImage = ::pickSource,
                            onUseCurrentFace = { useCurrentFaceAsSource() },
                            onUseSample = {
                                if (!imageImporting) {
                                    imageImporting = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            FaceRepository.importSampleImageOutcome(ctx)
                                        }
                                        imageImporting = false
                                        if (result.ok) {
                                            cfg = cfg.copy(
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
                            },
                            onExportZip = { exportCurrentCardZip() },
                            onExportPng = { exportCurrentCardPng() },
                            onImportZip = { pickCardZip() },
                            onExportScaleChange = { exportScale = it },
                            onRestoreOriginal = { showRestoreDialog = true },
                            onCfgChange = { cfg = it },
                            onSelectSticker = { selectedSticker.value = it },
                            onAddText = { showAddText = true },
                            onAddImage = ::pickSticker,
                            onOpenStickerPresets = { initialTab ->
                                stickerPresetInitialTab = initialTab
                                showStickerPresets = true
                            },
                            onSaveStickerPreset = { showSavePresetDialog = true },
                            onOpenFontPicker = { showFontPicker = true },
                            onOpenCustomColor = { spec, colorTarget ->
                                val req = ColorPickerRequest(spec.id, colorTarget)
                                retainedColorRequest = req
                                colorPickerRequest = req
                            },
                            onRequestRename = { id ->
                                retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                                renameStickerId = id
                            },
                        )
                    }
                }

                if (isCoui && couiConsoleBackdrop != null) {
                    TopAppBarSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .onSizeChanged { consoleHeaderHeightPx = it.height },
                        backdrop = couiConsoleBackdrop,
                        fadeHeight = CouiTopAppBarDefaults.fadeHeight,
                        referenceBlurRadius = CouiTopAppBarDefaults.referenceBlurRadius,
                        bottomExtension = 18.dp,
                        gradientColor = surfaceColor,
                        dark = isDark,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                        ) {
                            CanvasQuickBar(
                                selectedState = selectedSticker,
                                stickers = cfg.stickers,
                                faceSpec = faceSpec,
                                exportScale = exportScale,
                                snapEnabled = snapEnabled,
                                editorColors = editorColors,
                                onToggleSnap = { setSnapEnabled(!snapEnabled) },
                                onJumpToOutput = {
                                    selectedSticker.value = null
                                    tab = 3
                                },
                                onRenameSelected = { id ->
                                    retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                                    renameStickerId = id
                                },
                                onClearSelection = { selectedSticker.value = null },
                            )
                            EditorModeTabStrip(
                                selectedState = selectedSticker,
                                cfg = cfg,
                                tab = tab,
                                textSubTab = textSubTab,
                                imageSubTab = imageSubTab,
                                liquidGlassTabsEnabled = false,
                                miuixGlassEnabled = false,
                                miuixBlurEnabled = false,
                                consoleBackdrop = consoleBackdrop,
                                couiBackdrop = couiConsoleBackdrop,
                                glassBackdrop = editorGlassBackdrop,
                                studioBarBackdropModifier = Modifier,
                                isDark = isDark,
                                editorColors = editorColors,
                                onTabSelected = { tab = it },
                                onTextSubTabSelected = { textSubTab = it },
                                onImageSubTabSelected = { imageSubTab = it },
                                onCfgChange = { cfg = it },
                                onClearSelection = { selectedSticker.value = null },
                                onRequestRename = { id ->
                                    retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                                    renameStickerId = id
                                },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .then(
                                if (liquidGlassTabsEnabled) {
                                    Modifier
                                } else if (editorBlurEnabled) {
                                    Modifier.progressiveTextureBlur(
                                        backdrop = consoleBackdrop,
                                        shape = RectangleShape,
                                        blurRadius = 24f,
                                        colors = consoleHeaderBlurColors,
                                        gradient = consoleHeaderGradient,
                                    )
                                } else {
                                    Modifier.background(surfaceColor)
                                },
                            )
                            .onSizeChanged { consoleHeaderHeightPx = it.height },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (liquidGlassTabsEnabled) {
                                        if (editorBlurEnabled) {
                                            Modifier.progressiveTextureBlur(
                                                backdrop = consoleBackdrop,
                                                shape = RectangleShape,
                                                blurRadius = 24f,
                                                colors = consoleHeaderBlurColors,
                                                gradient = consoleHeaderGradient,
                                            )
                                        } else {
                                            Modifier.background(surfaceColor.copy(alpha = 0.92f))
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            CanvasQuickBar(
                                selectedState = selectedSticker,
                                stickers = cfg.stickers,
                                faceSpec = faceSpec,
                                exportScale = exportScale,
                                snapEnabled = snapEnabled,
                                editorColors = editorColors,
                                onToggleSnap = { setSnapEnabled(!snapEnabled) },
                                onJumpToOutput = {
                                    selectedSticker.value = null
                                    tab = 3
                                },
                                onRenameSelected = { id ->
                                    retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                                    renameStickerId = id
                                },
                                onClearSelection = { selectedSticker.value = null },
                            )
                        }

                        EditorModeTabStrip(
                            selectedState = selectedSticker,
                            cfg = cfg,
                            tab = tab,
                            textSubTab = textSubTab,
                            imageSubTab = imageSubTab,
                            liquidGlassTabsEnabled = liquidGlassTabsEnabled,
                            miuixGlassEnabled = miuixGlassEnabled,
                            miuixBlurEnabled = editorBlurEnabled,
                            consoleBackdrop = consoleBackdrop,
                            couiBackdrop = null,
                            glassBackdrop = editorGlassBackdrop,
                            studioBarBackdropModifier = if (liquidGlassTabsEnabled) {
                                if (editorBlurEnabled) {
                                    Modifier.progressiveTextureBlur(
                                        backdrop = consoleBackdrop,
                                        shape = RectangleShape,
                                        blurRadius = 24f,
                                        colors = consoleHeaderBlurColors,
                                        gradient = consoleHeaderGradient,
                                    )
                                } else {
                                    Modifier.background(surfaceColor.copy(alpha = 0.92f))
                                }
                            } else {
                                Modifier
                            },
                            isDark = isDark,
                            editorColors = editorColors,
                            onTabSelected = { tab = it },
                            onTextSubTabSelected = { textSubTab = it },
                            onImageSubTabSelected = { imageSubTab = it },
                            onCfgChange = { cfg = it },
                            onClearSelection = { selectedSticker.value = null },
                            onRequestRename = { id ->
                                retainedRenameSticker = cfg.stickers.firstOrNull { it.id == id }
                                renameStickerId = id
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasQuickBar(
    selectedState: State<String?>,
    stickers: List<StickerSpec>,
    faceSpec: FaceGeometry.FaceSpec,
    exportScale: Int,
    snapEnabled: Boolean,
    editorColors: EditorColors,
    onToggleSnap: () -> Unit,
    onJumpToOutput: () -> Unit,
    onRenameSelected: (String) -> Unit,
    onClearSelection: () -> Unit,
) {
    val selectedId = selectedState.value
    val selectedSpec = selectedId?.let { id -> stickers.firstOrNull { it.id == id } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectedSpec != null) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .adaptiveShapeClip(10.dp)
                    .background(editorColors.tertiaryContainer)
                    .clickable { onRenameSelected(selectedSpec.id) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Edit,
                    contentDescription = "重命名",
                    tint = editorColors.onTertiaryContainer,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                EditorText(
                    text = stickerDisplayName(selectedSpec),
                    style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            EditorText(
                text = "${faceSpec.designWidth.toInt()}:${faceSpec.designHeight.toInt()} · " +
                    "${faceSpec.designWidth.toInt() * exportScale}×" +
                    "${faceSpec.designHeight.toInt() * exportScale} (${exportScale}x)",
                style = editorColors.footnote2Style,
                color = editorColors.onSurfaceSummary,
                modifier = Modifier
                    .weight(1f)
                    .adaptiveShapeClip(8.dp)
                    .clickable { onJumpToOutput() }
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .adaptiveShapeClip(10.dp)
                .background(
                    if (snapEnabled) {
                        editorColors.primaryContainer
                    } else {
                        editorColors.secondaryContainer
                    },
                )
                .clickable { onToggleSnap() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            EditorText(
                text = if (snapEnabled) "吸附 开" else "吸附 关",
                style = editorColors.footnote2Style.copy(fontWeight = FontWeight.Medium),
                color = if (snapEnabled) {
                    editorColors.onPrimaryContainer
                } else {
                    editorColors.onSurfaceSummary
                },
                maxLines = 1,
                softWrap = false,
            )
        }
        if (selectedSpec != null) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .adaptiveShapeClip(10.dp)
                    .background(editorColors.primary)
                    .clickable { onClearSelection() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                EditorText(
                    text = "完成",
                    style = editorColors.footnote2Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun EditorModeTabStrip(
    selectedState: State<String?>,
    cfg: CardFaceConfig,
    tab: Int,
    textSubTab: Int,
    imageSubTab: Int,
    liquidGlassTabsEnabled: Boolean,
    miuixGlassEnabled: Boolean,
    miuixBlurEnabled: Boolean,
    consoleBackdrop: Backdrop,
    couiBackdrop: CouiBackdrop?,
    glassBackdrop: LiquidLayerBackdrop,
    studioBarBackdropModifier: Modifier,
    isDark: Boolean,
    editorColors: EditorColors,
    onTabSelected: (Int) -> Unit,
    onTextSubTabSelected: (Int) -> Unit,
    onImageSubTabSelected: (Int) -> Unit,
    onCfgChange: (CardFaceConfig) -> Unit,
    onClearSelection: () -> Unit,
    onRequestRename: (String) -> Unit,
) {
    val active = selectedState.value?.let { id -> cfg.stickers.firstOrNull { it.id == id } }
    AnimatedContent(
        targetState = active?.kind ?: "workspace",
        transitionSpec = {
            (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 6 })
                .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 6 })
                .using(SizeTransform(clip = false))
        },
        label = "editorModeTabStrip",
    ) { mode ->
        if (mode == "workspace" || active == null) {
            if (liquidGlassTabsEnabled) {
                LiquidGlassEditorTabs(
                    backdrop = glassBackdrop,
                    tabs = listOf("底图", "贴纸", "组件", "输出"),
                    selectedTab = tab,
                    onSelectTab = onTabSelected,
                    isDark = isDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                EditorTabStrip(
                    tabs = listOf("底图", "贴纸", "组件", "输出"),
                    selectedIndex = tab,
                    onTabSelected = onTabSelected,
                    miuixGlassEnabled = miuixGlassEnabled,
                    miuixBlurEnabled = miuixBlurEnabled,
                    backdrop = consoleBackdrop,
                    couiBackdrop = couiBackdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        } else {
            val index = cfg.stickers.indexOfFirst { it.id == active.id }
            val isFirst = index <= 0
            val isLast = index < 0 || index >= cfg.stickers.lastIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(studioBarBackdropModifier),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .adaptiveShapeClip(10.dp)
                            .background(editorColors.secondaryContainer)
                            .clickable { onClearSelection() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorSymbolIcon(
                            symbol = MiuixIcons.Symbol.Back,
                            contentDescription = "返回工作台",
                            tint = editorColors.onSurface,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        EditorText(
                            text = "工作台",
                            style = editorColors.footnote2Style.copy(fontWeight = FontWeight.Medium),
                            color = editorColors.onSurface,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    EditorText(
                        text = if (active.kind == StickerKind.TEXT) "文字属性" else "图片贴纸属性",
                        style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
                        color = editorColors.onSurfaceSummary,
                        modifier = Modifier
                            .weight(1f)
                            .adaptiveShapeClip(8.dp)
                            .clickable { onRequestRename(active.id) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    EditorIconButton(
                        onClick = {
                            onCfgChange(
                                cfg.copy(
                                    stickers = cfg.stickers.update(active.id) { it.copy(visible = !it.visible) },
                                ),
                            )
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        EditorSymbolIcon(
                            symbol = if (active.visible) MiuixIcons.Symbol.Show else MiuixIcons.Symbol.Hide,
                            contentDescription = if (active.visible) "隐藏元素" else "显示元素",
                            tint = if (active.visible) {
                                editorColors.primary
                            } else {
                                editorColors.onSurfaceActions
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    EditorIconButton(
                        onClick = {
                            if (!isFirst) {
                                onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index - 1)))
                            }
                        },
                        enabled = !isFirst,
                        modifier = Modifier.size(32.dp),
                    ) {
                        EditorSymbolIcon(
                            symbol = EditorIcons.Chevron,
                            contentDescription = "上移一层",
                            tint = if (!isFirst) {
                                editorColors.onSurfaceActions
                            } else {
                                editorColors.disabledOnSurface
                            },
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(-90f),
                        )
                    }
                    EditorIconButton(
                        onClick = {
                            if (!isLast) {
                                onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index + 1)))
                            }
                        },
                        enabled = !isLast,
                        modifier = Modifier.size(32.dp),
                    ) {
                        EditorSymbolIcon(
                            symbol = EditorIcons.Chevron,
                            contentDescription = "下移一层",
                            tint = if (!isLast) {
                                editorColors.onSurfaceActions
                            } else {
                                editorColors.disabledOnSurface
                            },
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(90f),
                        )
                    }
                    EditorIconButton(
                        onClick = {
                            onCfgChange(cfg.copy(stickers = cfg.stickers.filterNot { it.id == active.id }))
                            onClearSelection()
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        EditorSymbolIcon(
                            symbol = MiuixIcons.Symbol.Delete,
                            contentDescription = "删除元素",
                            tint = editorColors.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (active.kind == StickerKind.TEXT) {
                    EditorTabStrip(
                        tabs = listOf("内容", "排版", "特效", "变换"),
                        selectedIndex = textSubTab.coerceIn(0, 3),
                        onTabSelected = onTextSubTabSelected,
                        miuixGlassEnabled = miuixGlassEnabled,
                        miuixBlurEnabled = miuixBlurEnabled,
                        backdrop = consoleBackdrop,
                        couiBackdrop = couiBackdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                } else {
                    EditorTabStrip(
                        tabs = listOf("尺寸", "特效", "变换"),
                        selectedIndex = imageSubTab.coerceIn(0, 2),
                        onTabSelected = onImageSubTabSelected,
                        miuixGlassEnabled = miuixGlassEnabled,
                        miuixBlurEnabled = miuixBlurEnabled,
                        backdrop = consoleBackdrop,
                        couiBackdrop = couiBackdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorConsoleBody(
    selectedState: State<String?>,
    tab: Int,
    textSubTab: Int,
    imageSubTab: Int,
    motionBlurEnabled: Boolean,
    ctx: Context,
    target: EditorTarget,
    cfg: CardFaceConfig,
    previewImage: ImageBitmap?,
    imageImporting: Boolean,
    hasCurrentFace: Boolean,
    hasStoredCustomFace: Boolean,
    exportScale: Int,
    faceSpec: FaceGeometry.FaceSpec,
    exportZipRunning: Boolean,
    exportPngRunning: Boolean,
    importZipRunning: Boolean,
    editorColors: EditorColors,
    onPickImage: () -> Unit,
    onUseCurrentFace: () -> Unit,
    onUseSample: () -> Unit,
    onExportZip: () -> Unit,
    onExportPng: () -> Unit,
    onImportZip: () -> Unit,
    onExportScaleChange: (Int) -> Unit,
    onRestoreOriginal: () -> Unit,
    onCfgChange: (CardFaceConfig) -> Unit,
    onSelectSticker: (String?) -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onOpenStickerPresets: (initialTab: Int) -> Unit,
    onSaveStickerPreset: () -> Unit,
    onOpenFontPicker: () -> Unit,
    onOpenCustomColor: (StickerSpec, String) -> Unit,
    onRequestRename: (String) -> Unit,
) {
    val active = selectedState.value?.let { id -> cfg.stickers.firstOrNull { it.id == id } }
    val consolePage: EditorConsolePage = when {
        active == null -> EditorConsolePage.Workspace(tab)
        active.kind == StickerKind.TEXT -> EditorConsolePage.TextStudio(active.id, textSubTab.coerceIn(0, 3))
        else -> EditorConsolePage.ImageStudio(active.id, imageSubTab.coerceIn(0, 2))
    }

    val pageTransitionBlur = remember { Animatable(0f) }
    var prevConsolePage by remember { mutableStateOf(consolePage) }
    LaunchedEffect(consolePage, motionBlurEnabled) {
        if (prevConsolePage != consolePage) {
            prevConsolePage = consolePage
            if (motionBlurEnabled) {
                pageTransitionBlur.snapTo(3.5f)
                pageTransitionBlur.animateTo(
                    0f,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                )
            } else {
                pageTransitionBlur.snapTo(0f)
            }
        }
    }

    AnimatedContent(
        targetState = consolePage,
        modifier = Modifier.miuixTransitionBlur { pageTransitionBlur.value },
        transitionSpec = {
            val anim: ContentTransform = when {
                initialState is EditorConsolePage.Workspace && targetState is EditorConsolePage.Workspace -> {
                    val forward = (targetState as EditorConsolePage.Workspace).tab >=
                        (initialState as EditorConsolePage.Workspace).tab
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(220)) { w -> dir * (w / 5) } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { w -> -dir * (w / 6) } + fadeOut(tween(160)),
                        )
                }
                initialState is EditorConsolePage.TextStudio && targetState is EditorConsolePage.TextStudio &&
                    (initialState as EditorConsolePage.TextStudio).stickerId ==
                    (targetState as EditorConsolePage.TextStudio).stickerId -> {
                    val forward = (targetState as EditorConsolePage.TextStudio).subTab >=
                        (initialState as EditorConsolePage.TextStudio).subTab
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(220)) { w -> dir * (w / 5) } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { w -> -dir * (w / 6) } + fadeOut(tween(160)),
                        )
                }
                initialState is EditorConsolePage.ImageStudio && targetState is EditorConsolePage.ImageStudio &&
                    (initialState as EditorConsolePage.ImageStudio).stickerId ==
                    (targetState as EditorConsolePage.ImageStudio).stickerId -> {
                    val forward = (targetState as EditorConsolePage.ImageStudio).subTab >=
                        (initialState as EditorConsolePage.ImageStudio).subTab
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(220)) { w -> dir * (w / 5) } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { w -> -dir * (w / 6) } + fadeOut(tween(160)),
                        )
                }
                else -> {
                    val enterFromBottom = targetState !is EditorConsolePage.Workspace
                    val sign = if (enterFromBottom) 1 else -1
                    (slideInVertically(tween(240)) { h -> sign * (h / 10) } + fadeIn(tween(240)))
                        .togetherWith(
                            slideOutVertically(tween(180)) { h -> -sign * (h / 12) } + fadeOut(tween(160)),
                        )
                }
            }
            anim.using(SizeTransform(clip = false))
        },
        label = "editorConsolePageTransition",
    ) { page ->
        Column(modifier = Modifier.fillMaxWidth()) {
            when (page) {
                is EditorConsolePage.TextStudio, is EditorConsolePage.ImageStudio -> {
                    val sticker = active ?: cfg.stickers.firstOrNull {
                        it.id == when (page) {
                            is EditorConsolePage.TextStudio -> page.stickerId
                            is EditorConsolePage.ImageStudio -> page.stickerId
                            else -> ""
                        }
                    }
                    if (sticker != null) {
                        val sub = when (page) {
                            is EditorConsolePage.TextStudio -> page.subTab
                            is EditorConsolePage.ImageStudio -> page.subTab
                            else -> 0
                        }
                        StickerStudioPanel(
                            spec = sticker,
                            textSubTab = if (sticker.kind == StickerKind.TEXT) sub else 0,
                            imageSubTab = if (sticker.kind == StickerKind.IMAGE) sub else 0,
                            editorColors = editorColors,
                            onOpenFontPicker = onOpenFontPicker,
                            onOpenCustomColor = { colorTarget -> onOpenCustomColor(sticker, colorTarget) },
                            onCfgChange = { updatedSpec ->
                                onCfgChange(
                                    cfg.copy(stickers = cfg.stickers.update(sticker.id) { updatedSpec }),
                                )
                            },
                        )
                    }
                }
                is EditorConsolePage.Workspace -> {
                    when (page.tab) {
                        0 -> BackgroundStudioTab(
                            cfg = cfg,
                            previewImage = previewImage,
                            imageImporting = imageImporting,
                            hasCurrentFace = hasCurrentFace,
                            editorColors = editorColors,
                            onPickImage = onPickImage,
                            onUseCurrentFace = onUseCurrentFace,
                            onUseSample = onUseSample,
                            onCfgChange = onCfgChange,
                        )
                        1 -> StickersTab(
                            cfg = cfg,
                            selectedStickerId = selectedState.value,
                            editorColors = editorColors,
                            onCfgChange = onCfgChange,
                            onSelect = onSelectSticker,
                            onAddText = onAddText,
                            onAddImage = onAddImage,
                            onOpenStickerPresets = onOpenStickerPresets,
                            onSaveStickerPreset = onSaveStickerPreset,
                            onRequestRename = onRequestRename,
                        )
                        2 -> AppElementsTab(
                            ctx = ctx,
                            target = target,
                            cfg = cfg,
                            editorColors = editorColors,
                            onCfgChange = onCfgChange,
                        )
                        else -> OutputAndBackupTab(
                            hasStoredCustomFace = hasStoredCustomFace,
                            exportScale = exportScale,
                            faceSpec = faceSpec,
                            exportZipRunning = exportZipRunning,
                            exportPngRunning = exportPngRunning,
                            importZipRunning = importZipRunning,
                            editorColors = editorColors,
                            onExportScaleChange = onExportScaleChange,
                            onExportZip = onExportZip,
                            onExportPng = onExportPng,
                            onImportZip = onImportZip,
                            onRestoreOriginal = onRestoreOriginal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundStudioTab(
    cfg: CardFaceConfig,
    previewImage: ImageBitmap?,
    imageImporting: Boolean,
    hasCurrentFace: Boolean,
    editorColors: EditorColors,
    onPickImage: () -> Unit,
    onUseCurrentFace: () -> Unit,
    onUseSample: () -> Unit,
    onCfgChange: (CardFaceConfig) -> Unit,
) {
    val containScale = remember(previewImage) {
        val bitmap = previewImage
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            1f
        } else {
            val w = bitmap.width.toFloat()
            val h = bitmap.height.toFloat()
            val cover = max(336f / w, 208f / h)
            val contain = min(336f / w, 208f / h)
            (contain / cover).coerceIn(0.4f, 1f)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickSourceTile(
            label = if (imageImporting) "导入中…" else if (cfg.imagePath == null) "相册选图" else "更换底图",
            symbol = MiuixIcons.Symbol.Photos,
            emphasized = true,
            enabled = !imageImporting,
            editorColors = editorColors,
            onClick = onPickImage,
            modifier = Modifier.weight(1f),
        )
        if (hasCurrentFace) {
            QuickSourceTile(
                label = "当前卡面",
                symbol = MiuixIcons.Symbol.Copy,
                emphasized = false,
                enabled = !imageImporting,
                editorColors = editorColors,
                onClick = onUseCurrentFace,
                modifier = Modifier.weight(1f),
            )
        }
        QuickSourceTile(
            label = "示例图",
            symbol = MiuixIcons.Symbol.ImageIcon,
            emphasized = false,
            enabled = !imageImporting,
            editorColors = editorColors,
            onClick = onUseSample,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorText(
            text = "底图位置与变换",
            style = editorColors.footnote1Style.copy(fontWeight = FontWeight.SemiBold),
            color = editorColors.onSurfaceSummary,
            modifier = Modifier.weight(1f),
        )
        MiniActionChip(
            label = "适应",
            editorColors = editorColors,
            onClick = { onCfgChange(cfg.copy(scale = containScale, offsetX = 0f, offsetY = 0f)) },
        )
        Spacer(Modifier.width(6.dp))
        MiniActionChip(
            label = "居中重置",
            editorColors = editorColors,
            onClick = {
                onCfgChange(
                    cfg.copy(
                        scale = 1f,
                        offsetX = 0f,
                        offsetY = 0f,
                        rotate = 0f,
                        flipX = false,
                        flipY = false,
                    ),
                )
            },
        )
    }

    EditorGroupCard {
        LabeledSlider(
            title = "缩放",
            valueText = String.format("%.2fx", cfg.scale),
            value = cfg.scale,
            defaultValue = 1f,
            valueRange = 0.4f..4f,
            unit = "x",
            inputDecimals = 2,
            editorColors = editorColors,
            onValueChange = { onCfgChange(cfg.copy(scale = it)) },
        )
        EditorDivider(18.dp)
        LabeledSlider(
            title = "水平位置",
            valueText = String.format("%+.0f%%", cfg.offsetX * 100f),
            value = cfg.offsetX,
            defaultValue = 0f,
            valueRange = -0.5f..0.5f,
            unit = "%",
            inputMultiplier = 100f,
            editorColors = editorColors,
            onValueChange = { onCfgChange(cfg.copy(offsetX = it)) },
        )
        EditorDivider(18.dp)
        LabeledSlider(
            title = "垂直位置",
            valueText = String.format("%+.0f%%", cfg.offsetY * 100f),
            value = cfg.offsetY,
            defaultValue = 0f,
            valueRange = -0.5f..0.5f,
            unit = "%",
            inputMultiplier = 100f,
            editorColors = editorColors,
            onValueChange = { onCfgChange(cfg.copy(offsetY = it)) },
        )
        EditorDivider(18.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EditorButton(
                onClick = { onCfgChange(cfg.copy(flipX = !cfg.flipX)) },
                primary = cfg.flipX,
                compact = true,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                modifier = Modifier.weight(1f),
            ) {
                EditorText(
                    text = if (cfg.flipX) "已水平翻转" else "水平翻转",
                    style = editorColors.body1Style,
                    color = if (cfg.flipX) editorColors.onPrimary else editorColors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            EditorButton(
                onClick = { onCfgChange(cfg.copy(flipY = !cfg.flipY)) },
                primary = cfg.flipY,
                compact = true,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                modifier = Modifier.weight(1f),
            ) {
                EditorText(
                    text = if (cfg.flipY) "已垂直翻转" else "垂直翻转",
                    style = editorColors.body1Style,
                    color = if (cfg.flipY) editorColors.onPrimary else editorColors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }

    EditorGroupCard {
        EditorSwitchRow(
            title = "背景高斯模糊",
            summary = "对卡面底图应用高斯模糊，贴纸与文字保持清晰",
            checked = cfg.bgBlurEnabled,
            onCheckedChange = { onCfgChange(cfg.copy(bgBlurEnabled = it)) },
            isFirst = true,
            isLast = !cfg.bgBlurEnabled,
            isMultiItem = cfg.bgBlurEnabled,
        )
        AnimatedVisibility(
            visible = cfg.bgBlurEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column {
                EditorDivider(18.dp)
                LabeledSlider(
                    title = "模糊半径",
                    valueText = String.format("%.1f", cfg.bgBlurRadius),
                    value = cfg.bgBlurRadius,
                    defaultValue = 10f,
                    valueRange = 1f..30f,
                    unit = "",
                    inputDecimals = 1,
                    editorColors = editorColors,
                    onValueChange = { onCfgChange(cfg.copy(bgBlurRadius = it)) },
                )
            }
        }
    }

    EditorText(
        text = "在上方卡面预览单指拖动、双指缩放，双击可快速复位。",
        style = editorColors.footnote1Style,
        color = editorColors.onSurfaceSummary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun QuickSourceTile(
    label: String,
    symbol: top.yukonga.miuix.kmp.symbol.VariableSymbol,
    emphasized: Boolean,
    enabled: Boolean,
    editorColors: EditorColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (emphasized) {
        editorColors.primaryContainer
    } else {
        editorColors.cardSurface
    }
    val fgColor = if (emphasized) {
        editorColors.onPrimaryContainer
    } else {
        editorColors.onSurface
    }
    Column(
        modifier = modifier
            .adaptiveShapeClip(14.dp)
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EditorSymbolIcon(
            symbol = symbol,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(22.dp),
        )
        EditorText(
            text = label,
            style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniActionChip(
    label: String,
    editorColors: EditorColors,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .adaptiveShapeClip(8.dp)
            .background(editorColors.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        EditorText(
            text = label,
            style = editorColors.footnote2Style.copy(fontWeight = FontWeight.Medium),
            color = editorColors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StickersTab(
    cfg: CardFaceConfig,
    selectedStickerId: String?,
    editorColors: EditorColors,
    onCfgChange: (CardFaceConfig) -> Unit,
    onSelect: (String?) -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onOpenStickerPresets: (initialTab: Int) -> Unit,
    onSaveStickerPreset: () -> Unit,
    onRequestRename: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EditorButton(
            onClick = onAddText,
            primary = true,
            modifier = Modifier.weight(1f),
        ) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Add,
                contentDescription = null,
                tint = editorColors.onPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            EditorText(
                text = "添加文字",
                style = editorColors.body1Style,
                color = editorColors.onPrimary,
            )
        }
        EditorButton(
            onClick = onAddImage,
            modifier = Modifier.weight(1f),
        ) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Photos,
                contentDescription = null,
                tint = editorColors.onSecondaryVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            EditorText(
                text = "添加图片",
                style = editorColors.body1Style,
                color = editorColors.onSecondaryVariant,
            )
        }
    }

    EditorSectionTitle("预设")
    EditorGroupCard {
        val hasStickers = cfg.stickers.isNotEmpty()
        EditorArrowRow(
            title = "全国交通联合与贴纸预设",
            summary = "交联卡预设与自定义贴纸预设",
            isFirst = true,
            isLast = !hasStickers,
            isMultiItem = hasStickers,
            startIcon = {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Layers,
                    contentDescription = null,
                    tint = editorColors.primary,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = { onOpenStickerPresets(0) },
        )
        if (hasStickers) {
            EditorDivider(16.dp)
            EditorArrowRow(
                title = "保存当前贴纸为预设",
                summary = "保存当前贴纸的排版与样式",
                isFirst = false,
                isLast = true,
                isMultiItem = true,
                startIcon = {
                    EditorSymbolIcon(
                        symbol = MiuixIcons.Symbol.Download,
                        contentDescription = null,
                        tint = editorColors.onSurfaceActions,
                        modifier = Modifier.size(20.dp),
                    )
                },
                onClick = onSaveStickerPreset,
            )
        }
    }

    if (cfg.stickers.isEmpty()) {
        EditorGroupCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EditorText(
                    text = "还没有文字或图片贴纸",
                    style = editorColors.body1Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onSurface,
                )
                EditorText(
                    text = "添加后可直接点击预览上的贴纸或下方图层，进入专属属性面板精调样式。",
                    style = editorColors.footnote1Style,
                    color = editorColors.onSurfaceSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        EditorSectionTitle("图层列表（点击条目进入属性编辑 · 靠上为顶层）")
        EditorGroupCard {
            cfg.stickers.forEachIndexed { index, spec ->
                if (index > 0) {
                    EditorDivider(16.dp)
                }
                StickerRow(
                    spec = spec,
                    selected = spec.id == selectedStickerId,
                    isFirst = index == 0,
                    isLast = index == cfg.stickers.lastIndex,
                    editorColors = editorColors,
                    onClick = { onSelect(spec.id) },
                    onLongPressName = { onRequestRename(spec.id) },
                    onToggleVisible = {
                        onCfgChange(cfg.copy(stickers = cfg.stickers.update(spec.id) { it.copy(visible = !it.visible) }))
                    },
                    onMoveUp = {
                        onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index - 1)))
                    },
                    onMoveDown = {
                        onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index + 1)))
                    },
                    onDelete = {
                        onCfgChange(cfg.copy(stickers = cfg.stickers.filterNot { it.id == spec.id }))
                        if (selectedStickerId == spec.id) onSelect(null)
                    },
                )
            }
        }
    }
}

@Composable
private fun OutputAndBackupTab(
    hasStoredCustomFace: Boolean,
    exportScale: Int,
    faceSpec: FaceGeometry.FaceSpec,
    exportZipRunning: Boolean,
    exportPngRunning: Boolean,
    importZipRunning: Boolean,
    editorColors: EditorColors,
    onExportScaleChange: (Int) -> Unit,
    onExportZip: () -> Unit,
    onExportPng: () -> Unit,
    onImportZip: () -> Unit,
    onRestoreOriginal: () -> Unit,
) {
    val outW = faceSpec.designWidth.toInt() * exportScale
    val outH = faceSpec.designHeight.toInt() * exportScale

    EditorSectionTitle("导出画质")
    AnimatedVisibility(
        visible = exportScale >= 6,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        EditorGroupCard(
            containerColor = editorColors.error.copy(alpha = 0.12f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Info,
                    contentDescription = null,
                    tint = editorColors.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                EditorText(
                    text = "当前导出画质倍率过高，可能会导致卡面加载过慢、性能下降。",
                    style = editorColors.footnote1Style,
                    color = editorColors.error,
                )
            }
        }
    }

    EditorGroupCard {
        LabeledSlider(
            title = "导出倍率",
            valueText = "${exportScale}x · $outW × $outH",
            value = exportScale.toFloat(),
            defaultValue = 4f,
            valueRange = 1f..10f,
            keyPoints = listOf(1f, 2f, 3f, 4f, 5f, 6f, 8f, 10f),
            showKeyPoints = false,
            unit = "x",
            editorColors = editorColors,
            onValueChange = { onExportScaleChange(it.roundToInt()) },
        )
    }

    EditorSectionTitle("卡面导出与恢复")
    EditorGroupCard {
        EditorArrowRow(
            title = "导出可编辑卡面（ZIP）",
            summary = if (exportZipRunning) {
                "正在打包配置与资源…"
            } else {
                "导出配置、底图、贴纸与字体到 Download/${FaceRepository.DOWNLOAD_EXPORT_DIR}"
            },
            startIcon = {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Download,
                    contentDescription = null,
                    tint = editorColors.onSurfaceSummary,
                    modifier = Modifier.size(22.dp),
                )
            },
            isFirst = true,
            isMultiItem = true,
            onClick = onExportZip,
            enabled = !exportZipRunning,
        )
        EditorDivider(16.dp)
        EditorArrowRow(
            title = "导出纯图片卡面（PNG）",
            summary = if (exportPngRunning) {
                "正在渲染导出 PNG…"
            } else {
                "导出合成后的无损卡面图片到 Download/${FaceRepository.DOWNLOAD_EXPORT_DIR}"
            },
            startIcon = {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.ImageIcon,
                    contentDescription = null,
                    tint = editorColors.onSurfaceSummary,
                    modifier = Modifier.size(22.dp),
                )
            },
            isMultiItem = true,
            onClick = onExportPng,
            enabled = !exportPngRunning,
        )
        EditorDivider(16.dp)
        EditorArrowRow(
            title = "导入卡面（ZIP）",
            summary = if (importZipRunning) {
                "正在读取 ZIP…"
            } else {
                "从导出的 ZIP 恢复卡面配置与资源（覆盖当前卡片）"
            },
            startIcon = {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Import,
                    contentDescription = null,
                    tint = editorColors.onSurfaceSummary,
                    modifier = Modifier.size(22.dp),
                )
            },
            isLast = true,
            isMultiItem = true,
            onClick = onImportZip,
            enabled = !importZipRunning,
        )
    }

    if (hasStoredCustomFace) {
        EditorSectionTitle("恢复默认")
        EditorGroupCard {
            EditorArrowRow(
                title = "重置为钱包原始卡面",
                summary = "删除自定义卡面，立即恢复钱包原图",
                startIcon = {
                    EditorSymbolIcon(
                        symbol = MiuixIcons.Symbol.Reset,
                        contentDescription = null,
                        tint = editorColors.error,
                        modifier = Modifier.size(22.dp),
                    )
                },
                onClick = onRestoreOriginal,
            )
        }
    }
}

@Composable
private fun AppElementsTab(
    ctx: Context,
    target: EditorTarget,
    cfg: CardFaceConfig,
    editorColors: EditorColors,
    onCfgChange: (CardFaceConfig) -> Unit,
) {
    val installedWallets = remember { WalletPackages.installed(ctx) }
    val activeWallets = remember(target.walletPackage, installedWallets) {
        when {
            target.walletPackage != null -> listOf(target.walletPackage)
            installedWallets.isNotEmpty() -> installedWallets.map { it.packageName }
            else -> listOf(WalletPackages.HONOR)
        }
    }
    val perWallet = activeWallets.associateWith { pkg ->
        AppElements.forType(
            packageName = pkg,
            type = target.key.type,
            reported = if (pkg == WalletPackages.HONOR) target.appElementIds else emptyList(),
        )
    }
    val anyElements = perWallet.values.any { it.isNotEmpty() }

    if (!anyElements) {
        val walletNames = activeWallets.joinToString("、") { WalletPackages.displayName(it) }
        EditorText(
            text = "尚未识别到该卡类型的界面元素。\n\n完成对${walletNames}的界面分析后，这里会列出钱包自己绘制的卡片元素（名称、卡号、余额等），你可以单独选择隐藏它们。默认始终“保持原样”。",
            style = editorColors.footnote1Style,
            color = editorColors.onSurfaceSummary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    } else {
        perWallet.forEach { (pkg, ids) ->
            if (ids.isEmpty()) return@forEach
            EditorSectionTitle(WalletPackages.displayName(pkg) + " · " + pkg)
            EditorGroupCard {
                ids.forEachIndexed { index, id ->
                    if (index > 0) {
                        EditorDivider(16.dp)
                    }
                    val hidden = id in cfg.hiddenAppElements
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            EditorText(
                                text = AppElements.label(pkg, id),
                                style = editorColors.body1Style,
                                color = editorColors.onSurface,
                            )
                            EditorText(
                                text = if (hidden) "已隐藏" else "保持原样",
                                style = editorColors.footnote1Style,
                                color = if (hidden) {
                                    editorColors.primary
                                } else {
                                    editorColors.onSurfaceSummary
                                },
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        EditorInlineSegmented(
                            options = listOf("保持原样", "隐藏"),
                            selectedIndex = if (hidden) 1 else 0,
                            onSelect = { segIndex ->
                                val nextHidden = if (segIndex == 1) {
                                    (cfg.hiddenAppElements + id).distinct()
                                } else {
                                    cfg.hiddenAppElements - id
                                }
                                onCfgChange(cfg.copy(hiddenAppElements = nextHidden))
                            },
                            modifier = Modifier.width(148.dp),
                        )
                    }
                }
            }
        }
    }
    val walletNames = activeWallets.joinToString("、") { WalletPackages.displayName(it) }
    EditorText(
        text = "元素组件由${walletNames}自行绘制在卡片上方。隐藏操作在模块支持后生效，默认不修改任何内容。",
        style = editorColors.footnote1Style,
        color = editorColors.onSurfaceSummary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun StickerStudioPanel(
    spec: StickerSpec,
    textSubTab: Int,
    imageSubTab: Int,
    editorColors: EditorColors,
    onOpenFontPicker: () -> Unit,
    onOpenCustomColor: (String) -> Unit,
    onCfgChange: (StickerSpec) -> Unit,
) {
    val rotationHapticsContext = LocalContext.current
    if (spec.kind == StickerKind.TEXT) {
        when (textSubTab.coerceIn(0, 3)) {
            0 -> {
                EditorGroupCard {
                    EditorTextField(
                        value = spec.text,
                        onValueChange = { onCfgChange(spec.copy(text = it)) },
                        label = "文字内容",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    EditorText(
                        text = "文字颜色",
                        style = editorColors.footnote1Style,
                        color = editorColors.onSurfaceSummary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    ColorSwatchRow(
                        selectedColor = spec.color,
                        editorColors = editorColors,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        onSelect = { onCfgChange(spec.copy(color = it)) },
                        onCustomClick = { onOpenCustomColor("text") },
                    )
                    EditorDivider(16.dp)
                    EditorArrowRow(
                        title = "字体",
                        summary = stickerFontSummary(spec),
                        isLast = true,
                        isMultiItem = true,
                        onClick = onOpenFontPicker,
                    )
                }
            }
            1 -> {
                EditorGroupCard {
                    LabeledSlider(
                        title = "字号",
                        valueText = "${spec.sizeDp.roundToInt()}",
                        value = spec.sizeDp,
                        defaultValue = 24f,
                        valueRange = 6f..120f,
                        unit = "",
                        editorColors = editorColors,
                        onValueChange = { onCfgChange(spec.copy(sizeDp = it)) },
                    )
                    EditorDivider(16.dp)
                    LabeledSlider(
                        title = "粗细",
                        valueText = fontWeightLabel(spec.fontWeight),
                        value = spec.fontWeight.toFloat(),
                        defaultValue = 700f,
                        valueRange = 100f..900f,
                        unit = "",
                        editorColors = editorColors,
                        onValueChange = {
                            val quantized = ((it / 100f).roundToInt() * 100).coerceIn(100, 900)
                            onCfgChange(spec.copy(fontWeight = quantized))
                        },
                    )
                    EditorDivider(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorButton(
                            onClick = { onCfgChange(spec.copy(italic = !spec.italic)) },
                            primary = spec.italic,
                            compact = true,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            EditorText(
                                text = if (spec.italic) "斜体 · 开" else "斜体",
                                style = editorColors.body1Style,
                                color = if (spec.italic) editorColors.onPrimary else editorColors.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        EditorButton(
                            onClick = { onCfgChange(spec.copy(underline = !spec.underline)) },
                            primary = spec.underline,
                            compact = true,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            EditorText(
                                text = if (spec.underline) "下划线 · 开" else "下划线",
                                style = editorColors.body1Style,
                                color = if (spec.underline) editorColors.onPrimary else editorColors.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            2 -> {
                EditorGroupCard {
                    LabeledSlider(
                        title = "透明度",
                        valueText = "${(spec.alpha * 100f).roundToInt()}%",
                        value = spec.alpha,
                        defaultValue = 1f,
                        valueRange = 0.05f..1f,
                        unit = "%",
                        inputMultiplier = 100f,
                        editorColors = editorColors,
                        onValueChange = { onCfgChange(spec.copy(alpha = it)) },
                    )
                }
                EditorGroupCard {
                    EditorSwitchRow(
                        checked = spec.glow,
                        onCheckedChange = { onCfgChange(spec.copy(glow = it)) },
                        title = "文字发光",
                        summary = "在文字后方加柔和光晕",
                        isFirst = true,
                        isMultiItem = true,
                    )
                    AnimatedVisibility(
                        visible = spec.glow,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            ColorSwatchRow(
                                selectedColor = spec.glowColor,
                                editorColors = editorColors,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                onSelect = { onCfgChange(spec.copy(glowColor = it)) },
                                onCustomClick = { onOpenCustomColor("glow") },
                            )
                            LabeledSlider(
                                title = "发光半径",
                                valueText = "${spec.glowRadius.roundToInt()}",
                                value = spec.glowRadius,
                                defaultValue = 8f,
                                valueRange = 1f..30f,
                                unit = "",
                                editorColors = editorColors,
                                onValueChange = { onCfgChange(spec.copy(glowRadius = it)) },
                            )
                        }
                    }
                    EditorDivider(16.dp)
                    EditorSwitchRow(
                        checked = spec.stroke,
                        onCheckedChange = { onCfgChange(spec.copy(stroke = it)) },
                        title = "文字描边",
                        summary = "在文字外圈加一层轮廓",
                        isLast = !spec.stroke,
                        isMultiItem = true,
                    )
                    AnimatedVisibility(
                        visible = spec.stroke,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            ColorSwatchRow(
                                selectedColor = spec.strokeColor,
                                editorColors = editorColors,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                onSelect = { onCfgChange(spec.copy(strokeColor = it)) },
                                onCustomClick = { onOpenCustomColor("stroke") },
                            )
                            LabeledSlider(
                                title = "描边宽度",
                                valueText = String.format("%.1f", spec.strokeWidth),
                                value = spec.strokeWidth,
                                defaultValue = 2f,
                                valueRange = 0.5f..12f,
                                unit = "",
                                inputDecimals = 1,
                                editorColors = editorColors,
                                onValueChange = { onCfgChange(spec.copy(strokeWidth = it)) },
                            )
                        }
                    }
                }
            }
            else -> {
                StickerTransformCard(
                    spec = spec,
                    rotationHapticsContext = rotationHapticsContext,
                    editorColors = editorColors,
                    onCfgChange = onCfgChange,
                )
            }
        }
    } else {
        when (imageSubTab.coerceIn(0, 2)) {
            0 -> {
                EditorGroupCard {
                    LabeledSlider(
                        title = "尺寸",
                        valueText = "${(spec.w * 100f).roundToInt()}%",
                        value = spec.w,
                        defaultValue = 0.5f,
                        valueRange = 0.05f..2.0f,
                        unit = "%",
                        inputMultiplier = 100f,
                        editorColors = editorColors,
                        onValueChange = { onCfgChange(spec.copy(w = it)) },
                    )
                    EditorDivider(16.dp)
                    LabeledSlider(
                        title = "透明度",
                        valueText = "${(spec.alpha * 100f).roundToInt()}%",
                        value = spec.alpha,
                        defaultValue = 1f,
                        valueRange = 0.05f..1f,
                        unit = "%",
                        inputMultiplier = 100f,
                        editorColors = editorColors,
                        onValueChange = { onCfgChange(spec.copy(alpha = it)) },
                    )
                    EditorDivider(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorButton(
                            onClick = { onCfgChange(spec.copy(flipX = !spec.flipX)) },
                            primary = spec.flipX,
                            compact = true,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            EditorText(
                                text = if (spec.flipX) "已水平翻转" else "水平翻转",
                                style = editorColors.body1Style,
                                color = if (spec.flipX) editorColors.onPrimary else editorColors.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        EditorButton(
                            onClick = { onCfgChange(spec.copy(flipY = !spec.flipY)) },
                            primary = spec.flipY,
                            compact = true,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            EditorText(
                                text = if (spec.flipY) "已垂直翻转" else "垂直翻转",
                                style = editorColors.body1Style,
                                color = if (spec.flipY) editorColors.onPrimary else editorColors.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            1 -> {
                EditorGroupCard {
                    EditorSwitchRow(
                        checked = spec.glow,
                        onCheckedChange = { onCfgChange(spec.copy(glow = it)) },
                        title = "底发光",
                        summary = "在图片轮廓后方加柔和光晕",
                        isFirst = true,
                        isMultiItem = true,
                    )
                    AnimatedVisibility(
                        visible = spec.glow,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            ColorSwatchRow(
                                selectedColor = spec.glowColor,
                                editorColors = editorColors,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                onSelect = { onCfgChange(spec.copy(glowColor = it)) },
                                onCustomClick = { onOpenCustomColor("glow") },
                            )
                            LabeledSlider(
                                title = "发光半径",
                                valueText = "${spec.glowRadius.roundToInt()}",
                                value = spec.glowRadius,
                                defaultValue = 8f,
                                valueRange = 1f..30f,
                                unit = "",
                                editorColors = editorColors,
                                onValueChange = { onCfgChange(spec.copy(glowRadius = it)) },
                            )
                        }
                    }
                    EditorDivider(16.dp)
                    EditorSwitchRow(
                        checked = spec.stroke,
                        onCheckedChange = { onCfgChange(spec.copy(stroke = it)) },
                        title = "图片描边",
                        summary = "在图片轮廓外圈加一层描边",
                        isLast = !spec.stroke,
                        isMultiItem = true,
                    )
                    AnimatedVisibility(
                        visible = spec.stroke,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            ColorSwatchRow(
                                selectedColor = spec.strokeColor,
                                editorColors = editorColors,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                onSelect = { onCfgChange(spec.copy(strokeColor = it)) },
                                onCustomClick = { onOpenCustomColor("stroke") },
                            )
                            LabeledSlider(
                                title = "描边宽度",
                                valueText = String.format("%.1f", spec.strokeWidth),
                                value = spec.strokeWidth,
                                defaultValue = 2f,
                                valueRange = 0.5f..12f,
                                unit = "",
                                inputDecimals = 1,
                                editorColors = editorColors,
                                onValueChange = { onCfgChange(spec.copy(strokeWidth = it)) },
                            )
                        }
                    }
                }
            }
            else -> {
                StickerTransformCard(
                    spec = spec,
                    rotationHapticsContext = rotationHapticsContext,
                    editorColors = editorColors,
                    onCfgChange = onCfgChange,
                )
            }
        }
    }
}

@Composable
private fun StickerTransformCard(
    spec: StickerSpec,
    rotationHapticsContext: Context,
    editorColors: EditorColors,
    onCfgChange: (StickerSpec) -> Unit,
) {
    EditorGroupCard {
        LabeledSlider(
            title = "旋转",
            valueText = "${spec.rot.roundToInt()}°",
            value = spec.rot,
            defaultValue = 0f,
            valueRange = -270f..270f,
            keyPoints = (-270..270 step 90).map { it.toFloat() },
            magnetThreshold = 0.007f,
            unit = "°",
            editorColors = editorColors,
            onValueChange = { raw ->
                val nearest90 = (raw / 90f).roundToInt() * 90f
                val snapped = if (abs(raw - nearest90) <= ROTATION_SNAP_DEGREES) nearest90 else raw
                onCfgChange(spec.copy(rot = FaceGeometry.clampRotation(snapped)))
            },
            onValueChangeFinished = { finalValue ->
                val nearest90 = (finalValue / 90f).roundToInt() * 90f
                if (abs(finalValue - nearest90) <= ROTATION_RELEASE_SNAP_DEGREES &&
                    abs(finalValue - nearest90) > 0.01f
                ) {
                    onCfgChange(spec.copy(rot = FaceGeometry.clampRotation(nearest90)))
                    Haptics.tick(rotationHapticsContext)
                }
            },
        )
        EditorDivider(16.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(-90f, "-90°", 1f),
                Triple(0f, "0°", 0.85f),
                Triple(90f, "+90°", 1f),
            ).forEach { (angle, label, weight) ->
                val active = abs(spec.rot - angle) < 0.5f
                EditorButton(
                    onClick = { onCfgChange(spec.copy(rot = angle)) },
                    modifier = Modifier.weight(weight),
                    compact = true,
                    insideMargin = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                    primary = active,
                ) {
                    EditorText(
                        text = label,
                        style = editorColors.body2Style.copy(fontWeight = FontWeight.Medium),
                        color = if (active) editorColors.onPrimary else editorColors.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            EditorButton(
                onClick = {
                    onCfgChange(
                        spec.copy(
                            cx = 0.5f,
                            cy = 0.5f,
                            rot = 0f,
                            sizeDp = if (spec.kind == StickerKind.TEXT) 24f else spec.sizeDp,
                            w = if (spec.kind == StickerKind.IMAGE) 0.32f else spec.w,
                            flipX = false,
                            flipY = false,
                        ),
                    )
                },
                modifier = Modifier.weight(1.45f),
                compact = true,
                insideMargin = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
            ) {
                EditorText(
                    text = "居中重置",
                    style = editorColors.body2Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun LayersBottomSheet(
    show: Boolean,
    cfg: CardFaceConfig,
    selectedState: State<String?>,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onSelectSticker: (String) -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onRequestRename: (String) -> Unit,
    onCfgChange: (CardFaceConfig) -> Unit,
) {
    val selectedId = selectedState.value
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxListHeight = (screenHeight * 0.48f).coerceAtLeast(180.dp)
    PanelBottomSheet(
        show = show,
        title = "图层管理（${cfg.stickers.size}）",
        scrollableContent = false,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            if (cfg.stickers.isEmpty()) {
                EditorText(
                    text = "当前还没有叠加贴纸，可直接在下方添加文字或图片贴纸。",
                    style = editorColors.footnote1Style,
                    color = editorColors.onSurfaceSummary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxListHeight),
                ) {
                    items(cfg.stickers.size) { index ->
                        val spec = cfg.stickers[index]
                        if (index > 0) {
                            EditorDivider(8.dp)
                        }
                        StickerRow(
                            spec = spec,
                            selected = spec.id == selectedId,
                            isFirst = index == 0,
                            isLast = index == cfg.stickers.lastIndex,
                            editorColors = editorColors,
                            onClick = { onSelectSticker(spec.id) },
                            onLongPressName = { onRequestRename(spec.id) },
                            onToggleVisible = {
                                onCfgChange(
                                    cfg.copy(stickers = cfg.stickers.update(spec.id) { it.copy(visible = !it.visible) }),
                                )
                            },
                            onMoveUp = {
                                onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index - 1)))
                            },
                            onMoveDown = {
                                onCfgChange(cfg.copy(stickers = cfg.stickers.move(index, index + 1)))
                            },
                            onDelete = {
                                onCfgChange(cfg.copy(stickers = cfg.stickers.filterNot { it.id == spec.id }))
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorButton(
                    onClick = onAddText,
                    primary = true,
                    modifier = Modifier.weight(1f),
                ) {
                    EditorText(
                        text = "+ 添加文字",
                        style = editorColors.body1Style,
                        color = editorColors.onPrimary,
                    )
                }
                EditorButton(
                    onClick = onAddImage,
                    modifier = Modifier.weight(1f),
                ) {
                    EditorText(
                        text = "+ 添加图片",
                        style = editorColors.body1Style,
                        color = editorColors.onSurface,
                    )
                }
            }
        }
    }
}

private fun stickerFontSummary(spec: StickerSpec): String {
    if (!spec.customFontPath.isNullOrEmpty()) {
        return runCatching { java.io.File(spec.customFontPath).name + "（自定义）" }
            .getOrDefault("自定义字体（自定义）")
    }
    val family = spec.fontFamily
    if (family.isNullOrEmpty()) return "Sans Serif（西文，默认）"
    return FaceTypefaces.BUILT_IN_FAMILIES.firstOrNull { it.first == family }?.second ?: family
}

private fun fontWeightLabel(weight: Int): String = when {
    weight <= 200 -> "极细 $weight"
    weight <= 300 -> "细 $weight"
    weight <= 400 -> "常规 $weight"
    weight <= 500 -> "中等 $weight"
    weight <= 600 -> "半粗 $weight"
    weight <= 700 -> "粗 $weight"
    weight <= 800 -> "特粗 $weight"
    else -> "极粗 $weight"
}

@Composable
private fun ColorSwatchRow(
    selectedColor: Int,
    editorColors: EditorColors,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
    onCustomClick: (() -> Unit)? = null,
) {
    val isCustom = selectedColor !in STICKER_COLORS
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        STICKER_COLORS.forEach { colorInt ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(colorInt))
                    .border(
                        width = if (selectedColor == colorInt) 3.dp else 1.dp,
                        color = if (selectedColor == colorInt) {
                            editorColors.primary
                        } else {
                            editorColors.outline
                        },
                        shape = CircleShape,
                    )
                    .clickable { onSelect(colorInt) },
            )
        }
        if (onCustomClick != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCustom) Color(selectedColor) else editorColors.secondaryVariant,
                    )
                    .border(
                        width = if (isCustom) 3.dp else 1.dp,
                        color = if (isCustom) {
                            editorColors.primary
                        } else {
                            editorColors.outline
                        },
                        shape = CircleShape,
                    )
                    .clickable { onCustomClick() },
                contentAlignment = Alignment.Center,
            ) {
                EditorText(
                    text = "＋",
                    style = editorColors.body1Style,
                    color = if (isCustom) {
                        Color.White
                    } else {
                        editorColors.onSecondaryVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun FontOptionRow(
    label: String,
    previewFamily: FontFamily?,
    selected: Boolean,
    editorColors: EditorColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveShapeClip(12.dp)
            .background(
                if (selected) {
                    editorColors.tertiaryContainer
                } else {
                    Color.Transparent
                },
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            EditorText(
                text = label,
                style = editorColors.body1Style.copy(
                    fontFamily = previewFamily ?: editorColors.body1Style.fontFamily,
                ),
                color = if (selected) {
                    editorColors.onTertiaryContainer
                } else {
                    editorColors.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            EditorText(
                text = "卡面示例 AaBb 1234",
                style = editorColors.footnote2Style.copy(
                    fontFamily = previewFamily ?: editorColors.footnote2Style.fontFamily,
                ),
                color = editorColors.onSurfaceSummary,
                maxLines = 1,
            )
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Ok,
                contentDescription = "已选",
                tint = editorColors.primary,
                modifier = Modifier.size(20.dp),
                weight = SymbolWeights.Medium,
            )
        }
    }
}

@Composable
private fun FontPickerBottomSheetBody(
    selectedState: State<String?>,
    cfg: CardFaceConfig,
    fontImporting: Boolean,
    editorColors: EditorColors,
    onApplyFamily: (String, String?, String?) -> Unit,
    onImport: () -> Unit,
    onClose: () -> Unit,
) {
    val sticker = cfg.stickers.firstOrNull {
        it.id == selectedState.value && it.kind == StickerKind.TEXT
    }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val listMaxHeight = (screenHeight * 0.52f).coerceAtLeast(200.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
    ) {
        if (sticker != null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMaxHeight),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item("default") {
                    val tf = remember {
                        runCatching { FontFamily(FaceTypefaces.resolve(null, null, 400, false)) }
                            .getOrNull()
                    }
                    FontOptionRow(
                        label = "Sans Serif（西文，默认）",
                        previewFamily = tf,
                        selected = sticker.customFontPath == null && sticker.fontFamily.isNullOrEmpty(),
                        editorColors = editorColors,
                    ) { onApplyFamily(sticker.id, null, null) }
                }
                FaceTypefaces.BUILT_IN_FAMILIES.forEach { (family, label) ->
                    item(family) {
                        val tf = remember(family) {
                            runCatching { FontFamily(FaceTypefaces.resolve(null, family, 400, false)) }
                                .getOrNull()
                        }
                        FontOptionRow(
                            label = label,
                            previewFamily = tf,
                            selected = sticker.customFontPath == null && sticker.fontFamily == family,
                            editorColors = editorColors,
                        ) { onApplyFamily(sticker.id, family, null) }
                    }
                }
                if (!sticker.customFontPath.isNullOrEmpty()) {
                    item("custom") {
                        val customPath = sticker.customFontPath
                        val customName = runCatching {
                            java.io.File(customPath!!).name
                        }.getOrDefault("自定义字体")
                        val tf = remember(customPath) {
                            runCatching {
                                FontFamily(FaceTypefaces.resolve(customPath, "custom", 400, false))
                            }.getOrNull()
                        }
                        FontOptionRow(
                            label = "$customName（自定义）",
                            previewFamily = tf,
                            selected = true,
                            editorColors = editorColors,
                        ) { }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            EditorButton(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth(),
                enabled = !fontImporting,
                primary = true,
            ) {
                EditorText(
                    text = if (fontImporting) "正在导入…" else "导入字体文件（.ttf / .otf）",
                    style = editorColors.body1Style,
                    color = editorColors.onPrimary,
                )
            }
        } else {
            EditorText(
                text = "请先选中一个文字贴纸",
                style = editorColors.footnote1Style,
                color = editorColors.onSurfaceSummary,
            )
        }
        Spacer(Modifier.height(10.dp))
        EditorButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            EditorText(
                text = "关闭",
                style = editorColors.body1Style,
                color = editorColors.onSurface,
            )
        }
    }
}

@Composable
private fun PreviewWithSelection(
    selectedState: State<String?>,
    cfg: CardFaceConfig,
    cfgState: androidx.compose.runtime.MutableState<CardFaceConfig>? = null,
    modifier: Modifier = Modifier,
    walletPackage: String? = null,
    borderColor: Color? = null,
    accentColor: Color? = null,
    backgroundImagePath: String? = null,
    snapEnabled: Boolean = false,
    onCfgChange: (CardFaceConfig) -> Unit,
    onStickerSelected: (String?) -> Unit,
) {
    CardFacePreview(
        cfg = cfg,
        cfgState = cfgState,
        modifier = modifier,
        selectedStickerIdState = selectedState,
        walletPackage = walletPackage,
        borderColor = borderColor,
        accentColor = accentColor,
        backgroundImagePath = backgroundImagePath,
        snapEnabled = snapEnabled,
        onCfgChange = onCfgChange,
        onStickerSelected = onStickerSelected,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerRow(
    spec: StickerSpec,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    editorColors: EditorColors,
    onClick: () -> Unit,
    onLongPressName: () -> Unit,
    onToggleVisible: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) editorColors.tertiaryContainer else Color.Transparent,
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .adaptiveShapeClip(8.dp)
                .background(editorColors.secondaryVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (spec.kind == StickerKind.TEXT) {
                EditorText(
                    text = "文",
                    style = editorColors.body2Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onSecondaryVariant,
                )
            } else {
                StickerThumbnail(
                    path = spec.imagePath,
                    editorColors = editorColors,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            EditorText(
                text = stickerDisplayName(spec),
                style = editorColors.body1Style,
                color = editorColors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .adaptiveShapeClip(6.dp)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongPressName,
                    ),
            )
            EditorText(
                text = if (spec.visible) "显示中" else "已隐藏",
                style = editorColors.footnote2Style,
                color = editorColors.onSurfaceSummary,
            )
        }
        EditorIconButton(onClick = onMoveUp, enabled = !isFirst, modifier = Modifier.size(34.dp)) {
            EditorSymbolIcon(
                symbol = EditorIcons.Chevron,
                contentDescription = "上移一层",
                tint = if (!isFirst) {
                    editorColors.onSurfaceActions
                } else {
                    editorColors.disabledOnSurface
                },
                modifier = Modifier
                    .size(18.dp)
                    .rotate(-90f),
            )
        }
        EditorIconButton(onClick = onMoveDown, enabled = !isLast, modifier = Modifier.size(34.dp)) {
            EditorSymbolIcon(
                symbol = EditorIcons.Chevron,
                contentDescription = "下移一层",
                tint = if (!isLast) {
                    editorColors.onSurfaceActions
                } else {
                    editorColors.disabledOnSurface
                },
                modifier = Modifier
                    .size(18.dp)
                    .rotate(90f),
            )
        }
        Spacer(Modifier.width(4.dp))
        EditorSwitch(checked = spec.visible, onCheckedChange = { onToggleVisible() })
        EditorIconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Delete,
                contentDescription = "删除",
                tint = editorColors.onSurfaceActions,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun stickerDisplayName(spec: StickerSpec): String {
    val custom = spec.name?.takeIf { it.isNotBlank() }
    if (custom != null) return custom
    return if (spec.kind == StickerKind.TEXT) {
        spec.text.ifBlank { "（空文字）" }
    } else {
        "图片贴纸"
    }
}

@Composable
private fun StickerThumbnail(
    path: String?,
    editorColors: EditorColors,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path) {
        value = if (path.isNullOrEmpty()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { FaceImageLoader.load(path, 128)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    val image = bitmap
    if (image != null) {
        androidx.compose.foundation.Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.adaptiveShapeClip(8.dp),
        )
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Photos,
                contentDescription = null,
                tint = editorColors.onSecondaryVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    defaultValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    keyPoints: List<Float> = listOf(defaultValue),
    magnetThreshold: Float = 0.018f,
    showKeyPoints: Boolean = true,
    unit: String = "",
    inputMultiplier: Float = 1f,
    inputDecimals: Int = 0,
    editorColors: EditorColors,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: ((Float) -> Unit)? = null,
) {
    val hapticsContext = LocalContext.current
    val density = LocalDensity.current
    val thumbRadiusPx = with(density) { 10.dp.toPx() }
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var lastValue by remember { mutableStateOf(value) }
    LaunchedEffect(value) { lastValue = value }
    var showInputDialog by remember { mutableStateOf(false) }

    val points = keyPoints.ifEmpty { listOf(defaultValue) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val hapticBand = span * 0.01f
    var insideKeyPoint by remember { mutableStateOf(false) }
    var lastEndTickAt by remember { mutableLongStateOf(0L) }
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)

    fun displayOf(raw: Float): String =
        String.format(java.util.Locale.US, "%.${inputDecimals}f", raw * inputMultiplier)

    fun emit(newValue: Float) {
        val coerced = newValue.coerceIn(valueRange.start, valueRange.endInclusive)
        if (abs(coerced - lastValue) < 0.000001f) return
        val nowInside = points.any { abs(coerced - it) <= hapticBand }
        val atStart = coerced <= valueRange.start + 0.0001f
        val atEnd = coerced >= valueRange.endInclusive - 0.0001f
        val wasAtStart = lastValue <= valueRange.start + 0.0001f
        val wasAtEnd = lastValue >= valueRange.endInclusive - 0.0001f
        lastValue = coerced
        if (nowInside && !insideKeyPoint) {
            insideKeyPoint = true
            Haptics.tick(hapticsContext)
        } else if (!nowInside) {
            insideKeyPoint = false
        }
        if ((atStart && !wasAtStart) || (atEnd && !wasAtEnd)) {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastEndTickAt >= 100L) {
                lastEndTickAt = now
                Haptics.tick(hapticsContext)
            }
        }
        onValueChange(coerced)
    }

    val isModified = abs(value - defaultValue) >= 0.0001f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorText(
                text = title,
                style = editorColors.body1Style,
                color = editorColors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            EditorIconButton(
                onClick = { emit(defaultValue) },
                modifier = Modifier.size(28.dp),
            ) {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Reset,
                    contentDescription = "$title 重置为默认",
                    tint = if (isModified) {
                        editorColors.primary
                    } else {
                        editorColors.onSurfaceActions
                    },
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .adaptiveShapeClip(6.dp)
                    .background(editorColors.tertiaryContainer)
                    .clickable { showInputDialog = true }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                EditorText(
                    text = valueText,
                    style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
                    color = editorColors.onTertiaryContainer,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val sliderModifier = if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(valueRange, defaultValue, trackWidthPx) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPosition = down.position
                        var moved = false
                        var upPosition = downPosition
                        var released = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            upPosition = change.position
                            if ((upPosition - downPosition).getDistance() > slop) moved = true
                            if (!change.pressed) {
                                released = true
                                break
                            }
                        }
                        if (!moved && trackWidthPx > 0) {
                            val usable = (trackWidthPx - 2f * thumbRadiusPx).coerceAtLeast(1f)
                            val fraction = ((upPosition.x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
                            emit(
                                valueRange.start +
                                    fraction * (valueRange.endInclusive - valueRange.start),
                            )
                        }
                        if (released) latestOnFinish?.invoke(lastValue)
                    }
                }
        }
        EditorSlider(
            title = title,
            value = value,
            valueRange = valueRange,
            onValueChange = { emit(it) },
            keyPoints = points,
            showKeyPoints = showKeyPoints,
            magnetThreshold = magnetThreshold,
            modifier = sliderModifier,
            onCouiDragFinished = { latestOnFinish?.invoke(lastValue) },
        )
    }

    val rangeHint = "范围：" + displayOf(valueRange.start) + unit + " ~ " +
        displayOf(valueRange.endInclusive) + unit
    var inputText by remember(showInputDialog) { mutableStateOf(displayOf(value)) }
    var errorText by remember(showInputDialog) { mutableStateOf<String?>(null) }

    PanelDialog(
        show = showInputDialog,
        title = "输入$title",
        summary = rangeHint,
        onDismissRequest = { showInputDialog = false },
        actions = listOf(
            listOf(
                PanelAction(text = "取消", onClick = { showInputDialog = false }),
                PanelAction(
                    text = "确定",
                    primary = true,
                    onClick = {
                        val normalized = inputText.trim()
                            .replace('，', '.')
                            .replace("＋", "+")
                            .replace("－", "-")
                        val parsed = normalized.toFloatOrNull()
                        if (parsed == null || !parsed.isFinite()) {
                            errorText = "请输入有效数字（$rangeHint）"
                        } else {
                            val raw = parsed / inputMultiplier
                            val clamped = raw.coerceIn(
                                valueRange.start,
                                valueRange.endInclusive,
                            )
                            emit(clamped)
                            showInputDialog = false
                            if (abs(clamped - raw) > 0.000001f) {
                                Toast.makeText(
                                    hapticsContext,
                                    "已按范围限制为 " + displayOf(clamped) + unit,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                ),
            ),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            EditorTextField(
                value = inputText,
                onValueChange = {
                    inputText = it
                    errorText = null
                },
                label = "$title$unit",
                modifier = Modifier.fillMaxWidth(),
                inDialog = true,
            )
            if (errorText != null) {
                Spacer(Modifier.height(6.dp))
                EditorText(
                    text = errorText!!,
                    style = editorColors.footnote1Style,
                    color = editorColors.error,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColorPickerBottomSheet(
    show: Boolean,
    title: String,
    initialColor: Int,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val ctx = LocalContext.current
    val isCoui = LocalResolvedUiStyle.current == ResolvedUiStyle.COUI
    var hex by remember(show, initialColor) { mutableStateOf(colorToHex(initialColor)) }
    var savedSlots by remember(show) { mutableStateOf(EditorPrefs.getSavedPaletteColors(ctx)) }
    val parsed = parseHexColor(hex)
    val pickerColor = parsed?.let { Color(it) } ?: Color(initialColor)

    PanelBottomSheet(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isCoui) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = if (isCoui) 16.dp else 0.dp)
                .padding(bottom = 16.dp),
        ) {
            EditorText(
                text = "预设色",
                style = editorColors.footnote1Style,
                color = editorColors.onSurfaceSummary,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RAINBOW_PRESET_COLORS.forEach { colorInt ->
                    val isSelected = parsed == colorInt
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(colorInt))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) {
                                    editorColors.primary
                                } else {
                                    editorColors.outline
                                },
                                shape = CircleShape,
                            )
                            .clickable { hex = colorToHex(colorInt) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorText(
                    text = "存色盘",
                    style = editorColors.footnote1Style,
                    color = editorColors.onSurfaceSummary,
                )
                EditorText(
                    text = "点空位存入 · 长按清除",
                    style = editorColors.footnote2Style,
                    color = editorColors.onSurfaceActions,
                )
            }
            Spacer(Modifier.height(8.dp))
            listOf(0 until 7, 7 until EditorPrefs.SAVED_PALETTE_SLOTS).forEach { rowIndices ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowIndices.forEach { slotIdx ->
                        val savedColor = savedSlots.getOrNull(slotIdx)
                        if (savedColor != null) {
                            val isSelected = parsed == savedColor
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(savedColor))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            editorColors.primary
                                        } else {
                                            editorColors.outline
                                        },
                                        shape = CircleShape,
                                    )
                                    .combinedClickable(
                                        onClick = { hex = colorToHex(savedColor) },
                                        onLongClick = {
                                            Haptics.tick(ctx)
                                            EditorPrefs.setSavedPaletteColor(ctx, slotIdx, null)
                                            savedSlots = EditorPrefs.getSavedPaletteColors(ctx)
                                            Toast.makeText(ctx, "已清除该存色", Toast.LENGTH_SHORT).show()
                                        },
                                    ),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(editorColors.secondaryContainer)
                                    .border(
                                        width = 1.dp,
                                        color = editorColors.outline.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        val colorToSave = parsed ?: initialColor
                                        Haptics.tick(ctx)
                                        EditorPrefs.setSavedPaletteColor(ctx, slotIdx, colorToSave)
                                        savedSlots = EditorPrefs.getSavedPaletteColors(ctx)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                EditorSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Add,
                                    contentDescription = "存入当前颜色",
                                    tint = editorColors.onSurfaceActions,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            EditorColorPicker(
                color = pickerColor,
                onColorChanged = { newColor ->
                    hex = colorToHex(newColor.toArgb())
                },
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(parsed?.let { Color(it) } ?: Color.Transparent)
                        .border(1.dp, editorColors.outline, CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                EditorTextField(
                    value = hex,
                    onValueChange = { hex = it },
                    label = "#RRGGBB / #AARRGGBB",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))
            EditorText(
                text = if (parsed == null) {
                    "颜色格式无效（示例：#FF3482FF，支持 #RGB 简写与全角输入）"
                } else {
                    "当前色值 ${colorToHex(parsed)}"
                },
                style = editorColors.footnote1Style,
                color = if (parsed == null) {
                    editorColors.error
                } else {
                    editorColors.onSurfaceSummary
                },
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    EditorText(
                        text = "取消",
                        style = editorColors.body1Style,
                        color = editorColors.onSurface,
                    )
                }
                EditorButton(
                    onClick = { parsed?.let(onApply) },
                    modifier = Modifier.weight(1f),
                    enabled = parsed != null,
                    primary = true,
                ) {
                    EditorText(
                        text = "应用",
                        style = editorColors.body1Style,
                        color = editorColors.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameStickerDialog(
    show: Boolean,
    spec: StickerSpec?,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(show, spec?.id) { mutableStateOf(spec?.name ?: "") }
    PanelDialog(
        show = show,
        title = "重命名元素",
        summary = "留空则恢复默认名称；长按列表中的名称也可重命名。",
        onDismissRequest = onDismiss,
        actions = listOf(
            listOf(
                PanelAction(text = "取消", onClick = onDismiss),
                PanelAction(
                    text = "确定",
                    primary = true,
                    onClick = { onConfirm(name.trim()) },
                ),
            ),
        ),
    ) {
        EditorTextField(
            value = name,
            onValueChange = { name = it },
            label = "元素名称",
            modifier = Modifier.fillMaxWidth(),
            inDialog = true,
        )
    }
}

@Composable
private fun AddTextDialog(
    show: Boolean,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit,
) {
    var text by remember(show) { mutableStateOf("") }
    var color by remember(show) { mutableStateOf(STICKER_COLORS[0]) }
    PanelDialog(
        show = show,
        title = "添加文字",
        summary = "文字会显示在卡面图片上方，可拖动调整位置。",
        onDismissRequest = onDismiss,
        actions = listOf(
            listOf(
                PanelAction(text = "取消", onClick = onDismiss),
                PanelAction(
                    text = "添加",
                    primary = true,
                    enabled = text.isNotBlank(),
                    onClick = { if (text.isNotBlank()) onConfirm(text.trim(), color) },
                ),
            ),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            EditorTextField(
                value = text,
                onValueChange = { text = it },
                label = "输入文字",
                modifier = Modifier.fillMaxWidth(),
                inDialog = true,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                STICKER_COLORS.forEach { colorInt ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(colorInt))
                            .border(
                                width = if (color == colorInt) 3.dp else 1.dp,
                                color = if (color == colorInt) {
                                    editorColors.primary
                                } else {
                                    editorColors.outline
                                },
                                shape = CircleShape,
                            )
                            .clickable { color = colorInt },
                    )
                }
            }
        }
    }
}

private const val ROTATION_SNAP_DEGREES = 11f
private const val ROTATION_RELEASE_SNAP_DEGREES = 15f
private fun newStickerId(): String = "s_" + UUID.randomUUID().toString().take(8)

private fun List<StickerSpec>.update(id: String, block: (StickerSpec) -> StickerSpec): List<StickerSpec> =
    map { if (it.id == id) block(it) else it }

private fun List<StickerSpec>.move(from: Int, to: Int): List<StickerSpec> {
    if (from == to || from !in indices || to !in indices) return this
    val list = toMutableList()
    val item = list.removeAt(from)
    list.add(to, item)
    return list
}
