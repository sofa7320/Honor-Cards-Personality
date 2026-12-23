package io.github.ohmynfccard.ui.editor

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import io.github.ohmynfccard.data.StickerPresetStore
import io.github.ohmynfccard.ui.components.EditorColors
import io.github.ohmynfccard.ui.components.PanelAction
import io.github.ohmynfccard.ui.components.PanelBottomSheet
import io.github.ohmynfccard.ui.components.PanelDialog
import io.github.ohmynfccard.ui.components.RenameStickerPresetDialog
import io.github.ohmynfccard.ui.components.SaveStickerPresetDialog
import io.github.ohmynfccard.ui.components.StickerPresetBottomSheet
import io.github.ohmynfccard.ui.coui.CouiSettingsArrowRow
import io.github.ohmynfccard.ui.theme.LocalResolvedUiStyle
import io.github.ohmynfccard.ui.theme.ResolvedUiStyle
import com.itos.coui.layout.Divider as CouiDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.preference.ArrowPreference

/**
 * Hosts every editor dialog and bottom sheet (exit/restore confirmations, add-text, font/color/
 * layer sheets, rename + sticker-preset CRUD). Preserves the retained target objects used during
 * close animations, and delegates all IO to [EditorActions].
 */
@Composable
internal fun EditorOverlaysHost(
    ctx: Context,
    target: EditorTarget,
    state: EditorSessionState,
    overlays: EditorOverlayState,
    presets: EditorPresetState,
    actions: EditorActions,
    editorColors: EditorColors,
) {
    with(actions) {
        with(state) {
            with(overlays) {
                with(presets) {
                    LaunchedEffect(showStickerPresets) {
                        if (showStickerPresets) {
                            userStickerPresets = withContext(Dispatchers.IO) {
                                StickerPresetStore.listUserPresets(ctx)
                            }
                        }
                    }

                    AddTextDialog(
                        show = showAddText,
                        editorColors = editorColors,
                        onDismiss = { showAddText = false },
                        onConfirm = { text, color -> addTextSticker(text, color) },
                    )

                    PanelDialog(
                        show = showExitDialog,
                        title = "您的修改尚未保存，确定离开吗？",
                        summary = "可以保存后离开，也可以放弃本次修改。",
                        onDismissRequest = { showExitDialog = false },
                        actions = listOf(
                            listOf(
                                PanelAction(
                                    text = if (saving) "保存中..." else "保存并离开",
                                    onClick = { save(thenExit = true) },
                                    enabled = !saving,
                                    primary = true,
                                ),
                            ),
                            listOf(
                                PanelAction(
                                    text = "不保存并离开",
                                    onClick = { discardAndExit() },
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
                        summary = "将删除本卡的自定义卡面与元素设置，钱包将恢复钱包原始卡面",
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
                                        restoreOriginalFace()
                                    },
                                ),
                            ),
                        ),
                    )

                    PanelDialog(
                        show = showExportZipDialog,
                        title = "导出卡面配置",
                        summary = "包含底图、贴纸与字体资源，可二次编辑",
                        onDismissRequest = { dismissExportZipDialog() },
                        actions = listOf(
                            listOf(
                                PanelAction(
                                    text = "取消",
                                    onClick = { dismissExportZipDialog() },
                                ),
                            ),
                        ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                                CouiSettingsArrowRow(
                                    title = "保存配置",
                                    enabled = !exportZipRunning,
                                    isFirst = true,
                                    isMultiItem = true,
                                    onClick = { saveCardZip() },
                                )
                                CouiDivider()
                                CouiSettingsArrowRow(
                                    title = "分享配置",
                                    enabled = !exportZipRunning,
                                    isLast = true,
                                    isMultiItem = true,
                                    onClick = { shareCardZip() },
                                )
                            } else {
                                ArrowPreference(
                                    title = "保存配置",
                                    enabled = !exportZipRunning,
                                    onClick = { saveCardZip() },
                                )
                                ArrowPreference(
                                    title = "分享配置",
                                    enabled = !exportZipRunning,
                                    onClick = { shareCardZip() },
                                )
                            }
                        }
                    }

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
                            if (req != null) applyStickerColor(req, color)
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
                            if (id != null) renameSticker(id, newName)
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
                            savePreset(name, note)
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
                            if (targetPreset != null) renameUserPreset(targetPreset, newName)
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
                                        if (targetPreset != null) deleteUserPreset(targetPreset)
                                    },
                                ),
                            ),
                        ),
                    )
                }
            }
        }
    }
}
