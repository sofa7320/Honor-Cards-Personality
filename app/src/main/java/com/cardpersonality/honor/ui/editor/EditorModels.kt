package com.cardpersonality.honor.ui.editor

import com.cardpersonality.honor.data.CardKey

data class EditorTarget(
    val key: CardKey,
    val title: String,
    val subtitle: String = "",
    val appElementIds: List<String> = emptyList(),
    /** 卡片所在钱包的包名 */
    val walletPackage: String? = null,
    /** 原卡面的 URL 或路径 */
    val faceUrl: String? = null,
)

internal data class ColorPickerRequest(val stickerId: String, val target: String) {
    val label: String
        get() = when (target) {
            "glow" -> "发光颜色"
            "stroke" -> "描边颜色"
            else -> "文字颜色"
        }
}

internal sealed interface EditorConsolePage {
    data class Workspace(val tab: Int) : EditorConsolePage
    data class TextStudio(val stickerId: String, val subTab: Int) : EditorConsolePage
    data class ImageStudio(val stickerId: String, val subTab: Int) : EditorConsolePage
}
