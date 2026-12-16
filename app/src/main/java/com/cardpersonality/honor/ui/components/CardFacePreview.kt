package com.cardpersonality.honor.ui.components

import android.os.Build
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.FaceGeometry
import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerSpec
import com.cardpersonality.honor.ui.util.Haptics
import com.cardpersonality.honor.ui.util.rememberFaceImageBitmap
import com.cardpersonality.honor.ui.util.rememberStickerBitmaps
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Wallet-accurate card-face preview.
 *
 * Geometry (cover-fit + zoom + pan), text sizes and image-sticker sizes use [FaceGeometry], the
 * exact same math as [com.cardpersonality.honor.FaceRenderer], so the bitmap served to the wallet
 * matches what the user sees here. The 12dp rounded clip is preview-only (the wallet clips too).
 */
@Composable
fun CardFacePreview(
    cfg: CardFaceConfig,
    /** Optional live state: gestures update this without recomposing the whole editor. */
    cfgState: androidx.compose.runtime.MutableState<CardFaceConfig>? = null,
    modifier: Modifier = Modifier,
    selectedStickerIdState: State<String?> = rememberUpdatedState(null),
    interactive: Boolean = true,
    walletPackage: String? = null,
    cornerRadius: Dp? = null,
    /**
     * Wallet's current (unmodified) face snapshot shown as a dimmed backdrop while the user has
     * not picked a custom image yet. Purely visual; never part of the exported bitmap.
     */
    backgroundImagePath: String? = null,
    /** Auto-snap dragged stickers / the source image to canvas edges and center lines. */
    snapEnabled: Boolean = false,
    shadowElevation: Dp = 6.dp,
    borderColor: Color? = null,
    accentColor: Color? = null,
    onCfgChange: (CardFaceConfig) -> Unit = {},
    onStickerSelected: (String?) -> Unit = {},
) {
    // Round 29: composition reads the parent cfg only; gesture updates live in cfgState and are
    // consumed in the draw phase (Canvas/SelectionOverlay), so dragging never recomposes this.
    val viewCfg = cfg
    val faceSpec = FaceGeometry.specFor(walletPackage)
    val radius: Dp = cornerRadius ?: faceSpec.cornerRadiusDp.dp
    val image = rememberFaceImageBitmap(viewCfg.imagePath, 1280)
    val backgroundImage = rememberFaceImageBitmap(backgroundImagePath, 1280)
    val stickerBitmaps = rememberStickerBitmaps(viewCfg.stickers)
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current
    val resolvedBorderColor = borderColor ?: Color(0x59888888)
    val resolvedAccentColor = accentColor ?: Color(0xFF3482FF)
    val hapticContext = LocalContext.current

    var sizePx by remember { mutableStateOf(IntSize.Zero) }

    // Guide lines currently shown while a snap is active (canvas-normalized coordinates).
    var guideX by remember { mutableStateOf<Float?>(null) }
    var guideY by remember { mutableStateOf<Float?>(null) }
    // Haptic is fired once per newly activated snap anchor (not continuously).
    var activeHapticAnchor by remember { mutableStateOf<String?>(null) }
    // Rotation gesture state: accumulate until the finger clearly rotates (anti-mistouch), then
    // snap to multiples of 90° with a single haptic tick per adhered angle.
    var rotationAccum by remember { mutableStateOf(0f) }
    // Round 30: when a sticker is being dragged, the rest of the scene is cached into a bitmap so
    // each frame costs one drawImage + one sticker instead of the whole composition.
    var draggingStickerId by remember { mutableStateOf<String?>(null) }
    val staticScene = remember { mutableStateOf<ImageBitmap?>(null) }
    val staticSceneKey = remember { mutableStateOf("") }
    var rotationUnlocked by remember { mutableStateOf(false) }
    var activeRotationAnchor by remember { mutableStateOf<String?>(null) }
    val latestSnap by rememberUpdatedState(snapEnabled)

    val latestCfg by rememberUpdatedState(viewCfg)
    val latestOnChange by rememberUpdatedState(onCfgChange)
    val latestOnSelect by rememberUpdatedState(onStickerSelected)

    /**
     * Round 27B: while a gesture is active, only the preview's own live state is updated; the
     * editor's cfg is committed once on release. This keeps drag frames from recomposing the whole
     * editor (tabs/dialogs) and removes the p50≈31ms jank.
     */
    fun applyLiveCfg(updated: CardFaceConfig) {
        val state = cfgState
        if (state != null) state.value = updated else latestOnChange(updated)
    }

    fun commitLiveCfg() {
        val state = cfgState
        if (state != null) latestOnChange(state.value)
    }

    // Round 27B: geometry-only changes (cx/cy/rot) must not re-measure stickers every frame.
    val measureKey = viewCfg.stickers.joinToString("|") { spec ->
        listOf(
            spec.id, spec.kind, spec.text, spec.sizeDp, spec.w, spec.fontFamily,
            spec.fontWeight, spec.italic, spec.underline, spec.customFontPath,
            // Round 32: every field that affects text rendering must invalidate the cache.
            spec.color, spec.alpha, spec.stroke, spec.strokeWidth, spec.strokeColor,
            spec.glow, spec.glowColor, spec.glowRadius, spec.visible,
        ).joinToString(",")
    }
    val stickerBoxes: Map<String, Rect> = remember(
        viewCfg.stickers, sizePx, stickerBitmaps, density.density, density.fontScale, faceSpec,
    ) {
        if (sizePx.width <= 0) {
            emptyMap()
        } else {
            buildStickerBoxes(
                viewCfg.stickers,
                sizePx.width.toFloat(),
                sizePx.height.toFloat(),
                stickerBitmaps,
                textMeasurer,
                density.density,
                density.fontScale,
                faceSpec.designWidth,
            )
        }
    }
    val latestBoxes by rememberUpdatedState(stickerBoxes)

    // Content size (canvas px, no selection padding) per sticker, for snapping calculations.
    val stickerSizes: Map<String, Pair<Float, Float>> = remember(
        measureKey, sizePx, stickerBitmaps, density.density, density.fontScale, faceSpec,
    ) {
        if (sizePx.width <= 0) {
            emptyMap()
        } else {
            viewCfg.stickers.associate { spec ->
                spec.id to stickerContentSize(
                    spec,
                    sizePx.width.toFloat(),
                    sizePx.height.toFloat(),
                    stickerBitmaps,
                    textMeasurer,
                    density.density,
                    density.fontScale,
                    faceSpec.designWidth,
                )
            }
        }
    }
    val latestSizes by rememberUpdatedState(stickerSizes)
    // Round 30: cache text paints / glyph layout per sticker so dragging does not re-create
    // typefaces/paints or re-split text on every frame (UI-thread bottleneck).
    val previewDesignScale = if (sizePx.width > 0) {
        sizePx.width.toFloat() / faceSpec.designWidth
    } else {
        1f
    }
    val textPlans: Map<String, TextStickerPlan> = remember(
        measureKey, sizePx, faceSpec, previewDesignScale,
    ) {
        viewCfg.stickers
            .filter { it.kind != StickerKind.IMAGE && it.text.isNotBlank() }
            .associate { it.id to buildTextStickerPlan(it, previewDesignScale) }
    }
    val imageEffectPlans: Map<String, ImageStickerEffectPlan> = remember(
        measureKey, sizePx, stickerBitmaps, previewDesignScale,
    ) {
        if (sizePx.width <= 0) {
            emptyMap()
        } else {
            viewCfg.stickers
                .filter {
                    it.kind == StickerKind.IMAGE &&
                        ((it.glow && it.glowRadius > 0f) || (it.stroke && it.strokeWidth > 0f))
                }
                .mapNotNull { spec ->
                    val bmp = stickerBitmaps[spec.id] ?: return@mapNotNull null
                    if (bmp.width <= 0) return@mapNotNull null
                    val dstW = (spec.w.coerceIn(0.05f, 2f) * sizePx.width).coerceAtLeast(8f).roundToInt()
                    val dstH = (dstW.toFloat() * bmp.height / bmp.width).coerceAtLeast(8f).roundToInt()
                    val rendered = com.cardpersonality.honor.FaceRenderer.renderImageStickerEffects(
                        source = bmp.asAndroidBitmap(),
                        dstW = dstW,
                        dstH = dstH,
                        spec = spec,
                        designScale = previewDesignScale,
                    ) ?: return@mapNotNull null
                    spec.id to ImageStickerEffectPlan(
                        bitmap = rendered.bitmap.asImageBitmap(),
                        baseWidthPx = dstW.toFloat(),
                        baseHeightPx = dstH.toFloat(),
                        padXPx = rendered.padX,
                        padYPx = rendered.padY,
                    )
                }
                .toMap()
        }
    }

    /** Fires the snap haptic once per newly activated anchor (not continuously). */
    fun noteAnchor(key: String?) {
        if (key == activeHapticAnchor) return
        activeHapticAnchor = key
        if (key != null) {
            Haptics.tick(hapticContext)
        }
    }

    /** After the finger lifts, finish the remaining small distance to the exact anchor. */
    fun finishSnap() {
        if (!latestSnap) return
        val W = sizePx.width.toFloat()
        val H = sizePx.height.toFloat()
        if (W <= 0f || H <= 0f) return
        val base = cfgState?.value ?: latestCfg
        val selectedId = selectedStickerIdState.value
        if (selectedId != null) {
            val idx = base.stickers.indexOfFirst { it.id == selectedId }
            if (idx < 0) return
            val spec = base.stickers[idx]
            val sizes = latestSizes[spec.id] ?: return
            val wN = sizes.first / W
            val hN = sizes.second / H
            var cx = spec.cx
            var cy = spec.cy
            listOf(wN / 2f, 0.5f, 1f - wN / 2f)
                .minByOrNull { abs(cx - it) }
                ?.takeIf { abs(cx - it) <= SNAP_RELEASE_THRESHOLD }
                ?.let { cx = it }
            listOf(hN / 2f, 0.5f, 1f - hN / 2f)
                .minByOrNull { abs(cy - it) }
                ?.takeIf { abs(cy - it) <= SNAP_RELEASE_THRESHOLD }
                ?.let { cy = it }
            if (cx != spec.cx || cy != spec.cy) {
                applyLiveCfg(
                    base.copy(
                        stickers = base.stickers.toMutableList().also {
                            it[idx] = spec.copy(cx = cx, cy = cy)
                        },
                    ),
                )
            }
        } else {
            var oX = base.offsetX
            var oY = base.offsetY
            if (abs(oX) <= SNAP_RELEASE_THRESHOLD) oX = 0f
            if (abs(oY) <= SNAP_RELEASE_THRESHOLD) oY = 0f
            if (oX != base.offsetX || oY != base.offsetY) {
                applyLiveCfg(base.copy(offsetX = oX, offsetY = oY))
            }
        }
    }

    val gestureModifier = if (interactive) {
        Modifier
            .pointerInput(image, viewCfg.stickers.size, snapEnabled) {
                detectTransformGestures(panZoomLock = false) { centroid, pan, zoom, rotation ->
                    val base = cfgState?.value ?: latestCfg
                    val canvasW = size.width.toFloat()
                    val canvasH = size.height.toFloat()
                    val selectedId = selectedStickerIdState.value
                    if (selectedId != null) {
                        val index = base.stickers.indexOfFirst { it.id == selectedId }
                        if (index >= 0) {
                            val spec = base.stickers[index]
                            // Free placement: no cx/cy clamp for stickers — the canvas clips
                            // naturally, so a very tall image at 200% can be moved so that any
                            // part of it sits anywhere (e.g. cy -3 .. +3).
                            val rawCx = spec.cx + pan.x / size.width
                            val rawCy = spec.cy + pan.y / size.height
                            var newCx = if (rawCx.isFinite()) rawCx else spec.cx
                            var newCy = if (rawCy.isFinite()) rawCy else spec.cy
                            var snapGuideX: Float? = null
                            var snapGuideY: Float? = null
                            var anchorKey: String? = null
                            if (latestSnap) {
                                val sizes = latestSizes[spec.id]
                                val wPx = sizes?.first ?: 0f
                                val hPx = sizes?.second ?: 0f
                                if (wPx > 0f && canvasW > 0f) {
                                    val wN = wPx / canvasW
                                    val candidates = listOf(
                                        (wN / 2f) to 0f,       // left edge -> canvas left edge
                                        0.5f to 0.5f,           // center -> vertical center line
                                        (1f - wN / 2f) to 1f,   // right edge -> canvas right edge
                                    )
                                    val best = candidates.minByOrNull { abs(newCx - it.first) }
                                    if (best != null && abs(newCx - best.first) <= SNAP_RELEASE_THRESHOLD) {
                                        // Round 22: show the guide while dragging but never pull the
                                        // sticker (no "一拽一拽"); the exact snap happens on release.
                                        snapGuideX = best.second
                                        anchorKey = "x:${best.second}"
                                    }
                                }
                                if (hPx > 0f && canvasH > 0f) {
                                    val hN = hPx / canvasH
                                    val candidates = listOf(
                                        (hN / 2f) to 0f,
                                        0.5f to 0.5f,
                                        (1f - hN / 2f) to 1f,
                                    )
                                    val best = candidates.minByOrNull { abs(newCy - it.first) }
                                    if (best != null && abs(newCy - best.first) <= SNAP_RELEASE_THRESHOLD) {
                                        snapGuideY = best.second
                                        anchorKey = (anchorKey ?: "") + "y:${best.second}"
                                    }
                                }
                            }
                            noteAnchor(anchorKey)
                            guideX = snapGuideX
                            guideY = snapGuideY
                            // Anti-mistouch: a rotation gesture only unlocks after a clear turn
                            // (~8–10°); once unlocked the element rotates with the fingers and
                            // sticks to 0/±90/±180/±270/±360 within ~2°.
                            rotationAccum += rotation
                            var newRot = spec.rot
                            if (!rotationUnlocked) {
                                if (abs(rotationAccum) >= ROTATION_UNLOCK_THRESHOLD) {
                                    rotationUnlocked = true
                                    Haptics.tick(hapticContext)
                                }
                            } else {
                                newRot = spec.rot + rotation
                            }
                            val nearest90 = (newRot / 90f).roundToInt() * 90f
                            if (abs(newRot - nearest90) <= ROTATION_SNAP_THRESHOLD) {
                                newRot = nearest90
                                val key = "rot:${nearest90.toInt()}"
                                if (activeRotationAnchor != key) {
                                    activeRotationAnchor = key
                                    Haptics.tick(hapticContext)
                                }
                            } else {
                                activeRotationAnchor = null
                            }
                            newRot = FaceGeometry.clampRotation(newRot)
                            val updated = if (spec.kind == StickerKind.IMAGE) {
                                spec.copy(
                                    cx = newCx,
                                    cy = newCy,
                                    w = (spec.w * zoom).coerceIn(MIN_STICKER_W, MAX_STICKER_W),
                                    rot = newRot,
                                )
                            } else {
                                spec.copy(
                                    cx = newCx,
                                    cy = newCy,
                                    sizeDp = (spec.sizeDp * zoom).coerceIn(6f, 120f),
                                    rot = newRot,
                                )
                            }
                            draggingStickerId = spec.id
                            applyLiveCfg(
                                base.copy(
                                    stickers = base.stickers.toMutableList().also { it[index] = updated },
                                ),
                            )
                        }
                    } else {
                        val source = image ?: return@detectTransformGestures
                        var updated = FaceGeometry.gestureTransform(
                            cfg = base,
                            imageWidth = source.width.toFloat(),
                            imageHeight = source.height.toFloat(),
                            canvasWidth = canvasW,
                            canvasHeight = canvasH,
                            panX = pan.x,
                            panY = pan.y,
                            zoom = zoom,
                            anchorX = centroid.x,
                            anchorY = centroid.y,
                        )
                        var snapGuideX: Float? = null
                        var snapGuideY: Float? = null
                        var anchorKey: String? = null
                        if (latestSnap) {
                            // Guide only during the drag; offsets snap on release in finishSnap().
                            if (abs(updated.offsetX) <= SNAP_RELEASE_THRESHOLD) {
                                snapGuideX = 0.5f
                                anchorKey = "imgx"
                            }
                            if (abs(updated.offsetY) <= SNAP_RELEASE_THRESHOLD) {
                                snapGuideY = 0.5f
                                anchorKey = (anchorKey ?: "") + "imgy"
                            }
                        }
                        noteAnchor(anchorKey)
                        guideX = snapGuideX
                        guideY = snapGuideY
                        applyLiveCfg(updated)
                    }
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) {
                            draggingStickerId = null
                            // Finish a rotation snap on release when close to a 90° multiple.
                            val wasRotating = rotationUnlocked
                            if (wasRotating) {
                                val selected = selectedStickerIdState.value
                                if (selected != null) {
                                    val spec = latestCfg.stickers.firstOrNull { it.id == selected }
                                    if (spec != null) {
                                        val nearest90 = (spec.rot / 90f).roundToInt() * 90f
                                        if (abs(spec.rot - nearest90) <= ROTATION_RELEASE_SNAP &&
                                            abs(spec.rot - nearest90) > 0.01f
                                        ) {
                                            applyLiveCfg(
                                                latestCfg.copy(
                                                    stickers = latestCfg.stickers.map {
                                                        if (it.id == selected) {
                                                            it.copy(
                                                                rot = FaceGeometry.clampRotation(nearest90),
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    },
                                                ),
                                            )
                                            Haptics.tick(hapticContext)
                                        }
                                    }
                                }
                            }
                            guideX = null
                            guideY = null
                            activeHapticAnchor = null
                            rotationAccum = 0f
                            rotationUnlocked = false
                            activeRotationAnchor = null
                            finishSnap()
                            commitLiveCfg()
                        }
                    }
                }
            }
            .pointerInput(viewCfg.stickers, image) {
                detectTapGestures(
                    onDoubleTap = {
                        if (selectedStickerIdState.value != null) {
                            latestOnSelect(null)
                        } else {
                            applyLiveCfg(latestCfg.copy(scale = 1f, offsetX = 0f, offsetY = 0f))
                        }
                    },
                    onTap = { position ->
                        val tapStartNanos = System.nanoTime()
                        // Hit-test in the freshest sticker-list order (index 0 = top-most layer).
                        val order = latestCfg.stickers.map { it.id }
                        val hit = hitTest(latestBoxes, latestCfg.stickers, order, position)
                        // Diagnostics for z-order hit-testing: ordered ids (index 0 = top-most),
                        // the returned hit, and the boxes containing the tap point.
                        val ordered = order.filter { latestBoxes.containsKey(it) }
                        val containing = latestBoxes.entries
                            .filter { (_, rect) -> rect.contains(position) }
                            .map { (id, rect) ->
                                "$id@[${rect.left.toInt()},${rect.top.toInt()},${rect.right.toInt()},${rect.bottom.toInt()}]"
                            }
                        Log.d(
                            "CARD_PERSONALITY_HIT",
                            "tap=(${position.x.toInt()},${position.y.toInt()}) hit=$hit " +
                                "ordered=$ordered containing=$containing",
                        )
                        if (hit != null) {
                            latestOnSelect(hit)
                        } else if (selectedStickerIdState.value != null) {
                            latestOnSelect(null)
                        }
                        Log.d(
                            "CARD_PERSONALITY_PERF",
                            "tap handled in ${(System.nanoTime() - tapStartNanos) / 1_000_000}ms hit=$hit",
                        )
                        android.view.Choreographer.getInstance().postFrameCallback {
                            Log.d(
                                "CARD_PERSONALITY_PERF",
                                "tap->nextFrame +${(System.nanoTime() - tapStartNanos) / 1_000_000}ms hit=$hit",
                            )
                        }
                    },
                )
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(faceSpec.aspect)
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = RoundedCornerShape(radius),
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.20f),
                    )
                } else {
                    Modifier
                },
            )
            .squircleClip(radius)
            .background(Color(0xFF16181D))
            .squircleBorder(
                width = 0.5.dp,
                color = resolvedBorderColor,
                cornerRadius = radius,
            )
            .onSizeChanged { sizePx = it },
    ) {
        val previewStyleKey = buildString {
            append(viewCfg.imagePath).append('|').append(backgroundImagePath).append('|')
            append(viewCfg.flipX).append(viewCfg.flipY).append('|')
            append(viewCfg.bgBlurEnabled).append(':').append(viewCfg.bgBlurRadius).append('|')
            append(measureKey).append('|').append(sizePx.width).append('x').append(sizePx.height)
            // Sticker transforms are part of the cached scene: stable during a drag, changes on commit.
            viewCfg.stickers.forEach { spec ->
                append(spec.id).append(',').append(spec.cx).append(',').append(spec.cy)
                    .append(',').append(spec.rot).append(';')
            }
        }
        val blurPx = if (viewCfg.bgBlurEnabled && viewCfg.bgBlurRadius > 0.1f && sizePx.width > 0) {
            (viewCfg.bgBlurRadius * previewDesignScale).coerceAtLeast(0f)
        } else {
            0f
        }
        val bgBlurModifier = if (blurPx >= 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blurDp = with(density) { blurPx.toDp() }
            Modifier.blur(radius = blurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else {
            Modifier
        }
        // Bottom layer: background gradient + image (isolated blur so stickers stay sharp)
        Canvas(modifier = Modifier.fillMaxSize().then(bgBlurModifier)) {
            val drawCfg = cfgState?.value ?: viewCfg
            drawPreviewBackground(
                drawCfg = drawCfg,
                image = image,
                backgroundImage = backgroundImage,
            )
        }
        // Top layer: user stickers (with drag-cached staticScene) + gestures
        Canvas(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
            // Round 29/30: live cfg is read in the draw phase; during a sticker drag a cached
            // static scene bitmap is reused and only the dragged sticker is painted live.
            val drawCfg = cfgState?.value ?: viewCfg
            val dragId = draggingStickerId
            if (dragId != null && size.width > 0f && size.height > 0f) {
                if (staticScene.value == null || staticSceneKey.value != previewStyleKey) {
                    val bmp = ImageBitmap(size.width.toInt(), size.height.toInt())
                    CanvasDrawScope().draw(
                        density = density,
                        layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
                        canvas = androidx.compose.ui.graphics.Canvas(bmp),
                        size = size,
                    ) {
                        drawPreviewStickers(
                            drawCfg = drawCfg,
                            skipStickerId = dragId,
                            stickerBitmaps = stickerBitmaps,
                            textPlans = textPlans,
                            imageEffectPlans = imageEffectPlans,
                        )
                    }
                    staticScene.value = bmp
                    staticSceneKey.value = previewStyleKey
                }
                staticScene.value?.let { cached -> drawImage(cached) }
                val active = drawCfg.stickers.firstOrNull { it.id == dragId && it.visible }
                if (active != null) {
                    when (active.kind) {
                        StickerKind.IMAGE -> drawImageSticker(active, stickerBitmaps, imageEffectPlans)
                        else -> drawTextSticker(active, textPlans[active.id])
                    }
                }
            } else {
                drawPreviewStickers(
                    drawCfg = drawCfg,
                    skipStickerId = null,
                    stickerBitmaps = stickerBitmaps,
                    textPlans = textPlans,
                    imageEffectPlans = imageEffectPlans,
                )
            }
        }        // Selection chrome + snap guides live in their own Canvas that reads the selection State,
        // so changing the selection never redraws/recomposes the card content.
        SelectionOverlay(
            boxes = stickerBoxes,
            sizes = stickerSizes,
            stickers = viewCfg.stickers,
            cfgState = cfgState,
            selectedState = selectedStickerIdState,
            guideX = guideX,
            guideY = guideY,
            color = resolvedAccentColor,
        )
    }
}

/** Draws gradient + background image (separated so Compose blur affects only the background). */
private fun DrawScope.drawPreviewBackground(
    drawCfg: CardFaceConfig,
    image: ImageBitmap?,
    backgroundImage: ImageBitmap?,
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF2B2F3A),
                Color(0xFF16181D),
                Color(0xFF0E0F12),
            ),
        ),
    )
    if (image != null) {
        val placement = FaceGeometry.placement(
            imageWidth = image.width.toFloat(),
            imageHeight = image.height.toFloat(),
            canvasWidth = size.width,
            canvasHeight = size.height,
            cfg = drawCfg,
        )
        val centerX = placement.dx + placement.destWidth / 2f
        val centerY = placement.dy + placement.destHeight / 2f
        withTransform({
            if (drawCfg.flipX || drawCfg.flipY) {
                translate(centerX, centerY)
                scale(
                    if (drawCfg.flipX) -1f else 1f,
                    if (drawCfg.flipY) -1f else 1f,
                    Offset.Zero,
                )
                translate(-centerX, -centerY)
            }
            translate(placement.dx, placement.dy)
            scale(placement.scale, placement.scale, Offset.Zero)
        }) {
            drawImage(image)
        }
    } else if (backgroundImage != null) {
        val placement = FaceGeometry.placement(
            imageWidth = backgroundImage.width.toFloat(),
            imageHeight = backgroundImage.height.toFloat(),
            canvasWidth = size.width,
            canvasHeight = size.height,
            cfg = CardFaceConfig(),
        )
        withTransform({
            translate(placement.dx, placement.dy)
            scale(placement.scale, placement.scale, Offset.Zero)
        }) {
            drawImage(backgroundImage, alpha = 0.65f)
        }
        drawRect(color = Color(0x33000000))
    }
}

