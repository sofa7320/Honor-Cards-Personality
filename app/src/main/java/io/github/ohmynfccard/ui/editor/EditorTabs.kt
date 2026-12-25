package io.github.ohmynfccard.ui.editor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.FaceGeometry
import io.github.ohmynfccard.data.CardFaceConfig
import io.github.ohmynfccard.data.FaceRepository
import io.github.ohmynfccard.ui.components.EditorArrowRow
import io.github.ohmynfccard.ui.components.EditorButton
import io.github.ohmynfccard.ui.components.EditorColors
import io.github.ohmynfccard.ui.components.EditorDivider
import io.github.ohmynfccard.ui.components.EditorGroupCard
import io.github.ohmynfccard.ui.components.EditorInlineSegmented
import io.github.ohmynfccard.ui.components.EditorSectionTitle
import io.github.ohmynfccard.ui.components.EditorSwitchRow
import io.github.ohmynfccard.ui.components.EditorSymbolIcon
import io.github.ohmynfccard.ui.components.EditorText
import io.github.ohmynfccard.ui.AppElements
import io.github.ohmynfccard.ui.WalletPackages
import io.github.ohmynfccard.ui.components.adaptiveShapeClip
import io.github.ohmynfccard.ui.theme.LocalResolvedUiStyle
import io.github.ohmynfccard.ui.theme.ResolvedUiStyle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Image as ImageIcon
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Share
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun BackgroundStudioTab(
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
internal fun StickersTab(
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
                    text = "添加后可直接点击预览上的贴纸或下方图层，进入专属属性面板精调样式",
                    style = editorColors.footnote1Style,
                    color = editorColors.onSurfaceSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        EditorSectionTitle("图层列表（点击条目进入属性编辑，靠上为顶层）")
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
internal fun OutputAndBackupTab(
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
            valueText = "${exportScale}x ($outW × $outH)",
            value = exportScale.toFloat(),
            defaultValue = 4f,
            valueRange = 1f..10f,
            keyPoints = listOf(1f, 2f, 3f, 4f, 5f, 6f, 8f, 10f),
            showKeyPoints = false,
            unit = "x",
            editorColors = editorColors,
            onValueChange = { onExportScaleChange(it.roundToInt()) },
        )
        if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) EditorDivider(16.dp)
        EditorArrowRow(
            title = "导出卡面配置",
            summary = if (exportZipRunning) {
                "正在打包配置与资源..."
            } else {
                "包含底图、贴纸与字体资源，可二次编辑"
            },
            startIcon = {
                EditorSymbolIcon(
                    symbol = MiuixIcons.Symbol.Share,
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
        if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) EditorDivider(16.dp)
        EditorArrowRow(
            title = "导出卡面图片",
            summary = if (exportPngRunning) {
                "正在渲染图片..."
            } else {
                "渲染 PNG 格式卡面图片并保存到相册"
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
        if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) EditorDivider(16.dp)
        EditorArrowRow(
            title = "导入卡面配置",
            summary = if (importZipRunning) {
                "正在读取卡面配置..."
            } else {
                "从导出的卡面配置中恢复\n（注：此操作将会覆盖当前卡片）"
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
                summary = "将删除本卡的自定义卡面与元素设置，钱包将恢复钱包原始卡面",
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
internal fun AppElementsTab(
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
        text = "元素组件由${walletNames}自行绘制在卡片上方，隐藏操作在模块支持后生效",
        style = editorColors.footnote1Style,
        color = editorColors.onSurfaceSummary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    )
}
