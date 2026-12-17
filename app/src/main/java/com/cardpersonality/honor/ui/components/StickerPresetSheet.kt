package com.cardpersonality.honor.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.FaceRenderer
import com.cardpersonality.honor.data.BuiltinTransitPreset
import com.cardpersonality.honor.data.BuiltinTransitPresets
import com.cardpersonality.honor.data.StickerSpec
import com.cardpersonality.honor.data.TUnionBadgeStyle
import com.cardpersonality.honor.data.TUnionCorner
import com.cardpersonality.honor.data.TUnionCornerOverride
import com.cardpersonality.honor.data.TransitRegion
import com.cardpersonality.honor.data.UserStickerPreset
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** In-memory cache of decoded real transit logo PNG thumbnails for smooth 120fps scrolling. */
private object TransitLogoPreviewCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    suspend fun load(ctx: Context, assetFile: String): ImageBitmap? {
        cache.get(assetFile)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(assetFile)?.let { return@withContext it }
            runCatching {
                val path = "${BuiltinTransitPresets.ASSET_DIR}/$assetFile"
                ctx.assets.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.also { bmp ->
                cache.put(assetFile, bmp)
            }
        }
    }
}

/** In-memory cache of rendered real thumbnails for user-saved custom sticker presets. */
private object UserPresetThumbCache {
    private val cache = LruCache<String, ImageBitmap>(48)

    suspend fun render(ctx: Context, cacheKey: String, stickers: List<StickerSpec>): ImageBitmap? {
        cache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(cacheKey)?.let { return@withContext it }
            FaceRenderer.renderStickersThumbnail(ctx, stickers, 336, 208)
                ?.asImageBitmap()
                ?.also { bmp -> cache.put(cacheKey, bmp) }
        }
    }
}

@Composable
private fun rememberTransitAssetBitmap(assetFile: String?): ImageBitmap? {
    val ctx = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = assetFile) {
        value = if (assetFile.isNullOrBlank()) null else TransitLogoPreviewCache.load(ctx, assetFile)
    }
    return state
}

/**
 * Resolves the neutral card background for preset rows / empty state inside the sheet.
 * Avoids `.copy(alpha = ...)` overwriting COUI's translucent `secondaryContainer` alpha
 * (`0x14000000` in light mode / `0x1FFFFFFF` in dark mode), which previously caused dark/white
 * miscolored blocks in COUI sheets.
 */
@Composable
private fun presetSheetCardColor(editorColors: EditorColors): Color {
    return if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        if (editorColors.isDark) Color(0x14FFFFFF) else Color(0x0B000000)
    } else {
        editorColors.secondaryContainer.copy(
            alpha = editorColors.secondaryContainer.alpha * if (editorColors.isDark) 0.55f else 0.65f,
        )
    }
}

/**
 * Dual-theme (Miuix & COUI) sticker layout preset browser & manager sheet:
 * - Tab 0 ("全国交通联合"): curated built-in China T-Union transit card layouts backed by genuine
 *   official PNG logos in `assets/transit_logos/` with unified white-bordered T-Union badge.
 * - Tab 1 ("我的预设"): user-saved and imported sticker presets with live rendered sticker
 *   thumbnails, Save Current, Import ZIP, Export ZIP, Rename, Delete, and 1-tap Apply.
 */
