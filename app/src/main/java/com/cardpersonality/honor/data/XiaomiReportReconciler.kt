package com.cardpersonality.honor.data

/**
 * Pure identification of a Xiaomi card report entry that was mislabelled by the r2 hook and is now
 * corrected by r3. Kept separate from Android storage IO so plain-JVM tests can lock the rule.
 */
internal object XiaomiReportReconciler {

    /**
     * True when [previous] is the same installed Xiaomi card as [incoming] but stored under a stale
     * r2 record that r3 supersedes.
     *
     * Two cases:
     *  1. **Wrong family**: r2 reported `MifareCardInfo` ("MIFARE_ENTRANCE") as `transit`; r3
     *     reports `access`.
     *  2. **Provisional identity**: r2/r3-fallback identified a card by normalized-URL hash
     *     (`u_…`); r3 now has the live `CardInfo.getCardId()` (`m_…`), possibly for the SAME family
     *     (e.g. a transit card already recognized by r2). The old entry and its user config must
     *     move to the new key or it becomes a ghost duplicate with orphaned customization.
     *
     * The stable link is the wallet's original artwork URL plus either the same identity or the
     * same display name. A plain same-family report without `u_… → m_…` is not stale. Only Xiaomi
     * entries can be reconciled here.
     */
    fun isReclassifiedXiaomi(previous: CardInfo, incoming: CardInfo): Boolean {
        if (!WalletScope.isXiaomi(incoming.walletPackage)) return false
        if (previous.walletPackage != incoming.walletPackage) return false
        val provisionalToReal = previous.key.id.startsWith("u_") && incoming.key.id.startsWith("m_")
        if (previous.type == incoming.type && !provisionalToReal) return false
        val faceUrl = incoming.faceUrl
        if (faceUrl.isNullOrBlank() || previous.faceUrl != faceUrl) return false
        return previous.key.id == incoming.key.id || previous.name == incoming.name
    }
}
