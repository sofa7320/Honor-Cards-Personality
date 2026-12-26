package io.github.ohmynfccard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportSnapshotReplaceTest {

    private fun card(
        type: String,
        id: String,
        wallet: String = WalletScope.OPPO,
    ) = CardInfo(
        key = CardKey(type, id),
        name = id,
        walletPackage = wallet,
        walletKind = WalletScope.kindOf(wallet),
    )

    @Test
    fun `full snapshot removes cards absent from same wallet only`() {
        val kept = card("transit", "A00000060000010001000000FFFFFFFF")
        val removed = card("transit", "1485")
        val bank = card("bank", "6200000000000070")
        val xiaomi = card("transit", "u_123", wallet = WalletScope.XIAOMI)
        val existing = listOf(kept, removed, bank, xiaomi)
            .associateBy { it.scopedFileKey() }

        val incoming = listOf(kept, bank, xiaomi)
            .map { it.scopedFileKey() }
            .toSet()
        val result = removedKeysForFullSnapshot(existing, incoming, WalletScope.OPPO)

        assertEquals(listOf(removed.scopedFileKey()), result)
    }

    @Test
    fun `empty full snapshot removes all cards of that wallet`() {
        val oppo = card("transit", "1485")
        val honor = card("transit", "A000000", wallet = WalletScope.HONOR)
        val existing = listOf(oppo, honor).associateBy { it.scopedFileKey() }

        val result = removedKeysForFullSnapshot(existing, emptySet(), WalletScope.OPPO)

        assertEquals(listOf(oppo.scopedFileKey()), result)
        assertTrue(result.none { it == honor.scopedFileKey() })
    }
}
