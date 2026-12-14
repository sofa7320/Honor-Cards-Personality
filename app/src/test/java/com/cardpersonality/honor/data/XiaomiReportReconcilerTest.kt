package com.cardpersonality.honor.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks the r3 stale-entry reconciliation for the real r2 → r3 Xiaomi mislabelling. */
class XiaomiReportReconcilerTest {

    private val doorUrl = "https://cnbj1.fds.api.xiaomi.com/door-card-img/door_card_2.0/%E5%B0%8F%E5%8C%BA.png"

    private fun card(
        type: String,
        id: String,
        name: String = "宿舍",
        faceUrl: String? = doorUrl,
        wallet: String = WalletScope.XIAOMI,
        kind: String = "xiaomi",
    ) = CardInfo(
        key = CardKey(type, id),
        name = name,
        faceUrl = faceUrl,
        walletPackage = wallet,
        walletKind = kind,
    )

    @Test
    fun `r2 transit u-hash entry is reconciled by r3 access m-id report`() {
        val r2 = card("transit", "u_81a49cbacba69f4d")
        val r3 = card("access", "m_C6001234")
        assertTrue(XiaomiReportReconciler.isReclassifiedXiaomi(r2, r3))
        // Storage keys really move: old scoped transit key → corrected scoped access key.
        assertTrue(r2.scopedFileKey() == "com.miui.tsmclient|transit:u_81a49cbacba69f4d")
        assertTrue(r3.scopedFileKey() == "com.miui.tsmclient|access:m_C6001234")
    }

    @Test
    fun `same type is never treated as a stale reclassification`() {
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(card("access", "m_1"), card("access", "m_2")))
        // u_… → u_… is not a provisional-to-real upgrade either (both lack a live id).
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(card("transit", "u_a"), card("transit", "u_b")))
    }

    @Test
    fun `same family provisional u-hash entry is superseded by live m-id`() {
        // r2 already recognized some transit cards via getCardArt as transit:u_<hash> and the user
        // may have customized them. r3 reports transit:m_<aid>; the old entry must be reconciled.
        val r2 = card("transit", "u_0123456789abcdef", name = "市政交通一卡通")
        val r3 = card("transit", "m_A000000632010101", name = "市政交通一卡通")
        assertTrue(XiaomiReportReconciler.isReclassifiedXiaomi(r2, r3))
        // A renamed provisional entry with a different name is not linked by the name fallback.
        val renamed = card("transit", "m_A000000632010101", name = "新名字")
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(r2, renamed))
    }

    @Test
    fun `different wallet or non-Xiaomi wallet is out of scope`() {
        val r2 = card("transit", "u_old")
        val oppo = card("access", "u_new", wallet = WalletScope.OPPO, kind = "oppo")
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(r2, oppo))
        val honor = card("access", "u_new", wallet = WalletScope.HONOR, kind = "honor")
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(card("transit", "u_old", wallet = WalletScope.HONOR, kind = "honor"), honor))
    }

    @Test
    fun `missing or different original face url cannot link two cards`() {
        assertFalse(XiaomiReportReconciler.isReclassifiedXiaomi(card("transit", "u_old", faceUrl = null), card("access", "m_new", faceUrl = null)))
        assertFalse(
            XiaomiReportReconciler.isReclassifiedXiaomi(
                card("transit", "u_old", faceUrl = doorUrl),
                card("access", "m_new", faceUrl = doorUrl + "?v=2"),
            ),
        )
    }

    @Test
    fun `same face url with different name needs same id to reconcile`() {
        assertFalse(
            XiaomiReportReconciler.isReclassifiedXiaomi(
                card("transit", "u_old", name = "旧宿舍"),
                card("access", "m_new", name = "新宿舍"),
            ),
        )
        assertTrue(
            XiaomiReportReconciler.isReclassifiedXiaomi(
                card("transit", "m_C600", name = "旧宿舍"),
                card("access", "m_C600", name = "宿舍"),
            ),
        )
    }
}