/** Draws all visible user stickers (optionally skipping the actively dragged one). */
private fun DrawScope.drawPreviewStickers(
    drawCfg: CardFaceConfig,
    skipStickerId: String?,
    stickerBitmaps: Map<String, ImageBitmap>,
    textPlans: Map<String, TextStickerPlan>,
    imageEffectPlans: Map<String, ImageStickerEffectPlan>,
) {
    for (spec in drawCfg.stickers.asReversed()) {
        if (!spec.visible) continue
        if (skipStickerId != null && spec.id == skipStickerId) continue
        when (spec.kind) {
            StickerKind.IMAGE -> drawImageSticker(spec, stickerBitmaps, imageEffectPlans)
            else -> drawTextSticker(spec, textPlans[spec.id])
        }
    }
}
@Composable
private fun SelectionOverlay(
    boxes: Map<String, Rect>,
    sizes: Map<String, Pair<Float, Float>>,
    stickers: List<StickerSpec>,
    cfgState: androidx.compose.runtime.MutableState<CardFaceConfig>?,
    selectedState: State<String?>,
    guideX: Float?,
    guideY: Float?,
    color: Color,
) {
    val selected = selectedState.value
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (selected != null) {
            // Round 29: follow the live gesture state in the draw phase (no recomposition needed).
            val liveSpec = cfgState?.value?.stickers?.firstOrNull { it.id == selected }
            val liveSize = sizes[selected]
            val box = if (liveSpec != null && liveSize != null) {
                val cx = liveSpec.cx * size.width
                val cy = liveSpec.cy * size.height
                Rect(
                    left = cx - liveSize.first / 2f,
                    top = cy - liveSize.second / 2f,
                    right = cx + liveSize.first / 2f,
                    bottom = cy + liveSize.second / 2f,
                )
            } else {
                boxes[selected]
            }
            if (box != null) {
                // Round 22: the dashed selection box follows the sticker's rotation.
                val rotation = (liveSpec ?: stickers.firstOrNull { it.id == selected })?.rot ?: 0f
                withTransform({
                    rotate(
                        degrees = rotation,
                        pivot = Offset(box.center.x, box.center.y),
                    )
                }) {
                    drawRect(
                        color = color,
                        topLeft = Offset(box.left - 4f, box.top - 4f),
                        size = androidx.compose.ui.geometry.Size(box.width + 8f, box.height + 8f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                        ),
                    )
                }
            }
        }
        if (guideX != null) {
            drawLine(
                color = color,
                start = Offset(guideX * size.width, 0f),
                end = Offset(guideX * size.width, size.height),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
            )
        }
        if (guideY != null) {
            drawLine(
                color = color,
                start = Offset(0f, guideY * size.height),
                end = Offset(size.width, guideY * size.height),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
            )
        }
    }
}

