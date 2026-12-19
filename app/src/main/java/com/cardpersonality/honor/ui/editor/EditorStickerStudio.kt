package com.cardpersonality.honor.ui.editor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.FaceGeometry
import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerSpec
import com.cardpersonality.honor.ui.components.EditorArrowRow
import com.cardpersonality.honor.ui.components.EditorButton
import com.cardpersonality.honor.ui.components.EditorColors
import com.cardpersonality.honor.ui.components.EditorDivider
import com.cardpersonality.honor.ui.components.EditorGroupCard
import com.cardpersonality.honor.ui.components.EditorSwitchRow
import com.cardpersonality.honor.ui.components.EditorText
import com.cardpersonality.honor.ui.components.EditorTextField
import com.cardpersonality.honor.ui.util.Haptics
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun StickerStudioPanel(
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
                                text = if (spec.italic) "斜体 开" else "斜体",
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
                                text = if (spec.underline) "下划线 开" else "下划线",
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
internal fun StickerTransformCard(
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

private const val ROTATION_SNAP_DEGREES = 11f
private const val ROTATION_RELEASE_SNAP_DEGREES = 15f
