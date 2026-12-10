package com.cardpersonality.honor.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * Miuix-native modal dialog backed by [WindowDialog].
 *
 * Callers must keep this composable mounted unconditionally and drive visibility with [show] so
 * Miuix's enter/exit spring motion completes smoothly.
 */
@Composable
fun PanelDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    WindowDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        content = content,
    )
}

/**
 * Miuix-native draggable bottom sheet backed by [WindowBottomSheet].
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
    content: @Composable () -> Unit,
) {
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
