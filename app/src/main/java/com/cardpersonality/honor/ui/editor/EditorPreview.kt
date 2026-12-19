package com.cardpersonality.honor.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.ui.components.CardFacePreview
import com.cardpersonality.honor.ui.components.EditorButton
import com.cardpersonality.honor.ui.components.EditorColors
import com.cardpersonality.honor.ui.components.EditorSymbolIcon
import com.cardpersonality.honor.ui.components.EditorText
import com.cardpersonality.honor.ui.components.adaptiveShapeBackground
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Photos

@Composable
internal fun PreviewWithSelection(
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

/**
 * Pinned card preview at the top of the editor, including the "fetching wallet face" /
 * "image unavailable" overlays and the use-current-face shortcut.
 */
@Composable
internal fun EditorPreviewHeader(
    previewImage: ImageBitmap?,
    target: EditorTarget,
    state: EditorSessionState,
    actions: EditorActions,
    editorColors: EditorColors,
    innerPadding: PaddingValues,
) {
    with(actions) {
        with(state) {
            val imageMissing = cfg.imagePath != null && previewImage == null
            val hasCurrentFace = originalFacePath != null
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
        }
    }
}
