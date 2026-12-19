package com.cardpersonality.honor.ui

import com.cardpersonality.honor.BuildConfig

/** 开源页面数据 */
internal data class OpenSourceEntry(
    val name: String,
    val summary: String,
    val url: String,
    val version: String? = null,
)

internal val OPEN_SOURCE_ENTRIES = listOf(
    OpenSourceEntry(
        name = "Miuix",
        summary = "HyperOS 风格 Compose 组件库",
        url = "https://github.com/compose-miuix-ui/miuix",
        version = BuildConfig.MIUIX_VERSION,
    ),
    OpenSourceEntry(
        name = "COUI-Kit",
        summary = "ColorOS 风格 Compose 组件库",
        url = "https://github.com/ItosEO/COUI-Kit",
        version = BuildConfig.COUI_VERSION,
    ),
    OpenSourceEntry(
        name = "AndroidLiquidGlass",
        summary = "液态玻璃底栏与实时折射效果",
        url = "https://github.com/Kyant0/AndroidLiquidGlass",
        version = BuildConfig.BACKDROP_VERSION,
    ),
    OpenSourceEntry(
        name = "LSPosed",
        summary = "Xposed 框架与模块加载",
        url = "https://github.com/LSPosed/LSPosed",
        version = BuildConfig.LIBXPOSED_VERSION,
    ),
    OpenSourceEntry(
        name = "卡面工坊",
        summary = "为我提供了小米智能卡卡面自定义支持",
        url = "https://github.com/MiamBao/cardface-miuix",
    ),
)
