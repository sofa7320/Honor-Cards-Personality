package io.github.ohmynfccard.hook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** r20: the self-collect filter must keep only module-related lines and cap the tail. */
class LspLogCollectorTest {

    @Test
    fun `keeps module lines and drops foreign ones`() {
        val lines = listOf(
            "12-16 22:20:06.100 11401 11401 I LSPosedFramework: (com.finshell.wallet)[io.github.ohmynfccard,OhMyNfcCard,1,0,1] OH_MY_NFC_CARD XPOSED102_ALIVE",
            "12-16 22:20:06.200 19168 19168 I LSPosedFramework: (system)[io.github.chimio.inxlocker,IntentAnalyzer,2,0,1] Intent extras: null",
            "12-16 22:20:06.300 11401 11401 I OH_MY_NFC_CARD: OPPO engine r19: armed=true",
            "12-16 22:20:06.400 11401 11401 I LSPosedFramework: (com.finshell.wallet)[com.crrashh.opcardcustomizer,OpCardCustomizer,3,0,1] hook 完成 26/26",
            "12-16 22:20:06.500 11401 11401 W SomeOtherTag: unrelated wallet line",
        )
        val kept = LspLogCollector.filterLines(lines, 100)
        assertEquals(2, kept.size)
        assertTrue(kept[0].contains("XPOSED102_ALIVE"))
        assertTrue(kept[1].contains("OPPO engine r19"))
    }

    @Test
    fun `caps to the last maxLines`() {
        val lines = (1..50).map { "12-16 22:20:06.100 1 1 I OH_MY_NFC_CARD: line $it" }
        val kept = LspLogCollector.filterLines(lines, 10)
        assertEquals(10, kept.size)
        assertTrue(kept.last().endsWith("line 50"))
        assertTrue(kept.first().endsWith("line 41"))
    }

    @Test
    fun `empty input yields empty output`() {
        assertEquals(emptyList<String>(), LspLogCollector.filterLines(emptyList(), 10))
    }
}
