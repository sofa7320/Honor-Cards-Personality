package io.github.ohmynfccard.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.ohmynfccard.data.CardFaceConfig
import io.github.ohmynfccard.data.StickerKind
import io.github.ohmynfccard.data.StickerSpec
import io.github.ohmynfccard.data.UserStickerPreset
import io.github.ohmynfccard.ui.components.sameVisual

/**
 * Session / editing state for the card-face editor.
 *
 * Created with `remember(target.key)` in [EditorScreen] so switching cards resets everything.
 * Each property has its own snapshot state: composables that read only a subset still recompose
 * independently, while the root editor observes the fields it uses for save/back gating.
 */
@Stable
internal class EditorSessionState(
    initial: CardFaceConfig,
    hasStoredCustomFace: Boolean,
    originalFacePath: String?,
    initialExportScale: Int,
    snapEnabled: Boolean,
) {
    var cfg by mutableStateOf(initial)

    var baseline by mutableStateOf(initial)

    /**
     * Live preview state — gestures update only this (no whole-editor recomposition);
     * committed back to [cfg] once the finger lifts.
     */
    val previewCfgState = mutableStateOf(initial)

    /**
     * Selection is kept in a State object that ONLY the preview/Elements wrappers read, so a tap
     * on a sticker does not recompose the whole editor (image tab, dialogs, etc.).
     */
    val selectedSticker = mutableStateOf<String?>(null)

    var hasStoredCustomFace by mutableStateOf(hasStoredCustomFace)

    var tab by mutableIntStateOf(0)
    var textSubTab by mutableIntStateOf(0)
    var imageSubTab by mutableIntStateOf(0)

    var saving by mutableStateOf(false)
    var imageImporting by mutableStateOf(false)

    var originalFacePath by mutableStateOf(originalFacePath)
    var faceUrlFallbackFailed by mutableStateOf(false)
    var placeholderFacePath by mutableStateOf<String?>(null)
    var acquisitionTimedOut by mutableStateOf(false)
    var resumeRetryTick by mutableIntStateOf(0)

    var snapEnabled by mutableStateOf(snapEnabled)

    val initialExportScale: Int = initialExportScale
    var exportScale by mutableStateOf(initialExportScale)

    var fontImporting by mutableStateOf(false)
    var exportZipRunning by mutableStateOf(false)
    var exportPngRunning by mutableStateOf(false)
    var importZipRunning by mutableStateOf(false)

    private val tabScrolls = mutableStateMapOf<Int, ScrollState>()

    val activeStudioKind: String?
        get() = selectedSticker.value?.let { id ->
            cfg.stickers.firstOrNull { it.id == id }?.kind
        }

    val scrollBucketKey: Int
        get() = when (activeStudioKind) {
            StickerKind.TEXT -> 10 + textSubTab
            StickerKind.IMAGE -> 20 + imageSubTab
            else -> tab
        }

    val contentScroll: ScrollState
        get() = tabScrolls.getOrPut(scrollBucketKey) { ScrollState(0) }

    val scaleDirty: Boolean
        get() = exportScale != initialExportScale

    val dirty: Boolean
        get() = scaleDirty || !cfg.sameVisual(baseline)

    fun updateSticker(id: String, block: (StickerSpec) -> StickerSpec) {
        cfg = cfg.copy(stickers = cfg.stickers.update(id, block))
    }
}

/** Visibility / transient target state for editor overlays and dialogs. */
@Stable
internal class EditorOverlayState {
    var showAddText by mutableStateOf(false)
    var showExitDialog by mutableStateOf(false)
    var showRestoreDialog by mutableStateOf(false)
    var showExportZipDialog by mutableStateOf(false)
    var showFontPicker by mutableStateOf(false)
    var showLayersSheet by mutableStateOf(false)

    var renameStickerId by mutableStateOf<String?>(null)
    var retainedRenameSticker by mutableStateOf<StickerSpec?>(null)

    var colorPickerRequest by mutableStateOf<ColorPickerRequest?>(null)
    var retainedColorRequest by mutableStateOf<ColorPickerRequest?>(null)
}

/** Preset sheet + preset CRUD dialog state. */
@Stable
internal class EditorPresetState {
    var showStickerPresets by mutableStateOf(false)
    var stickerPresetInitialTab by mutableIntStateOf(0)
    var userStickerPresets by mutableStateOf<List<UserStickerPreset>>(emptyList())
    var presetBusy by mutableStateOf(false)

    var showSavePresetDialog by mutableStateOf(false)
    var renamePresetTarget by mutableStateOf<UserStickerPreset?>(null)
    var retainedRenamePreset by mutableStateOf<UserStickerPreset?>(null)
    var deletePresetTarget by mutableStateOf<UserStickerPreset?>(null)
    var retainedDeletePreset by mutableStateOf<UserStickerPreset?>(null)
}