// ------------------------------------------------------------------------------------- drawing

/** Rotation range is ±360° for both the slider and the pinch gesture. */
private const val MIN_STICKER_W = 0.05f
private const val MAX_STICKER_W = 2.0f
/** Degrees the fingers must turn before a two-finger rotate gesture activates (anti-mistouch). */
private const val ROTATION_UNLOCK_THRESHOLD = 9f
/** Snap the rotation to multiples of 90° when within this many degrees. */
private const val ROTATION_SNAP_THRESHOLD = 11f
/** On gesture release, finish the 90° snap when within this many degrees. */
private const val ROTATION_RELEASE_SNAP = 15f
private const val SNAP_ATTRACT_THRESHOLD = 0.012f
private const val SNAP_FINAL_THRESHOLD = 0.005f
/** Release-time snap distance (normalized) for a smooth drag with snap-on-release. */
private const val SNAP_RELEASE_THRESHOLD = 0.03f
private const val SNAP_ATTRACT_FACTOR = 0.20f

/**
 * Draws a text sticker with the SAME Android-Paint pipeline as [FaceRenderer] (native canvas,
 * CENTER-aligned text, outline pass then fill pass). Using the exporter's renderer here avoids the
 * Compose outlined-text rasterisation seam that used to leave a faint "ghost" outline in the
 * preview while the exported bitmap was clean.
 */
