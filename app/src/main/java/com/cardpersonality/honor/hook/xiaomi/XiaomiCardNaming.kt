package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.data.CardTypes

/**
 * Pure-JVM display-name resolution for Xiaomi smart-card entities (r4).
 *
 * `BankCardInfo` inherits `mCardName`, which the wallet parses from the server `"title"` field and
 * defaults to the generic brand name `"Mi Pay"`. That is not the card's bank name. The wallet's own
 * `com.miui.tsmclient.appfunction.TSMCardFunctions.resolveCardName(CardInfo)` (bytecode verified,
 * dump-tsm1) does:
 *
 *   if (card instanceof BankCardInfo && !mBankName.isEmpty()) return mBankName;
 *   return mCardName ?: "";
 *
 * r4 mirrors that authoritative rule, with `mCardProductName` as a secondary bank-only fallback
 * before the generic title (so a card without `bank_name` still shows a meaningful product name
 * instead of "Mi Pay"). Non-bank cards keep their existing getter-resolved name unchanged.
 */
internal object XiaomiCardNaming {

    fun displayName(
        type: String?,
        rawCardName: String?,
        bankName: String? = null,
        bankProductName: String? = null,
    ): String {
        val raw = rawCardName?.trim().orEmpty()
        if (type != CardTypes.BANK) return raw
        val bank = bankName?.trim().orEmpty()
        if (bank.isNotEmpty()) return bank
        val product = bankProductName?.trim().orEmpty()
        if (product.isNotEmpty()) return product
        return raw
    }
}
