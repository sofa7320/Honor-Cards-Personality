package com.cardpersonality.honor.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.cardpersonality.honor.data.bridge.PanelBridgeServer
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Shared constants and actions for both Miuix [AboutTabContent] and COUI
 * [com.cardpersonality.honor.ui.coui.CouiAboutTabContent], eliminating duplication across themes.
 */
internal object AboutShared {
    const val AUTHOR_NAME = "SOFA沙发"
    const val AUTHOR_BIO = "Ciallo～(∠・ω< )⌒☆"
    const val AUTHOR_GITHUB_URL = "https://github.com/sofa7320"

    const val GITHUB_REPO_URL = "https://github.com/sofa7320/Honor-Cards-Personality"
    const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/Honor-Cards-Personality/issues/new"

    const val CREDITS_STATEMENT =
        "本软件使用DeepSeek V4.1-Flash实现卡面自定义的核心功能、由Gemini 4 Neon/Hydrogen进行界面与软件体验优化。" +
            "AI制作可能存在部分缺陷，若您在使用过程中遇到问题，请导出诊断报告，并通过“发送错误报告”向我反馈问题，感谢各位的支持。"

    data class BridgeSummary(
        val connected: Boolean,
        val port: Int,
        val helloProcess: String,
    )

    fun readBridgeSummary(): BridgeSummary = BridgeSummary(
        connected = runCatching { PanelBridgeServer.isConnected() }.getOrDefault(false),
        port = runCatching { PanelBridgeServer.port() }.getOrDefault(0),
        helloProcess = runCatching { PanelBridgeServer.lastHelloProcess() }.getOrDefault(""),
    )

    fun diagnosticSummary(exporting: Boolean, bridge: BridgeSummary): String = when {
        exporting -> "正在收集设备 / Root / LSPosed / 操作记录…"
        bridge.connected ->
            "OPPO bridge：已连接（端口 ${bridge.port}，进程 ${bridge.helloProcess.ifEmpty { "未知" }}）；" +
                "点击导出完整诊断日志"
        else -> "收集设备、Root、LSPosed 与最近 300 条操作记录（排查问题必备）"
    }

    fun openExternalUrl(ctx: Context, url: String) = ctx.openExternalUrl(url)

    suspend fun exportDiagnosticsWithToast(ctx: Context) {
        DiagnosticExporter.exportAndToast(ctx)
    }
}

/** Shared diagnostic-export state for Miuix and COUI About tabs. */
@Stable
internal class DiagnosticExportController(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val bridge: AboutShared.BridgeSummary,
) {
    var exporting by mutableStateOf(false)
        private set

    val summary: String
        get() = AboutShared.diagnosticSummary(exporting, bridge)

    fun export() {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                AboutShared.exportDiagnosticsWithToast(ctx)
            } finally {
                exporting = false
            }
        }
    }
}

@Composable
internal fun rememberDiagnosticExportController(ctx: Context): DiagnosticExportController {
    val scope = rememberCoroutineScope()
    val bridge = remember { AboutShared.readBridgeSummary() }
    return remember(ctx, scope, bridge) { DiagnosticExportController(ctx, scope, bridge) }
}