/** Pre-built paints/text layout for one text sticker (reused across drag frames). */
internal class TextStickerPlan(
    val fillPaint: android.graphics.Paint,
    val strokePaint: android.graphics.Paint?,
    val lines: Array<String>,
    val lineHeight: Float,
    val totalHeight: Float,
    val ascent: Float,
    val glow: Boolean,
    val glowRadiusPx: Float,
    val strokeWidthPx: Float,
    val fontSizePx: Float,
    val glowColorPainted: Int,
    val glowRadiusDp: Float,
    /** Same colour with a minimum alpha so radius=1 glow is still visible. */
    val glowColorPaintedFloor: Int,
    /** Glow/stroke text pre-rendered on a software bitmap (hardware canvases ignore shadow layers). */
    @Volatile var offscreen: android.graphics.Bitmap? = null,
)

/** Builds the per-sticker text plan; called from a composition-scoped remember (not per frame). */
private fun buildTextStickerPlan(spec: StickerSpec, designScale: Float): TextStickerPlan {
    val stickerAlpha = spec.alpha.coerceIn(0f, 1f)
    val typeface = FaceTypefaces.resolve(
        customFontPath = spec.customFontPath,
        family = spec.fontFamily,
        weight = spec.fontWeight,
        italic = spec.italic,
    )
    val fontSize = spec.sizeDp.coerceIn(4f, 400f) * designScale
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = withStickerAlpha(if (spec.color == -1) 0xFFFFFFFF.toInt() else spec.color, stickerAlpha)
        textSize = fontSize
        this.typeface = typeface
        isUnderlineText = spec.underline
        // Round-34 fix: the offscreen glow pass owns the glow (no legacy shadow layer).
    }
    val strokePaint = if (spec.stroke && spec.strokeWidth > 0f) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = withStickerAlpha(spec.strokeColor, stickerAlpha)
            textSize = fontSize
            this.typeface = typeface
            style = Paint.Style.STROKE
            strokeWidth = spec.strokeWidth * designScale
            strokeJoin = Paint.Join.ROUND
            isUnderlineText = spec.underline
        }
    } else {
        null
    }
    val fm = fillPaint.fontMetrics
    val lineHeight = (fm.descent - fm.ascent) * 1.05f
    val lines = spec.text.split('\n').toTypedArray()
    return TextStickerPlan(
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        lines = lines,
        lineHeight = lineHeight,
        totalHeight = lineHeight * lines.size,
        ascent = fm.ascent,
        glow = spec.glow && spec.glowRadius > 0f,
        glowRadiusPx = spec.glowRadius * designScale,
        strokeWidthPx = if (spec.stroke) spec.strokeWidth * designScale else 0f,
        fontSizePx = fontSize,
        glowColorPainted = withStickerAlpha(spec.glowColor, stickerAlpha),
        glowRadiusDp = spec.glowRadius,
        glowColorPaintedFloor = run {
            val base = withStickerAlpha(spec.glowColor, stickerAlpha)
            val a = maxOf(android.graphics.Color.alpha(base), (0.35f * 255f).toInt())
            (base and 0x00FFFFFF) or (a shl 24)
        },
    )
}

