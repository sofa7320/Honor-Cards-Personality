package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.data.CardTypes

/**
 * Pure-JVM card-family classifier for Xiaomi smart-card entities (`com.miui.tsmclient` 26.10.09.4.f).
 *
 * Why this exists (r3, 2026-12-14): r2 only looked at a getter string and silently defaulted every
 * unmapped value to `transit`. In this wallet:
 *  - `MifareCardInfo.getCardType()` is `"MIFARE_ENTRANCE"` (a door-access card) — it was reported
 *    as a transit card;
 *  - transit cards (`PayableCardInfo` and its subclasses) use many brand codes (`SPTC`, `SZT`, …)
 *    and r2 mapped none of them;
 *  - bank/transit card art is read from fields by the list adapters instead of the hooked getters,
 *    so those cards never reached the classifier at all (fixed in the engine's binding-context
 *    hooks, not here).
 *
 * The classifier therefore prefers the wallet's own type predicates (`isBankCard()`,
 * `isMiFareCard()`, `isTransCard()`, …), then the runtime entity class, and only then the raw
 * `mCardType` string. An unknown card returns `null`: there is deliberately **no** default
 * `transit` fallback — mislabelling a card is worse than not listing it in the panel.
 */
internal object XiaomiCardClassifier {

    private val BANK_RAW = setOf("BANKCARD", "QRBANKCARD", "BANK", "CREDIT", "DEBIT")
    private val ACCESS_RAW = setOf("MIFARE_ENTRANCE", "MIFARE", "DOOR", "ACCESS", "DOORCARD")
    private val CARKEY_RAW = setOf(
        "BLECAR", "DIGITALKEY", "ICCOADIGITALKEY", "TRADITIONALCARKEYCARD", "CARKEY",
    )
    private val TRANSIT_RAW = setOf(
        "SPTC", "SPTC_NEW", "SZT", "SZT_MOT", "LNT", "TRANSIT", "TRANSCARD",
        "TRANS_CARD", "BUS", "METRO", "TRAFFIC",
    )

    private val BANK_CLASSES = setOf("BankCardInfo", "QrBankCardInfo")
    private val ACCESS_CLASSES = setOf("MifareCardInfo")
    private val CARKEY_CLASSES = setOf(
        "BLECarKeyInfo", "CarKeyCardInfo", "ICCOACarKeyCardInfo", "ProprietaryCarKeyCardInfo",
    )
    private val TRANSIT_CLASSES = setOf(
        "PayableCardInfo", "FmshCardInfo", "SptcCardInfo", "CloudTransitCardInfo",
    )

    /**
     * @param rawType value returned by the entity's `getCardType()` (may be null/blank)
     * @param className runtime class name, obfuscated or not (outer class name is used)
     * @param isBankCard result of `isBankCard()`
     * @param isMifare result of `isMiFareCard()`
     * @param isTransit result of `isTransCard()`
     * @param isCarKey any of the car-key predicates returned true
     * @return one of [CardTypes] or `null` when the family cannot be established.
     */
    fun classify(
        rawType: String?,
        className: String?,
        isBankCard: Boolean = false,
        isMifare: Boolean = false,
        isTransit: Boolean = false,
        isCarKey: Boolean = false,
    ): String? {
        val raw = rawType?.trim()?.uppercase().orEmpty()
        val simple = outerSimpleName(className)

        // Predicates are the wallet's own ground truth for the live entity.
        if (isBankCard) return CardTypes.BANK
        if (isMifare) return CardTypes.ACCESS
        if (isCarKey) return CardTypes.CARKEY
        if (isTransit) return CardTypes.TRANSIT

        // Runtime class hierarchy fallback (also lets pure-JVM tests cover the entity shapes).
        if (simple in BANK_CLASSES) return CardTypes.BANK
        if (simple in ACCESS_CLASSES) return CardTypes.ACCESS
        if (simple in CARKEY_CLASSES) return CardTypes.CARKEY
        if (simple in TRANSIT_CLASSES) return CardTypes.TRANSIT

        // Raw `mCardType` fallback.
        return when {
            raw in BANK_RAW || raw.contains("BANK") -> CardTypes.BANK
            raw in ACCESS_RAW || raw.contains("MIFARE") || raw.contains("DOOR") ||
                raw.contains("ACCESS") -> CardTypes.ACCESS
            raw in CARKEY_RAW || raw.contains("CARKEY") -> CardTypes.CARKEY
            raw in TRANSIT_RAW || raw.contains("TRANSIT") || raw.contains("TRAFFIC") ->
                CardTypes.TRANSIT
            else -> null
        }
    }

    /** `com.x.Outer$Inner` → `Outer` (anonymous/lambda subclasses fall back to their outer class). */
    private fun outerSimpleName(className: String?): String {
        if (className.isNullOrBlank()) return ""
        val simple = className.substringAfterLast('.')
        return simple.substringBefore('$')
    }
}
