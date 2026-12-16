package com.cardpersonality.honor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.coui.CouiMaterialBottomSheet
import com.cardpersonality.honor.ui.coui.CouiMaterialDialog
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/** Action descriptor shared across Miuix [WindowDialog]/[GlassDialog] and COUI [com.itos.coui.dialog.Dialog]. */
data class PanelAction(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val primary: Boolean = false,
)

/**
 * Dual-theme modal dialog backed by:
 * - COUI [com.itos.coui.dialog.Dialog] when active UI style is COUI
 * - Miuix [GlassDialog] when Miuix Glass is enabled & an overlay backdrop is available
 * - Miuix [WindowDialog] otherwise
 *
 * Callers must keep this composable mounted unconditionally and drive visibility with [show] so
 * enter/exit motion completes smoothly.
 */
@Composable
fun PanelDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    actions: List<List<PanelAction>> = emptyList(),
    content: @Composable () -> Unit = {},
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val couiActionRows = if (actions.isNotEmpty()) {
            actions.map { row ->
                row.map { action ->
                    CouiDialogAction(
                        text = action.text,
                        onClick = action.onClick,
                        enabled = action.enabled,
                        style = if (action.primary) CouiDialogActionStyle.Primary else CouiDialogActionStyle.Secondary,
                    )
                }
            }
        } else {
            listOf(listOf(CouiDialogAction("关闭", onDismissRequest)))
        }
        CouiMaterialDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            actionRows = couiActionRows,
            modifier = modifier,
            content = { content() },
        )
        return
    }

    val appearance = LocalAppAppearanceState.current
    val overlayBackdrop = LocalMiuixOverlayBackdrop.current
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val useGlass = appearance.miuixGlassEnabled && shaderSupported && overlayBackdrop != null

    if (useGlass) {
        GlassDialog(
            show = show,
            backdrop = if (appearance.miuixBlurEnabled) overlayBackdrop else null,
            modifier = modifier,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CompositionLocalProvider(
                    LocalMiuixOverlayBackdrop provides overlayBackdrop,
                ) {
                    content()
                }
                if (actions.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        actions.forEach { row ->
                            if (row.size == 1) {
                                val action = row[0]
                                GlassDialogButton(
                                    onClick = action.onClick,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = action.enabled,
                                    role = if (action.primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
                                ) {
                                    Text(action.text, style = MiuixTheme.textStyles.button)
                                }
                            } else if (row.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { action ->
                                        GlassDialogButton(
                                            onClick = action.onClick,
                                            modifier = Modifier.weight(1f),
                                            enabled = action.enabled,
                                            role = if (action.primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
                                        ) {
                                            Text(action.text, style = MiuixTheme.textStyles.button)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    WindowDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
            if (actions.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    actions.forEach { row ->
                        if (row.size == 1) {
                            val action = row[0]
                            Button(
                                onClick = action.onClick,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = action.enabled,
                                colors = if (action.primary) {
                                    ButtonDefaults.buttonColorsPrimary()
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                            ) {
                                Text(action.text)
                            }
                        } else if (row.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { action ->
                                    Button(
                                        onClick = action.onClick,
                                        modifier = Modifier.weight(1f),
                                        enabled = action.enabled,
                                        colors = if (action.primary) {
                                            ButtonDefaults.buttonColorsPrimary()
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                    ) {
                                        Text(action.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dual-theme draggable bottom sheet backed by COUI [com.itos.coui.sheet.BottomSheet], Miuix
 * [GlassBottomSheet] (when Glass is enabled & an overlay backdrop is available), or [WindowBottomSheet].
 *
 * Callers must keep this composable mounted unconditionally and drive visibility with [show].
 */
@Composable
fun PanelBottomSheet(
    show: Boolean,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollableContent: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiMaterialBottomSheet(
            show = show,
            title = title,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            scrollableContent = scrollableContent,
        ) {
            content()
        }
        return
    }

    val appearance = LocalAppAppearanceState.current
    val overlayBackdrop = LocalMiuixOverlayBackdrop.current
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val useGlass = appearance.miuixGlassEnabled && shaderSupported && overlayBackdrop != null

    if (useGlass) {
        GlassBottomSheet(
            show = show,
            backdrop = if (appearance.miuixBlurEnabled) overlayBackdrop else null,
            modifier = modifier,
            progressiveBlur = scrollableContent && appearance.miuixBlurEnabled,
            title = title,
            startAction = startAction,
            endAction = endAction,
            insideMargin = if (scrollableContent) DpSize(12.dp, 0.dp) else DpSize(0.dp, 0.dp),
            onDismissRequest = onDismissRequest,
        ) { innerPadding: PaddingValues ->
            Box(modifier = Modifier.padding(innerPadding)) {
                CompositionLocalProvider(
                    LocalMiuixOverlayBackdrop provides overlayBackdrop,
                ) {
                    content()
                }
            }
        }
        return
    }

    WindowBottomSheet(
        show = show,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        onDismissRequest = onDismissRequest,
        content = content,
    )
}
