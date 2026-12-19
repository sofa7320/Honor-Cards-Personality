package com.cardpersonality.honor.hook.balance

import com.cardpersonality.honor.data.CardBalance
import com.cardpersonality.honor.hook.Wallets
import kotlin.math.roundToLong

/**
 * 钱包侧（hook 进程）余额提取器。
 *
 * 每种钱包只负责从自己的卡片模型里读出余额并返回规范化的 [CardBalance]；上报、存储与 UI
 * 展示都不需要关心钱包差异。新增钱包支持余额时：实现一个 [WalletBalanceExtractor] 并在
 * [WalletBalanceExtractors] 登记即可，然后在 UI 侧登记对应的展示 adapter。
 */
interface WalletBalanceExtractor {
    /** @return 规范化余额；卡片没有余额概念或读取失败时返回 null。 */
    fun extract(walletCardModel: Any?): CardBalance?
}

object WalletBalanceExtractors {
    private val extractors: Map<String, WalletBalanceExtractor> = mapOf(
        Wallets.KIND_OPPO to OppoBalanceExtractor,
        Wallets.KIND_HONOR to HonorBalanceExtractor,
        Wallets.KIND_XIAOMI to XiaomiBalanceExtractor,
    )

    fun forWalletKind(walletKind: String?): WalletBalanceExtractor? = extractors[walletKind]

    fun forWalletPackage(walletPackage: String?): WalletBalanceExtractor? =
        forWalletKind(Wallets.kindOf(walletPackage))
}

/**
 * 荣耀钱包余额提取器（荣耀钱包 11.0.4.300 dex 核实，覆盖所有带余额读数的卡种）：
 *  - 交通卡 `TransitCard.getBalance()I` / `TransitCardSummaryDto.getBalance()J`
 *  - 校园卡 `CampusCard.getBalance()I` / `CampusCardInfo.getBalance()I`
 *  - 其余钱包服务 bean（CardInfoBean/TrafficCardInfoBean 等）同链
 *  单位证据：钱包 UI 经 `iu.i(I)` → `h8c.v(I,I,RoundingMode,I)` flags=14（除 100、保留 2 位、
 *  HALF_UP）格式化该值（交通卡与校园卡 bind 同链）⇒ Number 为**分**；-9999 为无效占位。
 *  String 余额按统一约定：带小数点为元、无小数点为分。不做类名门控——凡 bind/face-getter
 *  命中点传入的卡片模型（身份可提取者）带余额读数即探测；无余额概念者 getter 缺失自然 null。
 */
private object HonorBalanceExtractor : WalletBalanceExtractor {
    private const val INVALID_SENTINEL = -9999L
    private val BALANCE_GETTERS = listOf("getBalance", "getAcctAmount")

    override fun extract(walletCardModel: Any?): CardBalance? {
        val card = walletCardModel ?: return null
        for (getter in BALANCE_GETTERS) {
            val cents = parseCents(readGetter(card, getter)) ?: continue
            if (cents > 0L && cents != INVALID_SENTINEL) {
                return CardBalance(amountCents = cents, currencyCode = CardBalance.CURRENCY_CNY)
            }
        }
        return null
    }
}

/**
 * 小米智能卡余额提取器（小米智能卡 apk dex：CardItem.getBalance()String、
 * CardHolderCloudCardInfo.getBalance()Integer、各 TransCardHandler.getBalance()I）。
 * Number 视为分（SE/云余额同荣耀约定）；String 带小数点为元、无小数点为分。
 * 无余额概念的门禁/车钥匙等 getter 缺失自然 null。
 */
private object XiaomiBalanceExtractor : WalletBalanceExtractor {
    private val BALANCE_GETTERS = listOf("getBalance", "getAcctAmount")

    override fun extract(walletCardModel: Any?): CardBalance? {
        val card = walletCardModel ?: return null
        for (getter in BALANCE_GETTERS) {
            val cents = parseCents(readGetter(card, getter)) ?: continue
            if (cents > 0L) return CardBalance(amountCents = cents, currencyCode = CardBalance.CURRENCY_CNY)
        }
        return null
    }
}

