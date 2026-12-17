package com.cardpersonality.honor.data

import org.json.JSONObject

/**
 * 统一的卡片余额模型（跨 hook 钱包进程与面板 App 共用）。
 *
 * 金额始终用最小货币单位（分）保存，避免把格式化字符串当作数据；展示文本由 UI 侧
 * `CardBalanceAdapter` 统一生成。以后接入新钱包时只需要在 hook 侧提供提取器并按此结构上报。
 */
data class CardBalance(
    val amountCents: Long,
    val currencyCode: String = CURRENCY_CNY,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("amountCents", amountCents)
        .put("currencyCode", currencyCode)

    companion object {
        const val CURRENCY_CNY = "CNY"
        private const val KEY_AMOUNT_CENTS = "amountCents"
        private const val KEY_CURRENCY = "currencyCode"

        /** 解析规范化后的余额对象；未上报、金额非正或结构不合法时返回 null（不兼容旧的纯字符串 balance）。 */
        fun fromJson(obj: JSONObject?): CardBalance? {
            obj ?: return null
            val cents = obj.optLong(KEY_AMOUNT_CENTS, 0L)
            if (cents <= 0L) return null
            val currency = obj.optString(KEY_CURRENCY, CURRENCY_CNY).ifBlank { CURRENCY_CNY }
            return CardBalance(amountCents = cents, currencyCode = currency)
        }
    }
}
