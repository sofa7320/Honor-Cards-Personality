package com.cardpersonality.honor.hook.balance

import com.cardpersonality.honor.data.CardBalance
import com.cardpersonality.honor.hook.Wallets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Honor balance probing (wallet 11.0.4.300 dex facts), all card families with a balance reading:
 * TransitCard/CampusCard getBalance() Int and TransitCardSummaryDto Long are CENTS
 * (wallet UI formats via iu.i -> h8c.v flags=14: /100, scale 2, HALF_UP); -9999 is the
 * wallet's invalid sentinel. String balances follow the unified dot rule.
 */
class HonorBalanceExtractorTest {

    class TransitCard(private val balance: Int) {
        fun getBalance(): Int = balance
    }

    class TransitCardSummaryDto(private val balance: Long) {
        fun getBalance(): Long = balance
    }

    class AccessCard(private val balance: Int) {
        fun getBalance(): Int = balance
    }

    /** Same simple name as the wallet model but no getters: exercises the field fallback. */
    object FieldOnlyStub {
        class TransitCard {
            @JvmField var balance: Int = 7860
        }
    }

    private val extractor = WalletBalanceExtractors.forWalletKind(Wallets.KIND_HONOR)

    @Test
    fun `honor extractor is registered`() {
        assertNotNull(extractor)
    }

    @Test
    fun `transit int balance is cents`() {
        assertEquals(CardBalance(1234L), extractor!!.extract(TransitCard(1234)))
        assertEquals(CardBalance(7860L), extractor.extract(TransitCard(7860)))
    }

    @Test
    fun `summary long balance is cents`() {
        assertEquals(CardBalance(5000L), extractor!!.extract(TransitCardSummaryDto(5000L)))
    }

    @Test
    fun `field-only bean falls back to balance field`() {
        assertEquals(CardBalance(7860L), extractor!!.extract(FieldOnlyStub.TransitCard()))
    }

    @Test
    fun `non-positive and sentinel balances are rejected`() {
        assertNull(extractor!!.extract(TransitCard(0)))
        assertNull(extractor.extract(TransitCard(-9999)))
        assertNull(extractor.extract(TransitCard(-5)))
        assertNull(extractor.extract(TransitCardSummaryDto(0L)))
    }

    @Test
    fun `any card model with a balance reading is extracted (no family gate)`() {
        assertEquals(CardBalance(1234L), extractor!!.extract(AccessCard(1234)))
        assertEquals(CardBalance(2000L), extractor.extract(CampusCard(2000)))
    }

    @Test
    fun `models without balance getters return null`() {
        assertNull(extractor!!.extract(null))
        assertNull(extractor.extract("not a card"))
        assertNull(extractor.extract(NoBalanceCard()))
    }

    @Test
    fun `string balances follow the dot rule (yuan with dot, cents without)`() {
        assertEquals(CardBalance(4160L), extractor!!.extract(StringBalanceCard("41.60")))
        assertEquals(CardBalance(4160L), extractor.extract(StringBalanceCard("4160")))
        assertNull(extractor.extract(StringBalanceCard("")))
        assertNull(extractor.extract(StringBalanceCard("--")))
    }

    private class CampusCard(private val balance: Int) {
        fun getBalance(): Int = balance
    }

    private class NoBalanceCard

    private class StringBalanceCard(private val balance: String) {
        fun getBalance(): String = balance
    }
}
