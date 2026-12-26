package io.github.ohmynfccard.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportCardFilterTest {

    private fun card(
        type: String,
        id: String,
        wallet: String = WalletScope.OPPO,
        name: String = "测试卡",
    ) = CardInfo(
        key = CardKey(type, id),
        name = name,
        walletPackage = wallet,
        walletKind = WalletScope.kindOf(wallet),
    )

    @Test
    fun `oppo synthetic url cards are display-only`() {
        val theme = card("transit", "url:0a33fb8b0ff9b4d9892f1fef", name = "王者-孙悟空")
        assertTrue(ReportCardFilter.isDisplayOnly(theme))
        assertTrue(ReportCardFilter.excludeDisplayOnly(listOf(theme)).isEmpty())
    }

    @Test
    fun `oppo real aided cards are kept`() {
        val card = card("transit", "A00000060000010001000000FFFFFFFF", name = "交通A卡")
        assertFalse(ReportCardFilter.isDisplayOnly(card))
    }

    @Test
    fun `other wallets keep their own synthetic ids`() {
        val xiaomi = card("transit", "u_0123456789abcdef", wallet = WalletScope.XIAOMI)
        val honor = card("transit", "url:abc", wallet = WalletScope.HONOR)
        val other = card("transit", "url:abc", wallet = "com.example.wallet")
        assertFalse(ReportCardFilter.isDisplayOnly(xiaomi))
        assertFalse(ReportCardFilter.isDisplayOnly(honor))
        assertFalse(ReportCardFilter.isDisplayOnly(other))
    }
}