/** 统一金额解析：Number=分；String 无小数点=分、带小数点=元×100；其余 null。 */
private fun parseCents(value: Any?): Long? = when (value) {
    is Number -> value.toLong()
    is String -> {
        val text = value.trim()
        if (text.isEmpty()) {
            null
        } else {
            val parsed = text.toDoubleOrNull()
            if (parsed == null) {
                null
            } else if (text.contains('.')) {
                (parsed * 100.0).roundToLong()
            } else {
                parsed.toLong()
            }
        }
    }
    else -> null
}

/** Getter first; field fallback for beans without getters. Read-only, fail-open. */
private fun readGetter(target: Any, getterName: String): Any? {
    return try {
        val method = target.javaClass.methods.firstOrNull {
            it.name == getterName && it.parameterCount == 0
        }
        if (method != null) {
            method.invoke(target)
        } else {
            fieldByName(target, propertyName(getterName))?.get(target)
        }
    } catch (_: Throwable) {
        null
    }
}

private fun propertyName(getterName: String): String =
    if (getterName.startsWith("get") && getterName.length > 3) {
        getterName[3].lowercaseChar() + getterName.substring(4)
    } else {
        getterName
    }

private fun fieldByName(target: Any, name: String): java.lang.reflect.Field? {
    var cls: Class<*>? = target.javaClass
    while (cls != null) {
        try {
            val field = cls.getDeclaredField(name)
            field.isAccessible = true
            return field
        } catch (_: Throwable) {
        }
        cls = cls.superclass
    }
    return null
}

/**
 * 欧加钱包余额提取器（参考 oplus-card-customizer 的 balanceOf）：
 *  - `NfcCard.getAcctAmount()`（Long，单位：分）
 *  - 详情模型 `getBalance()`（Number 视为分；String 无小数点视为分、带小数点视为元）
 *
 * 无余额概念（门禁卡 / 银行卡 / 乘车码）或结果 ≤ 0 时返回 null。
 */
private object OppoBalanceExtractor : WalletBalanceExtractor {
    private val BALANCE_GETTERS = listOf("getAcctAmount", "getBalance")

    override fun extract(walletCardModel: Any?): CardBalance? {
        val card = walletCardModel ?: return null
        for (getter in BALANCE_GETTERS) {
            val cents = toCents(readGetter(card, getter)) ?: continue
            if (cents > 0L) return CardBalance(amountCents = cents, currencyCode = CardBalance.CURRENCY_CNY)
        }
        return null
    }

    private fun toCents(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> {
            val text = value.trim()
            if (text.isEmpty()) {
                null
            } else {
                val parsed = text.toDoubleOrNull()
                if (parsed == null) {
                    null
                } else if (text.contains('.')) {
                    (parsed * 100.0).roundToLong()
                } else {
                    parsed.toLong()
                }
            }
        }
        else -> null
    }

    /** Getter first; 5.52+ Room entities are public-field beans without getters (field fallback). */
    private fun readGetter(target: Any, getterName: String): Any? {
        return try {
            val method = target.javaClass.methods.firstOrNull {
                it.name == getterName && it.parameterCount == 0
            }
            if (method != null) {
                method.invoke(target)
            } else {
                fieldByName(target, propertyName(getterName))?.get(target)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun propertyName(getterName: String): String =
        if (getterName.startsWith("get") && getterName.length > 3) {
            getterName[3].lowercaseChar() + getterName.substring(4)
        } else {
            getterName
        }

    private fun fieldByName(target: Any, name: String): java.lang.reflect.Field? {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
            try {
                val field = cls.getDeclaredField(name)
                field.isAccessible = true
                return field
            } catch (_: Throwable) {
            }
            cls = cls.superclass
        }
        return null
    }
}
