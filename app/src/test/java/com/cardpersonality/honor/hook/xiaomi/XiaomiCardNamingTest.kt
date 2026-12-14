package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.data.CardTypes
import org.junit.Assert.assertEquals
import org.junit.Test

/** Locks r4: bank cards use the wallet's official BankCardInfo.mBankName display rule. */
class XiaomiCardNamingTest {

    @Test
    fun `bank card shows bank name instead of generic Mi Pay title`() {
        assertEquals(
            "中国工商银行",
            XiaomiCardNaming.displayName(
                type = CardTypes.BANK,
                rawCardName = "Mi Pay",
                bankName = "中国工商银行",
                bankProductName = "工银信用卡",
            ),
        )
    }

    @Test
    fun `bank card falls back to bank product name before generic title`() {
        assertEquals(
            "工银信用卡",
            XiaomiCardNaming.displayName(CardTypes.BANK, "Mi Pay", "", "工银信用卡"),
        )
        assertEquals("工银信用卡", XiaomiCardNaming.displayName(CardTypes.BANK, "Mi Pay", "  ", " 工银信用卡 "))
    }

    @Test
    fun `bank card uses raw title only when both bank fields are absent`() {
        assertEquals("Mi Pay", XiaomiCardNaming.displayName(CardTypes.BANK, "Mi Pay", null, null))
        assertEquals("我的卡", XiaomiCardNaming.displayName(CardTypes.BANK, " 我的卡 ", "", ""))
        assertEquals("", XiaomiCardNaming.displayName(CardTypes.BANK, null, null, null))
    }

    @Test
    fun `non-bank card names are never replaced by bank fields`() {
        assertEquals(
            "宿舍",
            XiaomiCardNaming.displayName(CardTypes.ACCESS, "宿舍", "不应使用", "也不应使用"),
        )
        assertEquals(
            "京津冀互联互通卡",
            XiaomiCardNaming.displayName(CardTypes.TRANSIT, " 京津冀互联互通卡 ", "中国工商银行", null),
        )
        assertEquals("Mi Pay", XiaomiCardNaming.displayName(null, "Mi Pay", "中国工商银行", null))
    }
}
