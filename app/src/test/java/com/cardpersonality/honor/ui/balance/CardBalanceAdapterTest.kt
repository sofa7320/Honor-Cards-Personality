package com.cardpersonality.honor.ui.balance

import com.cardpersonality.honor.data.CardBalance
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.data.WalletScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardBalanceAdapterTest {

    private fun card(
        walletPackage: String,
        type: String = CardTypes.TRANSIT,
        balance: CardBalance? = null,
    ): CardInfo = CardInfo(
        key = CardKey(type, "card_1"),
        name = "测试卡",
        walletPackage = walletPackage,
        walletKind = WalletScope.kindOf(walletPackage),
        balance = balance,
    )

    @Test
    fun `all three wallet families format CNY balance consistently with OPPO`() {
        val expected = "当前余额：82.00 元"
        assertEquals(expected, card(WalletScope.OPPO, balance = CardBalance(8200L)).balanceDisplayText())
        assertEquals(expected, card(WalletScope.HONOR, balance = CardBalance(8200L)).balanceDisplayText())
        assertEquals(expected, card(WalletScope.XIAOMI, balance = CardBalance(8200L)).balanceDisplayText())
    }

    @Test
    fun `fractional cents are formatted to two decimal places`() {
        assertEquals(
            "当前余额：41.60 元",
            card(WalletScope.HONOR, balance = CardBalance(4160L)).balanceDisplayText(),
        )
        assertEquals(
            "当前余额：6.00 元",
            card(WalletScope.XIAOMI, balance = CardBalance(600L)).balanceDisplayText(),
        )
    }

    @Test
    fun `cards without positive balance return null so UI falls back to card type`() {
        assertNull(card(WalletScope.HONOR, type = CardTypes.TRANSIT, balance = null).balanceDisplayText())
        assertNull(card(WalletScope.HONOR, type = CardTypes.ACCESS, balance = null).balanceDisplayText())
        assertNull(card(WalletScope.XIAOMI, type = CardTypes.TRANSIT, balance = CardBalance(0L)).balanceDisplayText())
        assertNull(card(WalletScope.OPPO, type = CardTypes.TRANSIT, balance = CardBalance(-100L)).balanceDisplayText())
    }

    @Test
    fun `non-CNY currency keeps currency code as unit`() {
        assertEquals(
            "当前余额：12.50 HKD",
            card(WalletScope.HONOR, balance = CardBalance(1250L, "HKD")).balanceDisplayText(),
        )
    }
}
