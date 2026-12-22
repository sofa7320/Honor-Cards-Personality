package com.cardpersonality.honor.ui

import com.cardpersonality.honor.data.WalletScope
import com.cardpersonality.honor.ui.util.EngineProcess
import com.cardpersonality.honor.ui.util.OppoEngineStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InjectionStatusSharedTest {

    private fun honorProcess(
        name: String = WalletScope.HONOR,
        isMain: Boolean = true,
        ageMs: Long? = 4_000L,
        hooks: Int = 21,
        attempted: Int = 23,
        probes: Map<String, Boolean> = mapOf("nn0#p" to true, "nh5#c" to true, "mv1#a" to true),
    ) = EngineProcess(
        name = name,
        isMain = isMain,
        armed = hooks > 0,
        installedHooks = hooks,
        attemptedHooks = attempted,
        missed = emptyList(),
        classProbes = probes,
        heartbeatAgeMs = ageMs,
        walletKind = WalletScope.kindOf(WalletScope.HONOR),
        walletPackage = WalletScope.HONOR,
        transport = "provider",
        cardCount = 3,
        reportedCards = 3,
        observedModels = 15,
        replacedCount = 6,
    )

    @Test
    fun `honor active injection reports ContentProvider channel and never claims bridge disconnected`() {
        val snap = InjectionStatusShared.InjectionStatusSnapshot(
            walletKind = WalletScope.kindOf(WalletScope.HONOR),
            walletPackage = WalletScope.HONOR,
            walletLabel = "荣耀钱包",
            walletVersion = "11.0.4.300",
            moduleActivated = true,
            reportUpdatedAt = 1_700_000_000_000L,
            reportCardCount = 3,
            processes = listOf(honorProcess()),
        )

        val report = InjectionStatusShared.describeSnapshot(snap)
        assertEquals("已注入并上报 3 张卡片", report.title)
        assertTrue(report.summary.contains("ContentProvider"))
        assertNull(report.warning)
        assertTrue(report.lines.any { it.label == "通信方式" && it.value.contains("ContentProvider") })
        assertTrue(report.lines.none { it.label == "面板 bridge" })
        assertTrue(report.lines.any { it.label == "已安装 Hook" && it.value == "21" })
    }

    @Test
    fun `honor warns when core hook nn0 or nh5 is missing`() {
        val snap = InjectionStatusShared.InjectionStatusSnapshot(
            walletKind = WalletScope.kindOf(WalletScope.HONOR),
            walletPackage = WalletScope.HONOR,
            walletLabel = "荣耀钱包",
            moduleActivated = true,
            reportCardCount = 1,
            processes = listOf(
                honorProcess(probes = mapOf("nn0#p" to true, "nh5#c" to false)),
            ),
        )

        val report = InjectionStatusShared.describeSnapshot(snap)
        assertTrue(report.warning?.contains("nh5#c") == true)
    }

    @Test
    fun `honor with reported cards but no process heartbeat yet shows helpful guidance`() {
        val snap = InjectionStatusShared.InjectionStatusSnapshot(
            walletKind = WalletScope.kindOf(WalletScope.HONOR),
            walletPackage = WalletScope.HONOR,
            walletLabel = "荣耀钱包",
            moduleActivated = true,
            reportUpdatedAt = 1_700_000_000_000L,
            reportCardCount = 3,
            processes = emptyList(),
        )

        val report = InjectionStatusShared.describeSnapshot(snap)
        assertTrue(report.title.contains("3 张卡片"))
        assertTrue(report.summary.contains("荣耀钱包"))
    }

    @Test
    fun `oppo snapshot preserves original bridge and NfcCard diagnostics untouched`() {
        val oppoProc = EngineProcess(
            name = WalletScope.OPPO,
            isMain = true,
            armed = true,
            installedHooks = 12,
            attemptedHooks = 14,
            missed = emptyList(),
            classProbes = mapOf("NfcCard" to false, "CircleNetworkImageView" to true),
            heartbeatAgeMs = 3_000L,
            walletKind = WalletScope.kindOf(WalletScope.OPPO),
            walletPackage = WalletScope.OPPO,
        )
        val engine = OppoEngineStatus(
            rawJson = "{}",
            heartbeatAgeMs = 3_000L,
            hooks = 12,
            attempted = 14,
            observedModels = 7,
            reportedCards = 5,
            cardCount = 5,
            processName = WalletScope.OPPO,
            armed = true,
            processes = listOf(oppoProc),
            bridgeConnected = true,
            bridgePort = 47131,
            lastHelloProcess = WalletScope.OPPO,
        )
        val snap = InjectionStatusShared.InjectionStatusSnapshot(
            walletKind = WalletScope.kindOf(WalletScope.OPPO),
            walletPackage = WalletScope.OPPO,
            walletLabel = "欧加钱包",
            moduleActivated = true,
            reportCardCount = 5,
            engineStatus = engine,
            processes = listOf(oppoProc),
        )

        val report = InjectionStatusShared.describeSnapshot(snap)
        assertEquals("已注入并上报 5 张卡片", report.title)
        assertTrue(report.warning?.contains("NfcCard") == true)
        assertTrue(report.lines.any { it.label == "面板 bridge" && it.value == "已连接，端口 47131" })
    }

    @Test
    fun `filterProcessesForKind isolates honor and oppo processes cleanly`() {
        val h = honorProcess()
        val o = EngineProcess(
            name = WalletScope.OPPO,
            isMain = true,
            armed = true,
            installedHooks = 10,
            attemptedHooks = 10,
            missed = emptyList(),
            classProbes = emptyMap(),
            heartbeatAgeMs = 1_000L,
            walletKind = "",
            walletPackage = "",
        )
        val honorFiltered = InjectionStatusShared.filterProcessesForKind(listOf(h, o), WalletScope.kindOf(WalletScope.HONOR))
        val oppoFiltered = InjectionStatusShared.filterProcessesForKind(listOf(h, o), WalletScope.kindOf(WalletScope.OPPO))
        assertEquals(listOf(h), honorFiltered)
        assertEquals(listOf(o), oppoFiltered)
    }
}
