package com.cardpersonality.honor.ui

import com.cardpersonality.honor.data.CardInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared card-list helpers used by Miuix/COUI home screens and the data controller. */
/**
 * Round 22: wallet "add card" placeholders are reported like real cards on some OPPO builds
 * (name「添加卡」/ identity -1). Hide them defensively at the list layer too.
 */
internal fun isPlaceholderCard(card: CardInfo): Boolean {
    val identity = card.key.id.trim()
    if (identity.isEmpty() || identity == "-1") return true
    val name = card.name.trim()
    if (name.isEmpty()) return false
    return name == "添加" ||
        name == "添加卡" ||
        name == "添加交通卡" ||
        name == "添加门禁卡" ||
        name.contains("添加卡") ||
        name.contains("添加交通卡") ||
        name.contains("添加门禁卡")
}

internal fun formatTime(millis: Long): String {
    if (millis <= 0L) return ""
    return try {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
    } catch (_: Throwable) {
        ""
    }
}
