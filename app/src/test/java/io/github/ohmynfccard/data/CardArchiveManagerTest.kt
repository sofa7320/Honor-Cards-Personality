package io.github.ohmynfccard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardArchiveManagerTest {

    @Test
    fun cardZipFileName_sanitizesTitleAndAppendsStamp() {
        val name = CardArchiveManager.cardZipFileName(
            key = CardKey("transit", "card-1"),
            title = "北京/地铁:卡*面?",
            stamp = "20261223-120000",
        )
        assertEquals("北京_地铁_卡_面__20261223-120000.zip", name)
    }

    @Test
    fun cardZipFileName_fallsBackToCardKeyWhenTitleBlank() {
        val name = CardArchiveManager.cardZipFileName(
            key = CardKey("transit", "123456"),
            title = "   ",
            stamp = "20261223-120000",
        )
        assertTrue(name.endsWith("_20261223-120000.zip"))
        assertFalse(name.contains(" "))
        assertFalse(name.contains(":"))
        assertFalse(name.startsWith("_"))
    }
}
