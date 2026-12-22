package com.cardpersonality.honor.hook.balance

import com.cardpersonality.honor.data.CardBalance
import com.cardpersonality.honor.hook.Wallets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Xiaomi smart-card balance probing (小米智能卡 apk dex facts):
 * CardHolderCloudCardInfo.getBalance() Integer is CENTS (UI util w4.g divides by 100.0f);
 * CardItem.getBalance() String follows the unified dot rule (yuan with dot, cents without).
 */
class XiaomiBalanceExtractorTest {

    private class CloudCard(private val balance: Int) {
        fun getBalance(): Int = balance
    }

    private class CardItem(private val balance: String) {
        fun getBalance(): String = balance
    }

    private class DoorCard

    private val extractor = WalletBalanceExtractors.forWalletKind(Wallets.KIND_XIAOMI)

    @Test
    fun `xiaomi extractor is registered`() {
        assertNotNull(extractor)
    }

    @Test
    fun `integer cloud balance is cents`() {
        assertEquals(CardBalance(4160L), extractor!!.extract(CloudCard(4160)))
        assertNull(extractor.extract(CloudCard(0)))
        assertNull(extractor.extract(CloudCard(-1)))
    }

    @Test
    fun `string balance dot rule`() {
        assertEquals(CardBalance(4160L), extractor!!.extract(CardItem("41.60")))
        assertEquals(CardBalance(4160L), extractor.extract(CardItem("4160")))
        assertNull(extractor.extract(CardItem("")))
    }

    @Test
    fun `cards without balance concept return null`() {
        assertNull(extractor!!.extract(DoorCard()))
        assertNull(extractor.extract(null))
    }
}
