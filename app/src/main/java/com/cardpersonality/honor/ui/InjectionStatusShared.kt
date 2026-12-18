package com.cardpersonality.honor.ui

import android.content.Context
import com.cardpersonality.honor.ui.util.EngineProcess
import com.cardpersonality.honor.ui.util.OppoEngineProbe
import com.cardpersonality.honor.ui.util.OppoEngineStatus

/**
 * Shared presentation data for the injection-status page in both Miuix and COUI themes.
 * The wallet-injection diagnostics used to live on the Home status card; they now live on a
 * dedicated page reached from About ("注入状态").
 */
internal object InjectionStatusShared {
    data class StatusLine(val label: String, val value: String)

    data class StatusReport(
        val title: String,
        val summary: String,
        val lines: List<StatusLine>,
        val warning: String? = null,
    )

    fun load(ctx: Context): OppoEngineStatus? =
        runCatching { OppoEngineProbe.query(ctx) }.getOrNull()

    fun describe(status: OppoEngineStatus?): StatusReport {
        if (status == null) {
            return StatusReport(
                title = "未获取到欧加钱包注入状态",
                summary = "请确认模块已在 LSPosed 中启用并勾选钱包作用域，然后打开钱包卡包页后重试。",
                lines = emptyList(),
            )
        }
        val main = status.mainProcess
        val title: String
        val summary: String
        var warning: String? = null
        when {
            !status.bridgeConnected -> {
                title = "面板 bridge 未连接"
                summary = "请打开钱包 App，并确认本模块已启用。\n" +
                    "1. 打开一次欧加钱包的卡包页\n" +
                    "2. 打开 LSPosed → 模块 → 药做卡面，确认模块已启用且作用域已勾“钱包”\n" +
                    "3. 勾选作用域后需软重启设备，或强行停止钱包与本模块后重新打开。"
            }
            status.processes.isEmpty() -> {
                title = "bridge 已连接，但尚未收到进程心跳"
                summary = "请打开钱包的卡包页或卡片详情页，然后返回本页面重试。"
            }
            !status.hasAnyHeartbeat -> {
                title = "bridge 已连接，但进程心跳已过期"
                summary = "请重新打开钱包的“卡包”页后再试，若持续无心跳，请软重启设备或重新启用本模块作用域。"
            }
            !status.hasMainHeartbeat -> {
                val injectedNames = status.freshProcesses
                    .joinToString(", ") { it.name }
                    .ifEmpty { "（子进程）" }
                title = "已注入进程 $injectedNames，但主进程未注入"
                summary = "主进程尚未加载模块！请软重启设备，或强行停止钱包与本模块后重新打开再试。"
            }
            else -> {
                title = if (status.cardCount > 0) "已注入并上报 ${status.cardCount} 张卡片" else "已注入，尚未识别到卡片"
                summary = if (status.cardCount > 0) {
                    "Hook 正在运行"
                } else {
                    "已注入但尚未识别到卡片，请打开钱包的“卡包”页"
                }
                val missing = main?.classProbes.orEmpty()
                    .filterValues { !it }
                    .keys
                    .filter { key -> key == "NfcCard" || key == "NfcCardRoomDao_Impl" }
                if (missing.isNotEmpty()) {
                    warning = "关键类 ${missing.joinToString(", ")} 未找到！" +
                        "模块可能与当前钱包版本不匹配"
                }
            }
        }
        val hooks = main?.installedHooks ?: status.hooks
        val attempted = main?.attemptedHooks ?: status.attempted
        val connectedProcess = status.lastHelloProcess
            ?: main?.name
            ?: status.processName
            ?: "欧加钱包"
        val lines = buildList {
            add(StatusLine("面板 bridge", if (status.bridgeConnected) "已连接，端口 ${status.bridgePort}" else "未连接"))
            add(StatusLine("最近握手进程", status.lastHelloProcess ?: "—"))
            add(StatusLine("当前连接进程", connectedProcess))
            add(StatusLine("主进程", main?.name ?: "未识别"))
            add(StatusLine("心跳", main?.heartbeatText ?: status.heartbeatText))
            add(StatusLine("已安装 Hook", hooks.toString()))
            add(StatusLine("已尝试 Hook", attempted.toString()))
            add(StatusLine("已上报卡片", status.reportedCards.toString()))
            add(StatusLine("已识别卡片", status.cardCount.toString()))
            add(StatusLine("armed", if (main?.armed ?: status.armed) "是" else "否"))
            add(StatusLine("观察到的模型", status.observedModels.toString()))
            if (main != null && main.classProbes.isNotEmpty()) {
                add(StatusLine("类探测", formatClassProbes(main.classProbes)))
            }
        }
        return StatusReport(title, summary, lines, warning)
    }

    fun processSummary(process: EngineProcess): String =
        "${if (process.isMain) "主进程" else "子进程"}  心跳 ${process.heartbeatText}"

    fun processLines(process: EngineProcess): List<StatusLine> = listOf(
        StatusLine("armed", if (process.armed) "是" else "否"),
        StatusLine("hooks", "${process.installedHooks}/${process.attemptedHooks}"),
        StatusLine("missed", process.missed.joinToString(", ").ifBlank { "无" }),
        StatusLine("类探测", formatClassProbes(process.classProbes).ifBlank { "无数据" }),
    )

    private fun formatClassProbes(probes: Map<String, Boolean>): String =
        probes.entries.joinToString("  ") { (name, found) -> "$name=${if (found) "✓" else "✗"}" }
}
