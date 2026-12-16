package com.cardpersonality.honor.ui

/** Shared open-source attribution data used by both Miuix and COUI about/open-source screens. */
internal data class OpenSourceEntry(
    val name: String,
    val summary: String,
    val url: String,
)

internal val OPEN_SOURCE_ENTRIES = listOf(
    OpenSourceEntry(
        name = "Miuix",
        summary = "界面组件与设计规范（compose-miuix-ui/miuix）",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    OpenSourceEntry(
        name = "COUI-Kit",
        summary = "ColorOS 17 风格 Compose 组件库（ItosEO/COUI-Kit · MPL-2.0）",
        url = "https://github.com/ItosEO/COUI-Kit",
    ),
    OpenSourceEntry(
        name = "AndroidLiquidGlass",
        summary = "液态玻璃底栏与实时折射效果（Kyant0/AndroidLiquidGlass）",
        url = "https://github.com/Kyant0/AndroidLiquidGlass",
    ),
    OpenSourceEntry(
        name = "LSPosed",
        summary = "Xposed 框架与模块加载",
        url = "https://github.com/LSPosed/LSPosed",
    ),
    OpenSourceEntry(
        name = "oplus-card-customizer",
        summary = "OPPO 钱包卡面自定义支持（实现参考）",
        url = "https://github.com/crrashh1542/oplus-card-customizer",
    ),
    OpenSourceEntry(
        name = "卡面工坊",
        summary = "为我提供了小米智能卡卡面自定义支持",
        url = "https://github.com/MiamBao/cardface-miuix",
    ),
)