private fun DrawScope.drawTextSticker(spec: StickerSpec, plan: TextStickerPlan?) {
    if (plan == null || spec.text.isBlank()) return
    val cx = spec.cx * size.width
    val cy = spec.cy * size.height
    val native = drawContext.canvas.nativeCanvas
    native.save()
    native.rotate(FaceGeometry.clampRotation(spec.rot), cx, cy)
    if (plan.glow) {
        // Round 32: shadow layers are ignored by some hardware canvases; render glow/stroke text
        // once into a software bitmap and draw that instead.
        var out = plan.offscreen
        if (out == null || out.isRecycled) {
            out = renderTextOffscreen(plan)
            plan.offscreen = out
        }
        if (out != null) {
            native.drawBitmap(out, cx - out.width / 2f, cy - out.height / 2f, null)
        } else {
            // Never let the whole text disappear: degrade to the direct draw path.
            android.util.Log.w(
                "CARD_PERSONALITY_PERF", "text offscreen render failed; fallback direct draw",
            )
            var fallbackBaseline = cy - plan.totalHeight / 2f - plan.ascent
            for (line in plan.lines) {
                if (plan.strokePaint != null) {
                    native.drawText(line, cx, fallbackBaseline, plan.strokePaint)
                }
                native.drawText(line, cx, fallbackBaseline, plan.fillPaint)
                fallbackBaseline += plan.lineHeight
            }
        }
    } else {
        var baseline = cy - plan.totalHeight / 2f - plan.ascent
        for (line in plan.lines) {
            if (plan.strokePaint != null) native.drawText(line, cx, baseline, plan.strokePaint)
            native.drawText(line, cx, baseline, plan.fillPaint)
            baseline += plan.lineHeight
        }
    }
    native.restore()
}