@Composable
fun StickerPresetBottomSheet(
    show: Boolean,
    initialTab: Int,
    currentStickers: List<StickerSpec>,
    userPresets: List<UserStickerPreset>,
    busy: Boolean,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onApplyBuiltin: (
        BuiltinTransitPreset,
        TUnionCornerOverride,
        replaceExisting: Boolean,
    ) -> Unit,
    onApplyUserPreset: (UserStickerPreset, replaceExisting: Boolean) -> Unit,
    onRequestSaveCurrent: () -> Unit,
    onImportPresetZip: () -> Unit,
    onExportUserPreset: (UserStickerPreset) -> Unit,
    onExportCurrentStickers: () -> Unit,
    onRequestRenameUserPreset: (UserStickerPreset) -> Unit,
    onRequestDeleteUserPreset: (UserStickerPreset) -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf<TransitRegion?>(null) }
    var cornerOverride by remember { mutableStateOf(TUnionCornerOverride.DEFAULT) }
    var replaceExisting by remember { mutableStateOf(true) }

    val appearance = LocalAppAppearanceState.current
    val isCoui = LocalResolvedUiStyle.current == ResolvedUiStyle.COUI
    val motionBlurEnabled = if (isCoui) Build.VERSION.SDK_INT >= Build.VERSION_CODES.S else appearance.miuixBlurEnabled

    val tabTransitionBlur = remember { Animatable(0f) }
    var lastAnimatedTab by remember { mutableIntStateOf(activeTab) }
    LaunchedEffect(activeTab, motionBlurEnabled) {
        if (activeTab != lastAnimatedTab) {
            lastAnimatedTab = activeTab
            if (motionBlurEnabled) {
                tabTransitionBlur.snapTo(2.5f)
                tabTransitionBlur.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                )
            } else {
                tabTransitionBlur.snapTo(0f)
            }
        }
    }

    LaunchedEffect(show, initialTab) {
        if (show) {
            val target = initialTab.coerceIn(0, 1)
            activeTab = target
            lastAnimatedTab = target
        }
    }

    val filteredBuiltin = remember(selectedRegion, searchQuery) {
        BuiltinTransitPresets.byRegion(selectedRegion).filter { it.matchesQuery(searchQuery) }
    }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    // Fixed consistent body height across both tabs so switching between "全国交通联合" and "我的预设"
    // never drops/raises the entire bottom sheet or shifts the segmented tab bar away from the finger.
    val sheetBodyHeight = (screenHeightDp * 0.56f).dp.coerceIn(360.dp, 540.dp)
    val cardBg = presetSheetCardColor(editorColors)
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val useSheetBoardGlass = !isCoui && appearance.miuixGlassEnabled && shaderSupported
    val sheetBoardColor = if (useSheetBoardGlass) {
        MiuixTheme.colorScheme.surface
    } else {
        Color.Transparent
    }
    val sheetTabBackdrop = if (useSheetBoardGlass) {
        // Use onDrawUnderlay (blur-only offscreen fill) instead of backgroundColor so the
        // recorded backdrop holds the sheet board tone without painting a visible rectangle
        // behind the capsule pill corners.
        rememberLayerBackdrop(
            onDrawUnderlay = { drawRect(sheetBoardColor) },
        )
    } else {
        null
    }

    PanelBottomSheet(
        show = show,
        title = "贴纸排版预设",
        scrollableContent = false,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (sheetTabBackdrop != null) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(CircleShape)
                            .layerBackdrop(sheetTabBackdrop),
                    )
                }
                EditorInlineSegmented(
                    options = listOf(
                        "全国交通联合 (${BuiltinTransitPresets.ALL.size})",
                        "我的预设 (${userPresets.size})",
                    ),
                    selectedIndex = activeTab,
                    onSelect = { activeTab = it },
                    backdropOverride = sheetTabBackdrop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AnimatedContent(
                targetState = activeTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sheetBodyHeight)
                    .clipToBounds()
                    .miuixTransitionBlur(clipToBounds = true) {
                        if (motionBlurEnabled) tabTransitionBlur.value else 0f
                    },
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    val slide = (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w -> dir * (w / 5) } +
                        fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { w -> -dir * (w / 6) } +
                                fadeOut(tween(160)),
                        )
                    slide.using(SizeTransform(clip = true))
                },
                label = "presetSheetTabTransition",
            ) { page ->
                if (page == 0) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        EditorTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "搜索省份、城市或卡名",
                            modifier = Modifier.fillMaxWidth(),
                            inDialog = true,
                        )

                        // Apply mode + T-Union corner override strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EditorText(
                                text = "应用方式",
                                style = editorColors.footnote2Style,
                                color = editorColors.onSurfaceSummary,
                            )
                            PresetTogglePill(
                                label = "替换现有",
                                selected = replaceExisting,
                                editorColors = editorColors,
                                onClick = { replaceExisting = true },
                            )
                            PresetTogglePill(
                                label = "保留叠加",
                                selected = !replaceExisting,
                                editorColors = editorColors,
                                onClick = { replaceExisting = false },
                            )
                            Spacer(Modifier.width(4.dp))
                            EditorText(
                                text = "交联位置",
                                style = editorColors.footnote2Style,
                                color = editorColors.onSurfaceSummary,
                            )
                            TUnionCornerOverride.entries.forEach { opt ->
                                PresetTogglePill(
                                    label = opt.label,
                                    selected = cornerOverride == opt,
                                    editorColors = editorColors,
                                    onClick = { cornerOverride = opt },
                                )
                            }
                        }

                        // Region filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PresetTogglePill(
                                label = "全部 (${BuiltinTransitPresets.ALL.size})",
                                selected = selectedRegion == null,
                                editorColors = editorColors,
                                onClick = { selectedRegion = null },
                            )
                            TransitRegion.entries.forEach { region ->
                                val count = remember(region) { BuiltinTransitPresets.byRegion(region).size }
                                PresetTogglePill(
                                    label = "${region.label} ($count)",
                                    selected = selectedRegion == region,
                                    editorColors = editorColors,
                                    onClick = { selectedRegion = region },
                                )
                            }
                        }

                        if (filteredBuiltin.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                EditorText(
                                    text = "未找到匹配的交通联合卡样式，可试试「通用 · 自定义城市名」",
                                    style = editorColors.footnote1Style,
                                    color = editorColors.onSurfaceSummary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                items(filteredBuiltin, key = { it.id }) { preset ->
                                    BuiltinTransitPresetRow(
                                        preset = preset,
                                        cornerOverride = cornerOverride,
                                        enabled = !busy,
                                        cardBg = cardBg,
                                        editorColors = editorColors,
                                        onClick = {
                                            onApplyBuiltin(preset, cornerOverride, replaceExisting)
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        // User custom presets toolbar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditorButton(
                                onClick = onRequestSaveCurrent,
                                primary = true,
                                enabled = !busy && currentStickers.isNotEmpty(),
                                compact = true,
                                modifier = Modifier.weight(1f),
                            ) {
                                EditorSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Add,
                                    contentDescription = null,
                                    tint = if (currentStickers.isNotEmpty()) {
                                        editorColors.onPrimary
                                    } else {
                                        editorColors.disabledOnSurface
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                EditorText(
                                    text = "保存当前贴纸",
                                    style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
                                    color = if (currentStickers.isNotEmpty()) {
                                        editorColors.onPrimary
                                    } else {
                                        editorColors.disabledOnSurface
                                    },
                                    maxLines = 1,
                                )
                            }
                            EditorButton(
                                onClick = onImportPresetZip,
                                enabled = !busy,
                                compact = true,
                                modifier = Modifier.weight(1f),
                            ) {
                                EditorSymbolIcon(
                                    symbol = MiuixIcons.Symbol.Import,
                                    contentDescription = null,
                                    tint = editorColors.onSecondaryVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                EditorText(
                                    text = "导入预设包",
                                    style = editorColors.footnote1Style.copy(fontWeight = FontWeight.Medium),
                                    color = editorColors.onSecondaryVariant,
                                    maxLines = 1,
                                )
                            }
                            if (currentStickers.isNotEmpty()) {
                                EditorButton(
                                    onClick = onExportCurrentStickers,
                                    enabled = !busy,
                                    compact = true,
                                ) {
                                    EditorSymbolIcon(
                                        symbol = MiuixIcons.Symbol.Download,
                                        contentDescription = "导出当前贴纸预设",
                                        tint = editorColors.onSecondaryVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        if (userPresets.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EditorText(
                                    text = "应用方式",
                                    style = editorColors.footnote2Style,
                                    color = editorColors.onSurfaceSummary,
                                )
                                PresetTogglePill(
                                    label = "替换现有",
                                    selected = replaceExisting,
                                    editorColors = editorColors,
                                    onClick = { replaceExisting = true },
                                )
                                PresetTogglePill(
                                    label = "保留叠加",
                                    selected = !replaceExisting,
                                    editorColors = editorColors,
                                    onClick = { replaceExisting = false },
                                )
                            }
                        }

                        if (userPresets.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                        .adaptiveShapeBackground(cardBg, 14.dp)
                                        .padding(horizontal = 20.dp, vertical = 28.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        EditorText(
                                            text = "还没有自定义贴纸预设",
                                            style = editorColors.body1Style.copy(fontWeight = FontWeight.Medium),
                                            color = editorColors.onSurface,
                                        )
                                        EditorText(
                                            text = "调整好卡面贴纸后点击「保存当前贴纸」即可一键复用，也支持将预设导出为 .zip 分享或从文件导入。",
                                            style = editorColors.footnote1Style,
                                            color = editorColors.onSurfaceSummary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                items(userPresets, key = { it.id }) { preset ->
                                    UserStickerPresetRow(
                                        preset = preset,
                                        enabled = !busy,
                                        cardBg = cardBg,
                                        editorColors = editorColors,
                                        onApply = { onApplyUserPreset(preset, replaceExisting) },
                                        onExport = { onExportUserPreset(preset) },
                                        onRename = { onRequestRenameUserPreset(preset) },
                                        onDelete = { onRequestDeleteUserPreset(preset) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTogglePill(
    label: String,
    selected: Boolean,
    editorColors: EditorColors,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .adaptiveShapeClip(9.dp)
            .background(if (selected) editorColors.primaryContainer else editorColors.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        EditorText(
            text = label,
            style = editorColors.footnote2Style.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) editorColors.onPrimaryContainer else editorColors.onSurfaceSummary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun BuiltinTransitPresetRow(
    preset: BuiltinTransitPreset,
    cornerOverride: TUnionCornerOverride,
    enabled: Boolean,
    cardBg: Color,
    editorColors: EditorColors,
    onClick: () -> Unit,
) {
    val resolvedCorner = preset.resolveTUnionCorner(cornerOverride)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveShapeClip(14.dp)
            .background(cardBg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BuiltinTransitMiniPreview(
            preset = preset,
            corner = resolvedCorner,
            editorColors = editorColors,
            modifier = Modifier
                .width(96.dp)
                .aspectRatio(1.615f),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EditorText(
                    text = preset.title,
                    style = editorColors.body1Style.copy(fontWeight = FontWeight.SemiBold),
                    color = editorColors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .adaptiveShapeBackground(editorColors.primaryContainer, 6.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    EditorText(
                        text = resolvedCorner.label,
                        style = editorColors.footnote2Style,
                        color = editorColors.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            EditorText(
                text = preset.subtitle,
                style = editorColors.footnote2Style,
                color = editorColors.onSurfaceSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Live mini card-face layout preview rendering the ACTUAL bundled official PNG logos
 * (regional brand + optional secondary brand + unified white-bordered China T-Union badge).
 */
@Composable
private fun BuiltinTransitMiniPreview(
    preset: BuiltinTransitPreset,
    corner: TUnionCorner,
    editorColors: EditorColors,
    modifier: Modifier = Modifier,
) {
    val brandBmp = rememberTransitAssetBitmap(preset.brandAsset)
    val secondaryBmp = rememberTransitAssetBitmap(preset.secondaryBrandAsset)
    val tUnionBmp = rememberTransitAssetBitmap(TUnionBadgeStyle.BORDERED.assetFile)

    val usesDarkBackdrop = preset.brandAsset?.contains("white") == true || preset.brandAsset == null
    val bgTop = if (usesDarkBackdrop) Color(0xFF2B3444) else Color(0xFF8C97A8)
    val bgBot = if (usesDarkBackdrop) Color(0xFF1B212C) else Color(0xFF6B7688)

    BoxWithConstraints(
        modifier = modifier
            .adaptiveShapeClip(9.dp)
            .background(Brush.linearGradient(listOf(bgTop, bgBot)))
            .border(0.75.dp, editorColors.outline.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
    ) {
        val cardW = maxWidth
        val cardH = maxHeight
        val padX = cardW * 0.055f
        val padY = cardH * 0.085f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = Color.White.copy(alpha = 0.10f)
            drawLine(grid, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1f)
            drawLine(grid, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1f)
        }

        if (brandBmp != null) {
            val logoBoxW = cardW * preset.brandMaxW.coerceAtMost(0.56f)
            val logoBoxH = cardH * preset.brandMaxH.coerceAtMost(0.38f)
            Image(
                bitmap = brandBmp,
                contentDescription = preset.brandLabel,
                contentScale = ContentScale.Fit,
                alignment = Alignment.TopStart,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = padX, top = padY)
                    .size(width = logoBoxW, height = logoBoxH),
            )
        }

        if (!preset.companionText.isNullOrBlank()) {
            val startOffset = if (brandBmp != null) {
                padX + cardW * (preset.brandMaxW.coerceAtMost(0.24f) + 0.02f)
            } else {
                padX
            }
            EditorText(
                text = preset.companionText,
                style = editorColors.footnote2Style.copy(
                    fontSize = 6.5.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = startOffset, y = padY + cardH * 0.04f),
            )
        }

        if (secondaryBmp != null) {
            Image(
                bitmap = secondaryBmp,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = padX, bottom = padY)
                    .size(width = cardW * 0.36f, height = cardH * 0.24f),
            )
        }

        if (tUnionBmp != null) {
            val badgeAlign = when (corner) {
                TUnionCorner.TOP_RIGHT -> Alignment.TopEnd
                TUnionCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
                TUnionCorner.TOP_LEFT -> Alignment.TopStart
                TUnionCorner.BOTTOM_LEFT -> Alignment.BottomStart
            }
            val badgePad = when (corner) {
                TUnionCorner.TOP_RIGHT -> PaddingValues(end = padX, top = padY)
                TUnionCorner.BOTTOM_RIGHT -> PaddingValues(end = padX, bottom = padY)
                TUnionCorner.TOP_LEFT -> PaddingValues(start = padX, top = padY)
                TUnionCorner.BOTTOM_LEFT -> PaddingValues(start = padX, bottom = padY)
            }
            Image(
                bitmap = tUnionBmp,
                contentDescription = "交通联合",
                contentScale = ContentScale.Fit,
                alignment = badgeAlign,
                modifier = Modifier
                    .align(badgeAlign)
                    .padding(badgePad)
                    .size(width = cardW * 0.26f, height = cardH * 0.25f),
            )
        }
    }
}

@Composable
private fun UserStickerPresetRow(
    preset: UserStickerPreset,
    enabled: Boolean,
    cardBg: Color,
    editorColors: EditorColors,
    onApply: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveShapeClip(14.dp)
            .background(cardBg)
            .clickable(enabled = enabled, onClick = onApply)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        UserPresetMiniPreview(
            presetId = preset.id,
            stickers = preset.stickers,
            editorColors = editorColors,
            modifier = Modifier
                .width(86.dp)
                .aspectRatio(1.615f),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EditorText(
                text = preset.name,
                style = editorColors.body1Style.copy(fontWeight = FontWeight.SemiBold),
                color = editorColors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val summary = buildString {
                append("${preset.stickers.size} 个贴纸")
                if (preset.note.isNotBlank()) {
                    append(" · ")
                    append(preset.note)
                }
            }
            EditorText(
                text = summary,
                style = editorColors.footnote2Style,
                color = editorColors.onSurfaceSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        EditorIconButton(
            onClick = onExport,
            enabled = enabled,
            modifier = Modifier.size(32.dp),
        ) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Download,
                contentDescription = "导出预设",
                tint = editorColors.primary,
                modifier = Modifier.size(17.dp),
            )
        }
        EditorIconButton(
            onClick = onRename,
            enabled = enabled,
            modifier = Modifier.size(32.dp),
        ) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Edit,
                contentDescription = "重命名预设",
                tint = editorColors.onSurfaceActions,
                modifier = Modifier.size(17.dp),
            )
        }
        EditorIconButton(
            onClick = onDelete,
            enabled = enabled,
            modifier = Modifier.size(32.dp),
        ) {
            EditorSymbolIcon(
                symbol = MiuixIcons.Symbol.Delete,
                contentDescription = "删除预设",
                tint = editorColors.error,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** Renders the real stickers of a user-saved preset at 1:1 card aspect ratio via [FaceRenderer]. */
@Composable
private fun UserPresetMiniPreview(
    presetId: String,
    stickers: List<StickerSpec>,
    editorColors: EditorColors,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val signature = remember(presetId, stickers) {
        buildString {
            append(presetId)
            append('|')
            stickers.forEach { s ->
                append(s.id).append(',').append(s.kind).append(',').append(s.imagePath)
                    .append(',').append(s.text).append(',').append(s.cx).append(',').append(s.cy)
                    .append(',').append(s.w).append(',').append(s.rot).append(',').append(s.color)
                    .append(',').append(s.glow).append(',').append(s.glowColor).append(',').append(s.glowRadius)
                    .append(',').append(s.stroke).append(',').append(s.strokeColor).append(',').append(s.strokeWidth)
                    .append(';')
            }
        }
    }
    val thumb by produceState<ImageBitmap?>(initialValue = null, key1 = signature) {
        value = if (stickers.isEmpty()) null else UserPresetThumbCache.render(ctx, signature, stickers)
    }

    val bgTop = Color(0xFF4B5566)
    val bgBot = Color(0xFF2D3542)
    Box(
        modifier = modifier
            .adaptiveShapeClip(8.dp)
            .background(Brush.linearGradient(listOf(bgTop, bgBot)))
            .border(0.75.dp, editorColors.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = Color.White.copy(alpha = 0.10f)
            drawLine(grid, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1f)
            drawLine(grid, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1f)
        }
        if (thumb != null) {
            Image(
                bitmap = thumb!!,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Dialog to name and save the current card's stickers as a reusable preset. */
@Composable
fun SaveStickerPresetDialog(
    show: Boolean,
    defaultName: String,
    stickerCount: Int,
    editorColors: EditorColors,
    onDismiss: () -> Unit,
    onConfirm: (name: String, note: String) -> Unit,
) {
    var name by remember { mutableStateOf(defaultName) }
    var note by remember { mutableStateOf("") }
    LaunchedEffect(show, defaultName) {
        if (show) {
            name = defaultName
            note = ""
        }
    }
    PanelDialog(
        show = show,
        title = "保存贴纸排版预设",
        summary = "将当前 $stickerCount 个贴纸及其位置、大小、样式保存为预设（不包含底图）。",
        onDismissRequest = onDismiss,
        actions = listOf(
            listOf(
                PanelAction(text = "取消", onClick = onDismiss),
                PanelAction(
                    text = "保存预设",
                    primary = true,
                    enabled = name.trim().isNotEmpty(),
                    onClick = { onConfirm(name.trim(), note.trim()) },
                ),
            ),
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EditorTextField(
                value = name,
                onValueChange = { name = it },
                label = "预设名称",
                modifier = Modifier.fillMaxWidth(),
                inDialog = true,
            )
            EditorTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注（可选）",
                modifier = Modifier.fillMaxWidth(),
                inDialog = true,
            )
        }
    }
}

/** Dialog to rename an existing user sticker preset. */
@Composable
fun RenameStickerPresetDialog(
    show: Boolean,
    preset: UserStickerPreset?,
    onDismiss: () -> Unit,
    onConfirm: (newName: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    LaunchedEffect(show, preset?.id) {
        if (show && preset != null) {
            name = preset.name
        }
    }
    PanelDialog(
        show = show,
        title = "重命名贴纸预设",
        onDismissRequest = onDismiss,
        actions = listOf(
            listOf(
                PanelAction(text = "取消", onClick = onDismiss),
                PanelAction(
                    text = "确定",
                    primary = true,
                    enabled = name.trim().isNotEmpty(),
                    onClick = { onConfirm(name.trim()) },
                ),
            ),
        ),
    ) {
        EditorTextField(
            value = name,
            onValueChange = { name = it },
            label = "预设名称",
            modifier = Modifier.fillMaxWidth(),
            inDialog = true,
        )
    }
}
