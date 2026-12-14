package com.cardpersonality.honor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundBlurTest {

    @Test
    fun `uniform color image stays bit-exact after LUT 3-pass box blur`() {
        val w = 32
        val h = 20
        val color = 0xCC3482FF.toInt()
        val pixA = IntArray(w * h) { color }
        val pixB = IntArray(w * h)

        BackgroundBlur.blurPixelsInPlace(pixA, pixB, w, h, radius = 6)

        for (i in pixA.indices) {
            assertEquals("Pixel $i drifted on uniform color", color, pixA[i])
        }
    }

    @Test
    fun `center impulse spreads smoothly and symmetrically`() {
        val w = 21
        val h = 21
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val pixA = IntArray(w * h) { black }
        val pixB = IntArray(w * h)
        pixA[10 * w + 10] = white

        BackgroundBlur.blurPixelsInPlace(pixA, pixB, w, h, radius = 3)

        val centerR = (pixA[10 * w + 10] ushr 16) and 0xFF
        val neighborLeftR = (pixA[10 * w + 9] ushr 16) and 0xFF
        val neighborRightR = (pixA[10 * w + 11] ushr 16) and 0xFF
        val neighborTopR = (pixA[9 * w + 10] ushr 16) and 0xFF
        val neighborBottomR = (pixA[11 * w + 10] ushr 16) and 0xFF

        assertTrue("Center peak should soften: $centerR", centerR in 1..254)
        assertEquals(neighborLeftR, neighborRightR)
        assertEquals(neighborTopR, neighborBottomR)
        assertEquals(neighborLeftR, neighborTopR)
        assertTrue("Alpha channel must remain opaque", (pixA[10 * w + 10] ushr 24) == 0xFF)
    }
}
