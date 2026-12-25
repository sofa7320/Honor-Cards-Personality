package io.github.ohmynfccard.ui.editor

import android.os.Build
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import io.github.ohmynfccard.ui.components.captureLiquidGlassBackdrop
import io.github.ohmynfccard.ui.components.rememberLiquidGlassBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.TopAppBarSurface
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.FaceGeometry
import io.github.ohmynfccard.data.CardFaceConfig
import io.github.ohmynfccard.data.StickerKind
import io.github.ohmynfccard.data.StickerSpec
import io.github.ohmynfccard.ui.components.EditorColors
import io.github.ohmynfccard.ui.components.EditorIconButton
import io.github.ohmynfccard.ui.components.EditorIcons
import io.github.ohmynfccard.ui.components.EditorSymbolIcon
import io.github.ohmynfccard.ui.components.EditorTabStrip
import io.github.ohmynfccard.ui.components.EditorText
import io.github.ohmynfccard.ui.components.LiquidGlassEditorTabs
import io.github.ohmynfccard.ui.components.adaptiveShapeClip
import io.github.ohmynfccard.ui.components.miuixTransitionBlur
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop as LiquidLayerBackdrop
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show

@Composable
internal fun CanvasQuickBar(
    selectedState: State<String?>,
    stickers: List<StickerSpec>,
    faceSpec: FaceGeometry.FaceSpec,
    exportScale: Int,
    snapEnabled: Boolean,
    editorColors: EditorColors,
    onToggleSnap: () -> Unit,
    onOpenLayers: () -> Unit,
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
                text = "${faceSpec.designWidth.toInt()}:${faceSpec.designHeight.toInt()} (${exportScale}x, " + 
                       "${faceSpec.designWidth.toInt() * exportScale}×" +
                       "${faceSpec.designHeight.toInt() * exportScale})",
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
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .adaptiveShapeClip(10.dp)
                .background(editorColors.secondaryContainer)
                .clickable { onOpenLayers() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            EditorText(
                text = "图层 ${stickers.size}",
                style = editorColors.footnote2Style.copy(fontWeight = FontWeight.Medium),
                color = editorColors.onSurfaceSummary,
                maxLines = 1,
                softWrap = false,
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
internal fun EditorModeTabStrip(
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
internal fun EditorConsoleBody(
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
                        }
                    }
                    if (sticker != null) {
                        val sub = when (page) {
                            is EditorConsolePage.TextStudio -> page.subTab
                            is EditorConsolePage.ImageStudio -> page.subTab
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
internal fun ColumnScope.EditorWorkbenchHost(
    ctx: Context,
    target: EditorTarget,
    state: EditorSessionState,
    overlays: EditorOverlayState,
    presets: EditorPresetState,
    actions: EditorActions,
    editorColors: EditorColors,
    isCoui: Boolean,
    isDark: Boolean,
    editorBlurEnabled: Boolean,
    miuixGlassEnabled: Boolean,
    liquidGlassTabsEnabled: Boolean,
    previewImage: ImageBitmap?,
    faceSpec: FaceGeometry.FaceSpec,
    innerPadding: PaddingValues,
) {
    with(actions) {
        with(state) {
            with(overlays) {
                with(presets) {
                    val surfaceColor = editorColors.surface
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
                                    onPickImage = { pickSource() },
                                    onUseCurrentFace = { useCurrentFaceAsSource() },
                                    onUseSample = { useSampleImage() },
                                    onExportZip = { openExportZipDialog() },
                                    onExportPng = { exportCurrentCardPng() },
                                    onImportZip = { pickCardZip() },
                                    onExportScaleChange = { exportScale = it },
                                    onRestoreOriginal = { showRestoreDialog = true },
                                    onCfgChange = { cfg = it },
                                    onSelectSticker = { selectedSticker.value = it },
                                    onAddText = { showAddText = true },
                                    onAddImage = { pickSticker() },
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
                                        onOpenLayers = { showLayersSheet = true },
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
                                        onOpenLayers = { showLayersSheet = true },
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
    }
}
