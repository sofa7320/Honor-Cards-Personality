package com.cardpersonality.honor.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.cardpersonality.honor.data.bridge.PanelBridgeServer
import com.cardpersonality.honor.ui.util.DiagnosticExporter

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

    fun openExternalUrl(ctx: Context, url: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (t: Throwable) {
            Toast.makeText(
                ctx,
                "无法打开链接：" + (t.message?.take(80) ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    suspend fun exportDiagnosticsWithToast(ctx: Context) {
        val result = DiagnosticExporter.export(ctx)
        if (result.ok) {
            val suffix = result.error?.let { "（$it）" } ?: ""
            Toast.makeText(
                ctx,
                "已导出诊断报告至 ${result.path}$suffix",
                Toast.LENGTH_LONG,
            ).show()
        } else {
            Toast.makeText(
                ctx,
                "导出失败：" + (result.error ?: "未知错误"),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