/** Renders text (with glow/stroke shadow layers) to a software bitmap once per style. */
private fun renderTextOffscreen(plan: TextStickerPlan): android.graphics.Bitmap? = try {
    val fm = plan.fillPaint.fontMetrics
    var textWidth = 0f
    for (line in plan.lines) {
        textWidth = maxOf(textWidth, plan.fillPaint.measureText(line))
    }
    // Round 34: explicit glow pass needs generous padding (radius*3 + stroke + 8); large radii
    // were clipped before. Add italic overhang horizontally.
    val maxGlowRadius = plan.glowRadiusPx.coerceAtLeast(2f)
    val glowPad = maxGlowRadius * 2.5f + plan.strokeWidthPx + 8f
    val basePad = maxOf(glowPad, 8f)
    val italicExtra = plan.fontSizePx * 0.22f
    val padX = basePad + italicExtra
    val padY = basePad
    val width = (textWidth + padX * 2f).toInt().coerceAtLeast(4)
    val height = (plan.totalHeight + padY * 2f).toInt().coerceAtLeast(4)
    val bitmap = android.graphics.Bitmap.createBitmap(
        width, height, android.graphics.Bitmap.Config.ARGB_8888,
    )
    val canvas = android.graphics.Canvas(bitmap)
    val centered = android.graphics.Paint(plan.fillPaint).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        clearShadowLayer()
    }
    val centeredStroke = plan.strokePaint?.let { paint ->
        android.graphics.Paint(paint).apply { textAlign = android.graphics.Paint.Align.CENTER }
    }
    // Round 36: multi-layer glow (same rule as the export): a broad outer halo + a tight inner
    // core, each drawn twice source-over, so r1 is visible and r48 does not fade out.
    val glowLayers: List<Pair<android.graphics.Paint, Int>> = if (plan.glowRadiusPx > 0f) {
        val outerRadius = plan.glowRadiusPx.coerceAtLeast(2f)
        val outerAlpha = (0.35f + 0.55f * (plan.glowRadiusDp / 48f)).coerceIn(0.35f, 0.9f)
        val innerRadius = (outerRadius * 0.4f).coerceAtLeast(2f)
        fun layerColor(base: Int, factor: Float): Int {
            val a = (android.graphics.Color.alpha(base) * factor).toInt().coerceIn(0, 255)
            return (base and 0x00FFFFFF) or (a shl 24)
        }
        fun layer(radius: Float, alpha: Float) =
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                color = layerColor(plan.glowColorPainted, alpha)
                textSize = plan.fontSizePx
                typeface = plan.fillPaint.typeface
                style = android.graphics.Paint.Style.FILL
                maskFilter = android.graphics.BlurMaskFilter(
                    radius, android.graphics.BlurMaskFilter.Blur.NORMAL,
                )
            }
        listOf(layer(outerRadius, outerAlpha) to 2, layer(innerRadius, 0.85f) to 2)
    } else {
        emptyList()
    }
    // Round 33 baseline alignment: bitmapTop = cy - totalHeight/2 - padY.
    val baselines = FloatArray(plan.lines.size)
    var baseline = padY - fm.ascent
    for (i in plan.lines.indices) {
        baselines[i] = baseline
        baseline += plan.lineHeight
    }
    for ((paint, repeats) in glowLayers) {
        repeat(repeats) {
            for (i in plan.lines.indices) {
                canvas.drawText(plan.lines[i], width / 2f, baselines[i], paint)
            }
        }
    }
    if (centeredStroke != null) {
        for (i in plan.lines.indices) canvas.drawText(plan.lines[i], width / 2f, baselines[i], centeredStroke)
    }
    for (i in plan.lines.indices) canvas.drawText(plan.lines[i], width / 2f, baselines[i], centered)
    bitmap
} catch (_: Throwable) {
    null
}
/** Multiplies a packed ARGB color's alpha by [alpha] (0..1). */
private fun withStickerAlpha(color: Int, alpha: Float): Int {
    val base = android.graphics.Color.alpha(color)
    val newAlpha = (base * alpha).roundToInt().coerceIn(0, 255)
    return (color and 0x00FFFFFF) or (newAlpha shl 24)
}

