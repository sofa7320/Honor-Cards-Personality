package com.cardpersonality.honor.ui.coui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme

/**
 * Permanently mounted COUI [BottomSheet] wrapper synced with an immutable [show] boolean so callers
 * share one state model across Miuix and COUI while preserving COUI's exit transition.
 */
@Composable
fun CouiMaterialBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollableContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visibleState = remember { mutableStateOf(show) }
    LaunchedEffect(show) {
        if (visibleState.value != show) {
            visibleState.value = show
        }
    }
    LaunchedEffect(visibleState.value) {
        if (!visibleState.value && show) {
            onDismissRequest()
        }
    }
    BottomSheet(
        modifier = modifier,
        visible = visibleState,
        onDismissRequest = {
            visibleState.value = false
            onDismissRequest()
        },
        scrollableContent = scrollableContent,
        titleContent = title?.let { t ->
            {
                CouiText(
                    text = t,
                    kind = CouiTextKind.SheetTitle,
                )
            }
        },
        content = content,
    )
}

/** Permanently mounted COUI custom-body [Dialog] wrapper with API 33+ window blur material. */
@Composable
fun CouiMaterialDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    actionRows: List<List<CouiDialogAction>>,
    modifier: Modifier = Modifier,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val windowBackdrop = rememberCouiWindowBackdrop()
    val material = if (CouiDialogDefaults.isMaterialSupported() && windowBackdrop != null) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else {
        null
    }
    Dialog(
        modifier = modifier,
        visible = show,
        onDismissRequest = onDismissRequest,
        actionRows = actionRows,
        title = title.ifBlank { null },
        message = summary?.ifBlank { null },
        placement = CouiDialogPlacement.Bottom,
        material = material,
        backdrop = windowBackdrop,
        content = {
            if (content != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CouiDialogDefaults.contentPadding)
                        .padding(bottom = 18.dp),
                    content = content,
                )
            }
        },
    )
}
