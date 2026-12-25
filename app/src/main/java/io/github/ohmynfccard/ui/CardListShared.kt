package io.github.ohmynfccard.ui

import io.github.ohmynfccard.data.CardInfo
import io.github.ohmynfccard.data.CardTypes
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

/** One card-family section as displayed on Home (known families first, unknown appended). */
internal data class CardTypeGroup(
    val type: String,
    val cards: List<CardInfo>,
)

internal fun groupCardsForDisplay(cards: List<CardInfo>): List<CardTypeGroup> {
    val grouped = cards.groupBy { it.type }
    val orderedTypes = CardTypes.ALL + grouped.keys.filter { it !in CardTypes.ALL }
    return orderedTypes.mapNotNull { type ->
        grouped[type]?.takeIf { it.isNotEmpty() }?.let { CardTypeGroup(type, it) }
    }
}

/** Home empty-state guidance shared by Miuix and COUI layouts. */
internal data class HomeEmptyStateCopy(
    val hint: String,
    val showInstallHint: Boolean,
)

internal fun homeEmptyStateCopy(
    oppoDetected: Boolean,
    xiaomiDetected: Boolean,
    walletPackagesText: String,
): HomeEmptyStateCopy {
    val hint = when {
        oppoDetected -> "请打开“钱包”的“卡包”页后返回本页刷新"
        xiaomiDetected -> "请打开“小米智能卡”后返回本页刷新"
        else -> "请打开“荣耀钱包”后返回本页刷新"
    }
    return HomeEmptyStateCopy(
        hint = hint,
        showInstallHint = walletPackagesText.contains("未检测到"),
    )
}

/** Activation / hook-report state shown by the Home status card. */
internal enum class HomeActivationState {
    /** No LSPosed XposedService bound: module disabled or wallet scope unchecked. */
    INACTIVE,

    /** Service connected, first report read still in flight: neither success nor error yet. */
    LOADING,

    /** Service connected but no hook report has been received yet. */
    COMMUNICATION_ERROR,

    /** Hook reported but no cards recognized yet. */
    NO_CARDS,

    /** Hook reported and cards recognized. */
    READY,
}

internal fun homeActivationState(
    moduleActivated: Boolean,
    reportUpdatedAt: Long,
    cardCount: Int,
    loading: Boolean = false,
): HomeActivationState = when {
    !moduleActivated -> HomeActivationState.INACTIVE
    reportUpdatedAt <= 0L -> if (loading) HomeActivationState.LOADING
    else HomeActivationState.COMMUNICATION_ERROR
    cardCount <= 0 -> HomeActivationState.NO_CARDS
    else -> HomeActivationState.READY
}
