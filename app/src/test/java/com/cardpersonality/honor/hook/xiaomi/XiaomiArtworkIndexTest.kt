package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.data.CardTypes
import com.cardpersonality.honor.hook.CardIdentity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression lock for independent-review B1: a URL may be the shared default artwork of several
 * installed cards. The r3 index must retain every distinct live card, allow provisional u_→m_
 * cleanup without touching other real cards, and stay correct under concurrent binders.
 */
class XiaomiArtworkIndexTest {

    private val sharedUrl = "https://did-cdn.pay.xiaomi.com/mfc/download/NextPay/shared-default-art"
    private val keys = listOf(sharedUrl, sharedUrl + "?normalized=1")

    private fun id(type: String, rawId: String, name: String = "card") =
        CardIdentity(type = type, id = rawId, name = name)

    @Test
    fun `two transit cards sharing one default artwork url are both retained`() {
        val index = XiaomiArtworkIndex()
        val cardA = id(CardTypes.TRANSIT, "m_AID_A", "一卡通 A")
        val cardB = id(CardTypes.TRANSIT, "m_AID_B", "一卡通 B")
        index.add(keys, cardA)
        index.add(keys, cardB)
        val owners = index.owners(keys)
        assertEquals(listOf("m_AID_A", "m_AID_B"), owners.map { it.id })
        // Re-observing A on every scroll must not drop B or duplicate A.
        repeat(5) { index.add(keys, cardA) }
        assertEquals(listOf("m_AID_A", "m_AID_B"), index.owners(keys).map { it.id })
        assertEquals(2, index.aliasSlotCount())
    }

    @Test
    fun `re-observing the same card refreshes its entry in place`() {
        val index = XiaomiArtworkIndex()
        index.add(keys, id(CardTypes.BANK, "m_BANK1", name = ""))
        index.add(keys, id(CardTypes.BANK, "m_BANK1", name = "ICBC 银行卡"))
        val owners = index.owners(keys)
        assertEquals(1, owners.size)
        assertEquals("ICBC 银行卡", owners.single().name)
    }

    @Test
    fun `real live ids sharing the url are never pruned as provisional`() {
        val index = XiaomiArtworkIndex()
        val bankA = id(CardTypes.TRANSIT, "m_AID_A", "A")
        val bankB = id(CardTypes.TRANSIT, "m_AID_B", "B")
        index.add(keys, bankA)
        index.add(keys, bankB)
        // A third real card arriving must not remove A or B.
        assertTrue(index.pruneProvisional(keys, id(CardTypes.TRANSIT, "m_AID_C", "C")).isEmpty())
        assertEquals(listOf("m_AID_A", "m_AID_B"), index.owners(keys).map { it.id })
    }

    @Test
    fun `provisional u-hash of same family is replaced by live m-id without touching other families`() {
        val index = XiaomiArtworkIndex()
        val provisional = id(CardTypes.ACCESS, "u_81a49cbacba69f4d", "宿舍")
        val otherFamily = id(CardTypes.TRANSIT, "m_TRANSIT1", "一卡通")
        val realDoor = id(CardTypes.ACCESS, "m_C6001234", "宿舍")
        index.add(keys, provisional)
        index.add(keys, otherFamily)
        val removed = index.pruneProvisional(keys, realDoor)
        assertEquals(listOf("u_81a49cbacba69f4d"), removed.map { it.id })
        index.add(keys, realDoor)
        assertEquals(listOf("m_TRANSIT1", "m_C6001234"), index.owners(keys).map { it.id })
        // A URL-only fallback identity (u_) never prunes anything.
        assertTrue(index.pruneProvisional(keys, id(CardTypes.ACCESS, "u_something")).isEmpty())
        assertFalse(index.owners(keys).any { it.id == "u_81a49cbacba69f4d" })
    }

    @Test
    fun `concurrent binders for distinct cards on one url do not lose or merge owners`() {
        val index = XiaomiArtworkIndex()
        val n = 8
        val pool = Executors.newFixedThreadPool(n)
        val start = CountDownLatch(1)
        val done = CountDownLatch(n)
        try {
            repeat(n) { i ->
                pool.execute {
                    try {
                        start.await()
                        repeat(100) { round ->
                            index.add(keys, id(CardTypes.TRANSIT, "m_AID_$i", "卡 $i v$round"))
                        }
                    } finally {
                        done.countDown()
                    }
                }
            }
            start.countDown()
            assertTrue(done.await(10, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        val owners = index.owners(keys)
        assertEquals(n, owners.size)
        assertEquals((0 until n).map { "m_AID_$it" }.toSet(), owners.map { it.id }.toSet())
    }
}
