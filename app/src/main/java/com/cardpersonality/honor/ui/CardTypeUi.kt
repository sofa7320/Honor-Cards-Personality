package com.cardpersonality.honor.ui

import com.cardpersonality.honor.data.CardTypes
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.Car
import top.yukonga.miuix.kmp.icon.symbol.ContactsBook
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/** UI mapping for card families: symbol icon + label + friendly name for wallet-drawn element ids. */
object CardTypeUi {
    fun icon(type: String): VariableSymbol = when (type) {
        CardTypes.BANK -> MiuixIcons.Symbol.BankCards
        CardTypes.ACCESS -> MiuixIcons.Symbol.Lock
        CardTypes.CAMPUS -> MiuixIcons.Symbol.ContactsBook
        CardTypes.CARKEY -> MiuixIcons.Symbol.Car
        CardTypes.EBIKE -> MiuixIcons.Symbol.Pin
        CardTypes.TRANSIT -> MiuixIcons.Symbol.Wallet
        else -> MiuixIcons.Symbol.Tune
    }

    fun label(type: String): String = CardTypes.displayName(type)

    /** Friendly Chinese name for wallet overlay element ids once RE provides them. */
    fun appElementLabel(id: String): String = when {
        id.contains("name", true) -> "卡名称"
        id.contains("number", true) || id.contains("no", true) -> "卡号"
        id.contains("balance", true) || id.contains("money", true) -> "余额"
        id.contains("logo", true) -> "卡片 Logo"
        id.contains("status", true) -> "状态标签"
        id.contains("title", true) -> "标题"
        id.contains("time", true) -> "时间信息"
        else -> id
    }
}
