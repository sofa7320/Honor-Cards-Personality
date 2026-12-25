package io.github.ohmynfccard.ui.balance

import io.github.ohmynfccard.data.CardBalance
import io.github.ohmynfccard.data.CardInfo
import io.github.ohmynfccard.data.WalletScope
import java.util.Locale

/**
 * UI 层余额 adapter
 *
 * Miuix / COUI 首页只调用 [balanceDisplayText]，不直接读取底层字段或拼接金额格式
 */
interface CardBalanceAdapter {
    /** 读取该卡片可展示的余额 */
    fun balanceOf(card: CardInfo): CardBalance?

    /** 统一的余额展示文案 */
    fun displayText(balance: CardBalance): String
}

/** 通用余额读取 CardInfo.balance */
internal object NormalizedCardBalanceAdapter : CardBalanceAdapter {
    override fun balanceOf(card: CardInfo): CardBalance? =
        card.balance?.takeIf { it.amountCents > 0L }

    override fun displayText(balance: CardBalance): String {
        val amount = String.format(Locale.US, "%.2f", balance.amountCents / 100.0)
        val unit = when (balance.currencyCode.uppercase(Locale.ROOT)) {
            CardBalance.CURRENCY_CNY -> "元"
            else -> balance.currencyCode
        }
        return "余额：$amount $unit"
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
