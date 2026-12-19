package com.cardpersonality.honor.ui.editor

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerSpec
import com.cardpersonality.honor.ui.components.EditorButton
import com.cardpersonality.honor.ui.components.EditorColorPicker
import com.cardpersonality.honor.ui.components.EditorColors
import com.cardpersonality.honor.ui.components.EditorDivider
import com.cardpersonality.honor.ui.components.EditorSymbolIcon
import com.cardpersonality.honor.ui.components.EditorText
import com.cardpersonality.honor.ui.components.EditorTextField
import com.cardpersonality.honor.ui.components.PanelAction
import com.cardpersonality.honor.ui.components.PanelBottomSheet
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.cardpersonality.honor.ui.util.EditorPrefs
import com.cardpersonality.honor.ui.util.Haptics
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import kotlin.math.max

@Composable
internal fun LayersBottomSheet(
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

@Composable
internal fun FontPickerBottomSheetBody(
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
                    text = if (fontImporting) "正在导入..." else "导入 .ttf / .otf 格式的字体文件",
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ColorPickerBottomSheet(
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
                    text = "点空位存入，长按清除",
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
internal fun RenameStickerDialog(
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
internal fun AddTextDialog(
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
