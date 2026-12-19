package com.cardpersonality.honor.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cardpersonality.honor.ui.components.PanelAction
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.coui.CouiSettingsArrowRow
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import com.itos.coui.layout.Divider as CouiDivider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference

/**
 * 导出日志弹窗状态
 */
@Stable
internal class LogExportController(
    private val ctx: Context,
    private val scope: CoroutineScope,
) {
    var showDialog by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set

    private var launchSave: (() -> Unit)? = null

    internal fun bindSaveLauncher(launcher: () -> Unit) {
        launchSave = launcher
    }

    fun openDialog() {
        if (!busy) showDialog = true
    }

    fun dismissDialog() {
        showDialog = false
    }

    fun saveLog() {
        showDialog = false
        if (busy) return
        launchSave?.invoke()
    }

    fun writeToUri(uri: Uri?) {
        if (uri == null || busy) return
        busy = true
        scope.launch {
            try {
                val result = DiagnosticExporter.saveToUri(ctx, uri)
                Toast.makeText(
                    ctx,
                    if (result.ok) "日志已保存" else "保存失败：${result.error ?: "未知错误"}",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                busy = false
            }
        }
    }

    fun shareLog() {
        showDialog = false
        if (busy) return
        busy = true
        scope.launch {
            try {
                val result = DiagnosticExporter.share(ctx)
                if (!result.ok) {
                    Toast.makeText(
                        ctx,
                        "分享失败：${result.error ?: "未知错误"}",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun rememberLogExportController(ctx: Context): LogExportController {
    val scope = rememberCoroutineScope()
    val controller = remember(ctx, scope) { LogExportController(ctx, scope) }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri -> controller.writeToUri(uri) }
    SideEffect {
        controller.bindSaveLauncher { saveLauncher.launch(DiagnosticExporter.defaultFileName()) }
    }
    return controller
}

/** 导出日志弹窗 */
@Composable
internal fun LogExportDialog(controller: LogExportController) {
    PanelDialog(
        show = controller.showDialog,
        title = "导出日志",
        onDismissRequest = controller::dismissDialog,
        actions = listOf(listOf(PanelAction(text = "取消", onClick = controller::dismissDialog))),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                    CouiSettingsArrowRow(
                        title = "保存日志",
                        enabled = !controller.busy,
                        isFirst = true,
                        isMultiItem = true,
                        onClick = controller::saveLog,
                    )
                    CouiDivider()
                    CouiSettingsArrowRow(
                        title = "分享日志",
                        enabled = !controller.busy,
                        isLast = true,
                        isMultiItem = true,
                        onClick = controller::shareLog,
                    )
                } else {
                    ArrowPreference(
                        title = "保存日志",
                        enabled = !controller.busy,
                        onClick = controller::saveLog,
                    )
                    ArrowPreference(
                        title = "分享日志",
                        enabled = !controller.busy,
                        onClick = controller::shareLog,
                    )
                }
            }
        },
    )
}