private class ImageStickerEffectPlan(
    val bitmap: ImageBitmap,
    val baseWidthPx: Float,
    val baseHeightPx: Float,
    val padXPx: Float,
    val padYPx: Float,
)

private fun DrawScope.drawImageSticker(
    spec: StickerSpec,
    bitmaps: Map<String, ImageBitmap>,
    imageEffectPlans: Map<String, ImageStickerEffectPlan>,
) {
    val bitmap = bitmaps[spec.id] ?: return
    if (bitmap.width <= 0) return
    val dstW = (spec.w.coerceIn(0.05f, 2f) * size.width).coerceAtLeast(8f)
    val dstH = dstW * bitmap.height / bitmap.width
    val centerX = spec.cx * size.width
    val centerY = spec.cy * size.height
    val effectPlan = imageEffectPlans[spec.id]
    if (effectPlan != null && effectPlan.baseWidthPx > 0f && effectPlan.baseHeightPx > 0f) {
        val sx = dstW / effectPlan.baseWidthPx
        val sy = dstH / effectPlan.baseHeightPx
        val padX = effectPlan.padXPx * sx
        val padY = effectPlan.padYPx * sy
        withTransform({
            translate(centerX - dstW / 2f - padX, centerY - dstH / 2f - padY)
            rotate(
                FaceGeometry.clampRotation(spec.rot),
                Offset(dstW / 2f + padX, dstH / 2f + padY),
            )
            if (spec.flipX || spec.flipY) {
                scale(
                    if (spec.flipX) -1f else 1f,
                    if (spec.flipY) -1f else 1f,
                    Offset(dstW / 2f + padX, dstH / 2f + padY),
                )
            }
            scale(sx, sy, Offset.Zero)
        }) {
            drawImage(effectPlan.bitmap)
        }
        return
    }
    withTransform({
        translate(centerX - dstW / 2f, centerY - dstH / 2f)
        rotate(FaceGeometry.clampRotation(spec.rot), Offset(dstW / 2f, dstH / 2f))
        if (spec.flipX || spec.flipY) {
            scale(
                if (spec.flipX) -1f else 1f,
                if (spec.flipY) -1f else 1f,
                Offset(dstW / 2f, dstH / 2f),
            )
        }
        scale(dstW / bitmap.width, dstH / bitmap.height, Offset.Zero)
    }) {
        drawImage(bitmap, alpha = spec.alpha.coerceIn(0f, 1f))
    }
}

private fun stickerTextStyle(
    spec: StickerSpec,
    canvasWidth: Float,
    densityValue: Float,
    fontScale: Float,
    designWidth: Float,
): TextStyle {
    val fontSizePx = spec.sizeDp.coerceIn(4f, 400f) * (canvasWidth / designWidth)
    val fontSizeSp = fontSizePx / (densityValue * fontScale).coerceAtLeast(0.01f)
    val typeface = FaceTypefaces.resolve(
        customFontPath = spec.customFontPath,
        family = spec.fontFamily,
        weight = spec.fontWeight,
        italic = spec.italic,
    )
    return TextStyle(
        color = if (spec.color == -1) Color.White else Color(spec.color),
        fontSize = fontSizeSp.sp,
        fontFamily = FontFamily(typeface),
        textDecoration = if (spec.underline) TextDecoration.Underline else null,
        lineHeight = (fontSizeSp * 1.12f).sp,
    )
}

private fun measureStickerText(
    spec: StickerSpec,
    textMeasurer: TextMeasurer,
    canvasWidth: Float,
    densityValue: Float,
    fontScale: Float,
    designWidth: Float,
): TextLayoutResult {
    return textMeasurer.measure(
        text = AnnotatedString(spec.text),
        style = stickerTextStyle(spec, canvasWidth, densityValue, fontScale, designWidth),
    )
}

