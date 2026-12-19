package com.cardpersonality.honor.ui.editor

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cardpersonality.honor.FaceGeometry
import com.cardpersonality.honor.FaceRenderer
import com.cardpersonality.honor.data.CardFaceConfig
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.ui.components.EditorScaffold
import com.cardpersonality.honor.ui.components.rememberEditorColors
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.cardpersonality.honor.ui.util.EditorPrefs
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/** Card-face editor with wallet-accurate preview, image crop, user elements and app elements. */
@Composable
fun EditorScreen(
    ctx: Context,
    target: EditorTarget,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearanceState.current
    val state = remember(target.key) {
        val initial = FaceRepository.loadCard(ctx, target.key, target.walletPackage) ?: CardFaceConfig()
        EditorSessionState(
            initial = initial,
            hasStoredCustomFace = FaceRepository.hasCustomFace(
                ctx, target.key.type, target.key.id, target.walletPackage,
            ),
            originalFacePath = FaceRepository.originalSnapshotFile(
                ctx, target.key.type, target.key.id,
            )?.absolutePath,
            initialExportScale = EditorPrefs.getExportScale(ctx).takeIf { it in 1..10 } ?: 4,
            snapEnabled = EditorPrefs.isSnapEnabled(ctx),
        )
    }
    val overlays = remember { EditorOverlayState() }
    val presets = remember { EditorPresetState() }
    val actions = rememberEditorActions(ctx, target, state, overlays, presets, scope, onDone)

    // Round 27B: live preview state — gestures update only previewCfgState (no whole-editor
    // recomposition); committed back to cfg once the finger lifts.
    LaunchedEffect(state.cfg) {
        if (state.previewCfgState.value != state.cfg) state.previewCfgState.value = state.cfg
    }
    LaunchedEffect(state.exportScale) {
        FaceRenderer.setExportScale(state.exportScale)
        EditorPrefs.setExportScale(ctx, state.exportScale)
    }
    EditorOriginalFaceEffects(ctx, target, state)

    if (state.dirty || !appearance.predictiveBackEnabled) {
        BackHandler(enabled = true) {
            if (state.dirty) overlays.showExitDialog = true else onDone()
        }
    }

    val isCoui = LocalResolvedUiStyle.current == ResolvedUiStyle.COUI
    val editorColors = rememberEditorColors()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val editorBlurEnabled = !isCoui && appearance.miuixBlurEnabled && shaderSupported
    val miuixGlassEnabled = !isCoui && appearance.miuixGlassEnabled && shaderSupported
    val liquidGlassTabsEnabled = !isCoui && appearance.liquidGlassBottomBar && shaderSupported
    val isDark = editorColors.isDark
    val previewImage = com.cardpersonality.honor.ui.util.rememberFaceImageBitmap(state.cfg.imagePath, 1280)
    val faceSpec = FaceGeometry.specFor(target.walletPackage)

    EditorScaffold(
        title = target.title,
        subtitle = target.subtitle,
        saveLabel = if (state.saving) "保存中…" else "保存",
        saveEnabled = state.dirty && !state.saving,
        editorColors = editorColors,
        onBack = { if (state.dirty) overlays.showExitDialog = true else onDone() },
        onOpenLayers = { overlays.showLayersSheet = true },
        onSave = { actions.save() },
        miuixGlassEnabled = miuixGlassEnabled,
        miuixBlurEnabled = editorBlurEnabled,
        overlays = {
            EditorOverlaysHost(ctx, target, state, overlays, presets, actions, editorColors)
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            EditorPreviewHeader(previewImage, target, state, actions, editorColors, innerPadding)
            EditorWorkbenchHost(
                ctx = ctx,
                target = target,
                state = state,
                overlays = overlays,
                presets = presets,
                actions = actions,
                editorColors = editorColors,
                isCoui = isCoui,
                isDark = isDark,
                editorBlurEnabled = editorBlurEnabled,
                miuixGlassEnabled = miuixGlassEnabled,
                liquidGlassTabsEnabled = liquidGlassTabsEnabled,
                previewImage = previewImage,
                faceSpec = faceSpec,
                innerPadding = innerPadding,
            )
        }
    }
}
