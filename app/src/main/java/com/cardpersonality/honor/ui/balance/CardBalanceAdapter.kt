package com.cardpersonality.honor.ui.balance

import com.cardpersonality.honor.data.CardBalance
import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.WalletScope
import java.util.Locale

/**
 * 面板侧（UI 层）统一的余额展示 adapter。
 *
 * Miuix / COUI 首页只调用 [balanceDisplayText]，不直接读取底层字段或拼接金额格式。
 * 以后有其它钱包支持余额时，只需新增/注册一个 [CardBalanceAdapter] 实现即可，UI 无需再动。
 */
interface CardBalanceAdapter {
    /** 读取该卡片可展示的余额 */
    fun balanceOf(card: CardInfo): CardBalance?

    /** 统一的余额展示文案 */
    fun displayText(balance: CardBalance): String
}

/** 通用实现：直接读取 App 侧规范化后的 [CardInfo.balance] 并按币种格式化 */
internal object NormalizedCardBalanceAdapter : CardBalanceAdapter {
    override fun balanceOf(card: CardInfo): CardBalance? =
        card.balance?.takeIf { it.amountCents > 0L }

    override fun displayText(balance: CardBalance): String {
        val amount = String.format(Locale.US, "%.2f", balance.amountCents / 100.0)
        val unit = when (balance.currencyCode.uppercase(Locale.ROOT)) {
            CardBalance.CURRENCY_CNY -> "元"
            else -> balance.currencyCode
        }
        return "当前余额：$amount $unit"
    }
}

object CardBalanceAdapters {
    /** 钱包种类 -> 展示 adapter */
    private val adapters: Map<String, CardBalanceAdapter> = mapOf(
        WalletScope.kindOf(WalletScope.OPPO) to NormalizedCardBalanceAdapter,
        WalletScope.kindOf(WalletScope.HONOR) to NormalizedCardBalanceAdapter,
        WalletScope.kindOf(WalletScope.XIAOMI) to NormalizedCardBalanceAdapter,
    )

    fun of(walletKind: String?): CardBalanceAdapter? = walletKind?.let { adapters[it] }

    fun ofCard(card: CardInfo): CardBalanceAdapter? = of(card.walletKind)
}

/** 首页卡片行的余额文案，没有可用余额时返回 null */
fun CardInfo.balanceDisplayText(): String? {
    if (walletKind.isBlank()) return null
    val adapter = CardBalanceAdapters.ofCard(this) ?: return null
    val balance = adapter.balanceOf(this) ?: return null
    return adapter.displayText(balance)
}
