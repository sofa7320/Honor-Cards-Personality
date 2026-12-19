package com.cardpersonality.honor.ui.editor

import com.cardpersonality.honor.FaceTypefaces
import com.cardpersonality.honor.data.StickerKind
import com.cardpersonality.honor.data.StickerSpec
import java.util.UUID

internal val STICKER_COLORS = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFF3482FF.toInt(),
    0xFFE94634.toInt(),
    0xFF34C759.toInt(),
    0xFFFFCC00.toInt(),
    0xFFFF8A00.toInt(),
    0xFFE6E6E6.toInt(),
)

/** 7 rainbow preset colours (红、橙、黄、绿、青、蓝、紫) for the custom colour bottom sheet. */
internal val RAINBOW_PRESET_COLORS = listOf(
    0xFFE94634.toInt(), // 红
    0xFFFF8A00.toInt(), // 橙
    0xFFFFCC00.toInt(), // 黄
    0xFF34C759.toInt(), // 绿
    0xFF30B0C7.toInt(), // 青
    0xFF3482FF.toInt(), // 蓝
    0xFFAF52DE.toInt(), // 紫
)

internal fun colorToHex(color: Int): String =
    if (((color ushr 24) and 0xFF) == 255) {
        String.format("#%06X", color and 0xFFFFFF)
    } else {
        String.format("#%08X", color)
    }

/**
 * Normalizes colour input so Chinese IMEs / pasted text also work:
 * full-width ＃／０-９／Ａ-Ｆ／ａ-ｆ are folded to ASCII, whitespace (incl. 全角空格) is removed.
 */
internal fun normalizeHexInput(text: String): String {
    val out = StringBuilder(text.length)
    for (ch in text) {
        when {
            ch == '#' || ch == '＃' || ch == '﹟' -> out.append('#')
            ch in '０'..'９' -> out.append('0' + (ch - '０'))
            ch in 'Ａ'..'Ｆ' -> out.append('A' + (ch - 'Ａ'))
            ch in 'ａ'..'ｆ' -> out.append('a' + (ch - 'ａ'))
            ch == '　' || ch.isWhitespace() -> Unit
            else -> out.append(ch)
        }
    }
    return out.toString()
}

internal fun parseHexColor(text: String): Int? {
    var hex = normalizeHexInput(text).trim()
    hex = hex.removePrefix("#").removePrefix("0x").removePrefix("0X")
    if (hex.length == 3) {
        hex = buildString {
            for (ch in hex) {
                append(ch)
                append(ch)
            }
        }
    }
    if (hex.length != 6 && hex.length != 8) return null
    if (!hex.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    return try {
        if (hex.length == 6) (0xFF000000L or hex.toLong(16)).toInt() else hex.toLong(16).toInt()
    } catch (_: Throwable) {
        null
    }
}

internal fun stickerFontSummary(spec: StickerSpec): String {
    if (!spec.customFontPath.isNullOrEmpty()) {
        return runCatching { java.io.File(spec.customFontPath).name + "（自定义）" }
            .getOrDefault("自定义字体（自定义）")
    }
    val family = spec.fontFamily
    if (family.isNullOrEmpty()) return "Sans Serif（西文，默认）"
    return FaceTypefaces.BUILT_IN_FAMILIES.firstOrNull { it.first == family }?.second ?: family
}

internal fun fontWeightLabel(weight: Int): String = when {
    weight <= 200 -> "极细 $weight"
    weight <= 300 -> "细 $weight"
    weight <= 400 -> "常规 $weight"
    weight <= 500 -> "中等 $weight"
    weight <= 600 -> "半粗 $weight"
    weight <= 700 -> "粗 $weight"
    weight <= 800 -> "特粗 $weight"
    else -> "极粗 $weight"
}

internal fun stickerDisplayName(spec: StickerSpec): String {
    val custom = spec.name?.takeIf { it.isNotBlank() }
    if (custom != null) return custom
    return if (spec.kind == StickerKind.TEXT) {
        spec.text.ifBlank { "（空文字）" }
    } else {
        "图片贴纸"
    }
}

internal fun newStickerId(): String = "s_" + UUID.randomUUID().toString().take(8)

internal fun List<StickerSpec>.update(id: String, block: (StickerSpec) -> StickerSpec): List<StickerSpec> =
    map { if (it.id == id) block(it) else it }

internal fun List<StickerSpec>.move(from: Int, to: Int): List<StickerSpec> {
    if (from == to || from !in indices || to !in indices) return this
    val list = toMutableList()
    val item = list.removeAt(from)
    list.add(to, item)
    return list
}
