package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.data.CardTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Locks the r3 card-family mapping. The r2 code mapped the raw getter string and defaulted null to
 * transit, so `MifareCardInfo.getCardType()` = "MIFARE_ENTRANCE" was reported as a transit card and
 * bank / transit entities that never reached the getter hooks disappeared. Pure JVM.
 */
class XiaomiCardClassifierTest {

    @Test
    fun `mifare entrance getter value is a door access card not transit`() {
        assertEquals(
            CardTypes.ACCESS,
            XiaomiCardClassifier.classify(
                rawType = "MIFARE_ENTRANCE",
                className = "com.miui.tsmclient.entity.MifareCardInfo",
            ),
        )
    }

    @Test
    fun `bank card entity and raw code map to bank`() {
        assertEquals(
            CardTypes.BANK,
            XiaomiCardClassifier.classify("BANKCARD", "com.miui.tsmclient.entity.BankCardInfo"),
        )
        assertEquals(CardTypes.BANK, XiaomiCardClassifier.classify("QRBANKCARD", null))
        // Runtime predicate alone is enough even if the raw string is null.
        assertEquals(
            CardTypes.BANK,
            XiaomiCardClassifier.classify(null, "x.BankCardInfo", isBankCard = true),
        )
    }

    @Test
    fun `all known transit brand codes and transit entity classes map to transit`() {
        for (raw in listOf("SPTC", "SPTC_NEW", "SZT", "SZT_MOT", "LNT", "TRANSIT", "TRAFFIC")) {
            assertEquals("raw=$raw", CardTypes.TRANSIT, XiaomiCardClassifier.classify(raw, null))
        }
        for (cls in listOf(
            "com.miui.tsmclient.entity.PayableCardInfo",
            "com.miui.tsmclient.entity.FmshCardInfo",
            "com.miui.tsmclient.entity.SptcCardInfo",
            "com.miui.tsmclient.entity.CloudTransitCardInfo",
            "com.miui.tsmclient.entity.PayableCardInfo\$1",
        )) {
            assertEquals("class=$cls", CardTypes.TRANSIT, XiaomiCardClassifier.classify(null, cls))
        }
        // The wallet's own isTransCard() predicate is authoritative for any future transit brand.
        assertEquals(
            CardTypes.TRANSIT,
            XiaomiCardClassifier.classify("SOME_NEW_BRAND", "x.PayableCardInfo", isTransit = true),
        )
    }

    @Test
    fun `live entity predicates take precedence by card family`() {
        assertEquals(
            CardTypes.ACCESS,
            XiaomiCardClassifier.classify(null, "x.MifareCardInfo", isMifare = true),
        )
        assertEquals(
            CardTypes.ACCESS,
            XiaomiCardClassifier.classify(null, null, isMifare = true),
        )
        assertEquals(
            CardTypes.CARKEY,
            XiaomiCardClassifier.classify("BLECAR", "x.BLECarKeyInfo"),
        )
        assertEquals(
            CardTypes.CARKEY,
            XiaomiCardClassifier.classify(null, "x.CarKeyCardInfo", isCarKey = true),
        )
    }

    @Test
    fun `unknown or unmapped card is never silently reported as transit`() {
        // r2 regression: type == null fell through to CardTypes.TRANSIT inside identityFor().
        assertNull(XiaomiCardClassifier.classify(null, "com.miui.tsmclient.entity.UnknownCardInfo"))
        assertNull(XiaomiCardClassifier.classify("SOME_FUTURE_TYPE", null))
        assertNull(XiaomiCardClassifier.classify("DCEPCARD", "com.miui.tsmclient.entity.DCEPCardInfo"))
        assertNull(XiaomiCardClassifier.classify("EID", "com.miui.tsmclient.entity.EidCardInfo"))
        assertNull(XiaomiCardClassifier.classify(null, null))
    }
}
