package com.cardpersonality.honor.ui.editor

import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorLogicTest {

    @Test
    fun normalizeHexInput_foldsFullWidthAndDropsWhitespace() {
        assertEquals("#FFAA00", normalizeHexInput(" ＃ＦＦＡＡ００ "))
        assertEquals("#a1b2c3", normalizeHexInput("　#a1 b2\tc3"))
    }

    @Test
    fun parseHexColor_acceptsShortAndLongForms() {
        assertEquals(0xFFFFFFFF.toInt(), parseHexColor("#fff"))
        assertEquals(0x80FF0000.toInt(), parseHexColor("80ff0000"))
        assertEquals(0xFF112233.toInt(), parseHexColor("0x112233"))
        assertEquals(0xFF112233.toInt(), parseHexColor("＃１１２２３３"))
        assertNull(parseHexColor("#12"))
        assertNull(parseHexColor("#GGGGGG"))
    }

    @Test
    fun colorToHex_formatsOpaqueAndTranslucentColors() {
        assertEquals("#112233", colorToHex(0xFF112233.toInt()))
        assertEquals("#80112233", colorToHex(0x80112233.toInt()))
    }

    @Test
    fun stickerDisplayName_prefersCustomNameThenContent() {
        val text = StickerSpec(id = "a", kind = StickerKind.TEXT, text = "你好")
        assertEquals("你好", stickerDisplayName(text))
        assertEquals("自定义", stickerDisplayName(text.copy(name = "自定义")))
        assertEquals("（空文字）", stickerDisplayName(text.copy(text = "  ")))
        val image = StickerSpec(id = "b", kind = StickerKind.IMAGE, imagePath = "/tmp/x.png")
        assertEquals("图片贴纸", stickerDisplayName(image))
    }

    @Test
    fun fontWeightLabel_bucketsWeights() {
        assertEquals("极细 200", fontWeightLabel(200))
        assertEquals("常规 400", fontWeightLabel(400))
        assertEquals("极粗 900", fontWeightLabel(900))
    }

    @Test
    fun stickerListUpdate_replacesOnlyMatchingId() {
        val list = listOf(
            StickerSpec(id = "a", kind = StickerKind.TEXT, text = "a"),
            StickerSpec(id = "b", kind = StickerKind.TEXT, text = "b"),
        )
        val updated = list.update("b") { it.copy(text = "B") }
        assertEquals(listOf("a", "B"), updated.map { it.text })
    }

    @Test
    fun stickerListMove_handlesValidAndInvalidIndexes() {
        val list = listOf("a", "b", "c").map { StickerSpec(id = it, kind = StickerKind.TEXT, text = it) }
        assertEquals(listOf("b", "c", "a"), list.move(0, 2).map { it.id })
        assertEquals(listOf("a", "c", "b"), list.move(2, 1).map { it.id })
        assertEquals(list.map { it.id }, list.move(0, 0).map { it.id })
        assertEquals(list.map { it.id }, list.move(-1, 1).map { it.id })
        assertEquals(list.map { it.id }, list.move(0, 9).map { it.id })
    }
}
