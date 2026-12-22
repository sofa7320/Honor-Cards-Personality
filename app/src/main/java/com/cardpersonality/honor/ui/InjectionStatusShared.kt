package com.cardpersonality.honor.ui

import android.content.Context
import com.cardpersonality.honor.CardPersonalityApplication
import com.cardpersonality.honor.data.FaceRepository
import com.cardpersonality.honor.data.WalletScope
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

    data class InjectionStatusSnapshot(
        val walletKind: String,
        val walletPackage: String,
        val walletLabel: String,
        val walletVersion: String? = null,
        val moduleActivated: Boolean = false,
        val reportUpdatedAt: Long = 0L,
        val reportCardCount: Int = 0,
        val engineStatus: OppoEngineStatus? = null,
        val processes: List<EngineProcess> = emptyList(),
    )

    fun load(ctx: Context): OppoEngineStatus? =
        runCatching { OppoEngineProbe.query(ctx) }.getOrNull()

    fun loadSnapshot(ctx: Context): InjectionStatusSnapshot {
        val engineStatus = load(ctx)
        val walletSnapshot = runCatching { WalletProbe.query(ctx) }.getOrNull()
        val installedWallets = runCatching { WalletPackages.installed(ctx) }.getOrDefault(emptyList())
        val report = runCatching { FaceRepository.reportSnapshot(ctx) }.getOrNull()
        val reportCards = report?.cards.orEmpty().filterNot { isPlaceholderCard(it) }
        val moduleActivated = CardPersonalityApplication.isActivated

        val resolvedPackage = resolveActiveWalletPackage(
            walletSnapshot = walletSnapshot,
            installedWallets = installedWallets,
            reportCards = reportCards,
            engineStatus = engineStatus,
        )
        val walletKind = WalletScope.kindOf(resolvedPackage)
        val probedWallet = walletSnapshot?.wallets?.firstOrNull { it.packageName == resolvedPackage }
        val installedWallet = installedWallets.firstOrNull { it.packageName == resolvedPackage }
        val walletLabel = probedWallet?.label?.takeIf { it.isNotBlank() }
            ?: installedWallet?.displayName
            ?: WalletPackages.displayName(resolvedPackage)
        val walletVersion = probedWallet?.versionName?.takeIf { it.isNotBlank() }
            ?: installedWallet?.versionName?.takeIf { it.isNotBlank() }

        val scopedProcesses = filterProcessesForKind(engineStatus?.processes.orEmpty(), walletKind)
        val scopedCards = reportCards.count { card ->
            card.walletKind == walletKind ||
                WalletScope.kindOf(card.walletPackage) == walletKind
        }

        return InjectionStatusSnapshot(
            walletKind = walletKind,
            walletPackage = resolvedPackage,
            walletLabel = walletLabel,
            walletVersion = walletVersion,
            moduleActivated = moduleActivated,
            reportUpdatedAt = report?.updatedAt ?: 0L,
            reportCardCount = scopedCards,
            engineStatus = engineStatus,
            processes = scopedProcesses,
        )
    }

    fun describeSnapshot(snapshot: InjectionStatusSnapshot): StatusReport = when (snapshot.walletKind) {
        WalletScope.kindOf(WalletScope.HONOR) -> describeHonor(snapshot)
        WalletScope.kindOf(WalletScope.XIAOMI) -> describeXiaomi(snapshot)
        else -> {
            // Keep OPPO behavior 100% identical to the proven OPPO path.
            val scopedStatus = snapshot.engineStatus?.let { status ->
                if (snapshot.processes.size == status.processes.size) {
                    status
                } else {
                    status.copy(processes = snapshot.processes)
                }
            }
            describe(scopedStatus)
        }
    }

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

    private fun describeHonor(snapshot: InjectionStatusSnapshot): StatusReport {
        val processes = snapshot.processes
        val main = processes.firstOrNull { it.isMain } ?: processes.firstOrNull()
        val freshProcesses = processes.filter { it.heartbeatFresh }
        val hasAnyHeartbeat = freshProcesses.isNotEmpty()
        val hasMainHeartbeat = processes.any { it.isMain && it.heartbeatFresh }
        val cardCount = maxOf(main?.cardCount ?: 0, snapshot.reportCardCount)
        val reportedCards = maxOf(main?.reportedCards ?: 0, snapshot.reportCardCount)

        val title: String
        val summary: String
        var warning: String? = null

        when {
            !snapshot.moduleActivated && !hasAnyHeartbeat && snapshot.reportCardCount <= 0 -> {
                title = "模块未激活或未注入荣耀钱包"
                summary = "请确认模块已在 LSPosed 中启用并勾选荣耀钱包作用域：\n" +
                    "1. 打开 LSPosed → 模块 → 药做卡面，启用模块并勾选“荣耀钱包”\n" +
                    "2. 强行停止荣耀钱包后重新打开卡包页\n" +
                    "3. 返回本页面即可查看实时注入状态。"
            }
            processes.isEmpty() && snapshot.reportCardCount > 0 -> {
                title = "已收到荣耀钱包上报（${snapshot.reportCardCount} 张卡片）"
                summary = "模块已上报卡片，但尚未收到当前版本的进程心跳。请打开一次荣耀钱包（或强行停止后重开）以刷新 Hook 与进程详情。"
            }
            processes.isEmpty() -> {
                title = "尚未收到荣耀钱包进程心跳"
                summary = "LSPosed 服务已连接，但尚未收到荣耀钱包的进程心跳。请打开一次荣耀钱包的卡包页或卡片详情页，然后返回本页。"
            }
            !hasAnyHeartbeat -> {
                title = "荣耀钱包进程心跳已过期"
                summary = "请重新打开荣耀钱包的卡包页以刷新心跳；若持续无心跳，请确认 LSPosed 作用域已勾选荣耀钱包。"
            }
            !hasMainHeartbeat -> {
                val injectedNames = freshProcesses
                    .joinToString(", ") { it.name }
                    .ifEmpty { "（子进程）" }
                title = "已注入进程 $injectedNames，但主进程未注入"
                summary = "荣耀钱包主进程尚未上报心跳，请重新打开荣耀钱包主界面后再试。"
            }
            else -> {
                title = if (cardCount > 0) "已注入并上报 $cardCount 张卡片" else "已注入荣耀钱包，尚未识别到卡片"
                summary = if (cardCount > 0) {
                    "Hook 正在运行（ContentProvider 通道正常）"
                } else {
                    "Hook 已加载，请打开荣耀钱包卡包页触发卡片识别"
                }
                val missingCore = main?.classProbes.orEmpty()
                    .filterValues { !it }
                    .keys
                    .filter { key -> key == "nn0#p" || key == "nh5#c" }
                if (missingCore.isNotEmpty()) {
                    warning = "核心 Hook（${missingCore.joinToString(", ")}）未命中！" +
                        "当前荣耀钱包版本可能与模块适配存在差异"
                }
            }
        }

        val walletDisplay = buildString {
            append(snapshot.walletLabel)
            snapshot.walletVersion?.takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
        }
        val hooks = main?.installedHooks ?: 0
        val attempted = main?.attemptedHooks ?: 0
        val observed = main?.observedModels ?: 0
        val replaced = main?.replacedCount ?: 0
        val heartbeatText = main?.heartbeatText
            ?: if (snapshot.reportUpdatedAt > 0L) "卡片上报于 ${formatTime(snapshot.reportUpdatedAt)}" else "无心跳"

        val lines = buildList {
            add(StatusLine("目标钱包", walletDisplay))
            add(StatusLine("LSPosed 服务", if (snapshot.moduleActivated) "已连接" else "未连接"))
            add(StatusLine("通信方式", "ContentProvider (FaceProvider)"))
            add(StatusLine("主进程", main?.name ?: "未识别"))
            add(StatusLine("心跳", heartbeatText))
            add(StatusLine("已安装 Hook", hooks.toString()))
            add(StatusLine("已尝试 Hook", attempted.toString()))
            add(StatusLine("已上报卡片", reportedCards.toString()))
            add(StatusLine("已识别卡片", cardCount.toString()))
            add(StatusLine("卡面替换", replaced.toString()))
            add(StatusLine("armed", if (main?.armed == true) "是" else "否"))
            add(StatusLine("观察到的模型", observed.toString()))
            if (main != null && main.classProbes.isNotEmpty()) {
                add(StatusLine("Hook 探测", formatClassProbes(main.classProbes)))
            }
        }
        return StatusReport(title, summary, lines, warning)
    }

    private fun describeXiaomi(snapshot: InjectionStatusSnapshot): StatusReport {
        val status = snapshot.engineStatus
        val processes = snapshot.processes
        val main = processes.firstOrNull { it.isMain } ?: processes.firstOrNull()
        val freshProcesses = processes.filter { it.heartbeatFresh }
        val hasAnyHeartbeat = freshProcesses.isNotEmpty()
        val hasMainHeartbeat = processes.any { it.isMain && it.heartbeatFresh }
        val cardCount = maxOf(main?.cardCount ?: status?.cardCount ?: 0, snapshot.reportCardCount)
        val reportedCards = maxOf(main?.reportedCards ?: status?.reportedCards ?: 0, snapshot.reportCardCount)

        val title: String
        val summary: String
        when {
            status == null || !status.bridgeConnected -> {
                title = "面板 bridge 未连接"
                summary = "请打开小米智能卡，并确认本模块已在 LSPosed 中启用且作用域已勾选“小米智能卡”。"
            }
            processes.isEmpty() -> {
                title = "bridge 已连接，但尚未收到进程心跳"
                summary = "请打开小米智能卡卡包页，然后返回本页面重试。"
            }
            !hasAnyHeartbeat -> {
                title = "bridge 已连接，但进程心跳已过期"
                summary = "请重新打开小米智能卡后再试，若持续无心跳请检查模块作用域。"
            }
            !hasMainHeartbeat -> {
                val injectedNames = freshProcesses.joinToString(", ") { it.name }.ifEmpty { "（子进程）" }
                title = "已注入进程 $injectedNames，但主进程未注入"
                summary = "小米智能卡主进程尚未加载模块，请强行停止小米智能卡后重新打开再试。"
            }
            else -> {
                title = if (cardCount > 0) "已注入并上报 $cardCount 张卡片" else "已注入，尚未识别到卡片"
                summary = if (cardCount > 0) "Hook 正在运行" else "已注入但尚未识别到卡片，请打开小米智能卡卡包页"
            }
        }
        val lines = buildList {
            add(
                StatusLine(
                    "面板 bridge",
                    if (status?.bridgeConnected == true) "已连接，端口 ${status.bridgePort}" else "未连接",
                ),
            )
            add(StatusLine("主进程", main?.name ?: "未识别"))
            add(StatusLine("心跳", main?.heartbeatText ?: status?.heartbeatText ?: "无心跳"))
            add(StatusLine("已安装 Hook", (main?.installedHooks ?: status?.hooks ?: 0).toString()))
            add(StatusLine("已尝试 Hook", (main?.attemptedHooks ?: status?.attempted ?: 0).toString()))
            add(StatusLine("已上报卡片", reportedCards.toString()))
            add(StatusLine("已识别卡片", cardCount.toString()))
            add(StatusLine("armed", if (main?.armed ?: status?.armed ?: false) "是" else "否"))
        }
        return StatusReport(title, summary, lines)
    }

    internal fun filterProcessesForKind(
        processes: List<EngineProcess>,
        walletKind: String,
    ): List<EngineProcess> {
        val honorKind = WalletScope.kindOf(WalletScope.HONOR)
        val xiaomiKind = WalletScope.kindOf(WalletScope.XIAOMI)
        val oppoKind = WalletScope.kindOf(WalletScope.OPPO)
        return processes.filter { proc ->
            when (walletKind) {
                honorKind -> proc.walletKind == honorKind ||
                    proc.walletPackage == WalletScope.HONOR ||
                    proc.name.startsWith(WalletScope.HONOR)
                xiaomiKind -> proc.walletKind == xiaomiKind ||
                    proc.walletPackage in WalletScope.XIAOMI_PACKAGES ||
                    proc.name.startsWith(WalletScope.XIAOMI)
                oppoKind -> proc.walletKind == oppoKind ||
                    (proc.walletKind.isEmpty() && !proc.name.startsWith(WalletScope.HONOR) && !proc.name.startsWith(WalletScope.XIAOMI)) ||
                    proc.walletPackage in WalletScope.OPPO_PACKAGES
                else -> true
            }
        }
    }

    private fun resolveActiveWalletPackage(
        walletSnapshot: WalletsSnapshot?,
        installedWallets: List<WalletPackages.InstalledWallet>,
        reportCards: List<com.cardpersonality.honor.data.CardInfo>,
        engineStatus: OppoEngineStatus?,
    ): String {
        val installedSet = walletSnapshot?.installedPackages?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: installedWallets.map { it.packageName }.toSet()

        walletSnapshot?.activeWalletPackage?.takeIf { it.isNotBlank() && (installedSet.isEmpty() || it in installedSet) }
            ?.let { return it }

        // If the freshest heartbeat belongs to an installed wallet, prefer it.
        engineStatus?.processes?.firstOrNull()?.walletPackage
            ?.takeIf { it.isNotBlank() && (installedSet.isEmpty() || it in installedSet) }
            ?.let { return it }

        reportCards.firstOrNull()?.walletPackage
            ?.takeIf { it.isNotBlank() && (installedSet.isEmpty() || it in installedSet) }
            ?.let { return it }

        installedWallets.firstOrNull()?.packageName?.let { return it }
        walletSnapshot?.installedPackages?.firstOrNull()?.let { return it }
        return WalletScope.OPPO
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
