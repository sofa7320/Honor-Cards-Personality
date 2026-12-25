package io.github.ohmynfccard.ui.editor

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.ohmynfccard.FaceImageLoader
import io.github.ohmynfccard.data.StickerKind
import io.github.ohmynfccard.data.StickerSpec
import io.github.ohmynfccard.ui.components.EditorColors
import io.github.ohmynfccard.ui.components.EditorIconButton
import io.github.ohmynfccard.ui.components.EditorSlider
import io.github.ohmynfccard.ui.components.EditorSwitch
import io.github.ohmynfccard.ui.components.EditorSymbolIcon
import io.github.ohmynfccard.ui.components.EditorText
import io.github.ohmynfccard.ui.components.EditorTextField
import io.github.ohmynfccard.ui.components.PanelAction
import io.github.ohmynfccard.ui.components.PanelDialog
import io.github.ohmynfccard.ui.components.adaptiveShapeClip
import io.github.ohmynfccard.ui.theme.LocalResolvedUiStyle
import io.github.ohmynfccard.ui.theme.ResolvedUiStyle
import io.github.ohmynfccard.ui.util.Haptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ColorSwatchRow(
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
internal fun FontOptionRow(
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

/**
 * Vertical sticker list with drag-handle reordering.
 *
 * While a row is dragged, the dragged row follows the finger and the rows in between shift by
 * one slot to preview the target gap; the move is committed once on drop.
 */
@Composable
internal fun ReorderableStickerList(
    stickers: List<StickerSpec>,
    modifier: Modifier = Modifier,
    onMove: (from: Int, to: Int) -> Unit,
    row: @Composable (
        index: Int,
        spec: StickerSpec,
        dragging: Boolean,
        dragHandleModifier: Modifier,
    ) -> Unit,
) {
    val ctx = LocalContext.current
    val currentStickers by rememberUpdatedState(stickers)
    val currentOnMove by rememberUpdatedState(onMove)
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(0f) }

    val lastIndex = stickers.lastIndex
    val dragIndex = draggingId?.let { id -> stickers.indexOfFirst { it.id == id } } ?: -1
    val clampedOffset = if (dragIndex >= 0 && rowHeight > 0f) {
        dragOffset.coerceIn(-dragIndex * rowHeight, (lastIndex - dragIndex) * rowHeight)
    } else {
        dragOffset
    }
    val targetIndex = if (dragIndex >= 0 && rowHeight > 0f) {
        (dragIndex + (clampedOffset / rowHeight).roundToInt()).coerceIn(0, lastIndex)
    } else {
        dragIndex
    }

    LaunchedEffect(targetIndex, dragIndex) {
        if (dragIndex >= 0 && targetIndex != dragIndex) Haptics.tick(ctx)
    }

    Column(modifier) {
        stickers.forEachIndexed { index, spec ->
            key(spec.id) {
                val isDragging = index == dragIndex
                val shift = when {
                    dragIndex < 0 || isDragging || rowHeight <= 0f -> 0f
                    targetIndex > dragIndex && index in (dragIndex + 1)..targetIndex -> -rowHeight
                    targetIndex < dragIndex && index in targetIndex until dragIndex -> rowHeight
                    else -> 0f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) clampedOffset else shift
                        }
                        .onSizeChanged { size ->
                            if (size.height > 0) rowHeight = size.height.toFloat()
                        },
                ) {
                    val dragHandleModifier = Modifier.pointerInput(spec.id, index) {
                        detectDragGestures(
                            onDragStart = {
                                draggingId = spec.id
                                dragOffset = 0f
                                Haptics.tick(ctx)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val idx = currentStickers.indexOfFirst { it.id == spec.id }
                                val height = rowHeight
                                dragOffset = if (idx >= 0 && height > 0f) {
                                    (dragOffset + dragAmount.y).coerceIn(
                                        -idx * height,
                                        (currentStickers.lastIndex - idx) * height,
                                    )
                                } else {
                                    dragOffset + dragAmount.y
                                }
                            },
                            onDragEnd = {
                                val from = currentStickers.indexOfFirst { it.id == spec.id }
                                val height = rowHeight
                                val to = if (from >= 0 && height > 0f) {
                                    (from + (dragOffset / height).roundToInt())
                                        .coerceIn(0, currentStickers.lastIndex)
                                } else {
                                    from
                                }
                                draggingId = null
                                dragOffset = 0f
                                if (from >= 0 && to != from) currentOnMove(from, to)
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffset = 0f
                            },
                        )
                    }
                    row(index, spec, isDragging, dragHandleModifier)
                }
            }
        }
    }
}

@Composable
private fun DragSortDots(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val radius = 1.5.dp.toPx()
        val columns = listOf(size.width * 0.28f, size.width * 0.72f)
        val rows = listOf(size.height * 0.18f, size.height * 0.5f, size.height * 0.82f)
        for (x in columns) {
            for (y in rows) {
                drawCircle(color = tint, radius = radius, center = Offset(x, y))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StickerRow(
    spec: StickerSpec,
    selected: Boolean,
    dragging: Boolean,
    editorColors: EditorColors,
    dragHandleModifier: Modifier,
    onClick: () -> Unit,
    onLongPressName: () -> Unit,
    onToggleVisible: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    dragging -> editorColors.cardSurface
                    selected -> editorColors.tertiaryContainer
                    else -> Color.Transparent
                },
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
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .semantics { contentDescription = "拖动排序" }
                .then(dragHandleModifier),
            contentAlignment = Alignment.Center,
        ) {
            DragSortDots(
                tint = if (dragging) editorColors.primary else editorColors.onSurfaceSummary,
                modifier = Modifier.size(width = 14.dp, height = 18.dp),
            )
        }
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

@Composable
internal fun StickerThumbnail(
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
internal fun LabeledSlider(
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