private fun stickerContentSize(
    spec: StickerSpec,
    canvasWidth: Float,
    canvasHeight: Float,
    bitmaps: Map<String, ImageBitmap>,
    textMeasurer: TextMeasurer,
    densityValue: Float,
    fontScale: Float,
    designWidth: Float,
): Pair<Float, Float> {
    return when (spec.kind) {
        StickerKind.IMAGE -> {
            val bitmap = bitmaps[spec.id]
            val width = spec.w.coerceIn(0.05f, 2f) * canvasWidth
            val height = if (bitmap != null && bitmap.width > 0) {
                width * bitmap.height / bitmap.width
            } else {
                width * 0.6f
            }
            width to height
        }
        else -> {
            if (spec.text.isBlank()) {
                0f to 0f
            } else {
                val layout = measureStickerText(spec, textMeasurer, canvasWidth, densityValue, fontScale, designWidth)
                layout.size.width.toFloat() to layout.size.height.toFloat()
            }
        }
    }
}

private fun buildStickerBoxes(
    stickers: List<StickerSpec>,
    canvasWidth: Float,
    canvasHeight: Float,
    bitmaps: Map<String, ImageBitmap>,
    textMeasurer: TextMeasurer,
    densityValue: Float,
    fontScale: Float,
    designWidth: Float,
): Map<String, Rect> {
    // LinkedHashMap preserves sticker-list order: index 0 = TOP-most layer.
    val out = LinkedHashMap<String, Rect>(stickers.size)
    for (spec in stickers) {
        if (!spec.visible) continue
        val centerX = spec.cx * canvasWidth
        val centerY = spec.cy * canvasHeight
        val (w, h) = stickerContentSize(
            spec, canvasWidth, canvasHeight, bitmaps, textMeasurer, densityValue, fontScale, designWidth,
        )
        val pad = 6f
        out[spec.id] = Rect(
            centerX - w / 2f - pad,
            centerY - h / 2f - pad,
            centerX + w / 2f + pad,
            centerY + h / 2f + pad,
        )
    }
    return out
}

private fun rotatePoint(point: Offset, pivot: Offset, degrees: Float): Offset {
    if (degrees == 0f) return point
    val rad = Math.toRadians(degrees.toDouble())
    val cos = kotlin.math.cos(rad).toFloat()
    val sin = kotlin.math.sin(rad).toFloat()
    val dx = point.x - pivot.x
    val dy = point.y - pivot.y
    return Offset(
        pivot.x + dx * cos - dy * sin,
        pivot.y + dx * sin + dy * cos,
    )
}

private fun hitTest(
    boxes: Map<String, Rect>,
    stickers: List<StickerSpec>,
    orderedIds: List<String>,
    position: Offset,
): String? {
    // Walk the freshest sticker order (index 0 = top-most) so the TOP element wins the hit.
    for (id in orderedIds) {
        val rect = boxes[id] ?: continue
        val rotation = stickers.firstOrNull { it.id == id }?.rot ?: 0f
        val point = if (rotation == 0f) {
            position
        } else {
            rotatePoint(position, rect.center, -rotation)
        }
        if (rect.contains(point)) return id
    }
    // Fallback: any box not present in the order list (should not happen).
    for ((id, rect) in boxes) {
        val rotation = stickers.firstOrNull { it.id == id }?.rot ?: 0f
        val point = if (rotation == 0f) position else rotatePoint(position, rect.center, -rotation)
        if (rect.contains(point)) return id
    }
    return null
}

/** Small helper used by editors: whether two configs are visually identical. */
fun CardFaceConfig.sameVisual(other: CardFaceConfig): Boolean {
    if (imagePath != other.imagePath) return false
    if (abs(scale - other.scale) > 0.0001f) return false
    if (abs(offsetX - other.offsetX) > 0.0001f) return false
    if (abs(offsetY - other.offsetY) > 0.0001f) return false
    if (flipX != other.flipX || flipY != other.flipY) return false
    if (bgBlurEnabled != other.bgBlurEnabled) return false
    if (abs(bgBlurRadius - other.bgBlurRadius) > 0.0001f) return false
    if (hiddenAppElements != other.hiddenAppElements) return false
    if (stickers.size != other.stickers.size) return false
    return stickers.zip(other.stickers).all { (a, b) ->
        a.id == b.id && a.kind == b.kind && a.text == b.text && a.color == b.color &&
            abs(a.sizeDp - b.sizeDp) < 0.0001f && a.imagePath == b.imagePath &&
            abs(a.cx - b.cx) < 0.0001f && abs(a.cy - b.cy) < 0.0001f &&
            abs(a.w - b.w) < 0.0001f && abs(a.rot - b.rot) < 0.0001f &&
            a.visible == b.visible &&
            a.fontWeight == b.fontWeight && a.italic == b.italic && a.underline == b.underline &&
            a.glow == b.glow && a.glowColor == b.glowColor &&
            abs(a.glowRadius - b.glowRadius) < 0.0001f &&
            a.stroke == b.stroke && a.strokeColor == b.strokeColor &&
            abs(a.strokeWidth - b.strokeWidth) < 0.0001f &&
            a.fontFamily == b.fontFamily && a.customFontPath == b.customFontPath &&
            a.flipX == b.flipX && a.flipY == b.flipY &&
            abs(a.alpha - b.alpha) < 0.0001f && a.name == b.name
    }
}

/** Compact preview for list rows (no gestures). */
@Composable
fun CardFaceThumbnail(
    cfg: CardFaceConfig,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    walletPackage: String? = null,
) {
    CardFacePreview(
        cfg = cfg,
        modifier = modifier,
        interactive = false,
        walletPackage = walletPackage,
        cornerRadius = cornerRadius,
    )
}

/** Placeholder used when a card has no custom face yet. */
@Composable
fun EmptyFacePlaceholder(
    modifier: Modifier = Modifier,
    walletPackage: String? = null,
) {
    val spec = FaceGeometry.specFor(walletPackage)
    Box(
        modifier = modifier
            .aspectRatio(spec.aspect)
            .clip(RoundedCornerShape(spec.cornerRadiusDp.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF343A46), Color(0xFF1C1F26)),
                ),
            ),
    )
}







































