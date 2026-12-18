package com.cardpersonality.honor.ui

import android.content.Context

/**
 * Shared constants and actions for both Miuix [AboutTabContent] and COUI
 * [com.cardpersonality.honor.ui.coui.CouiAboutTabContent], eliminating duplication across themes.
 */
internal object AboutShared {
    const val AUTHOR_NAME = "SOFA沙发"
    const val AUTHOR_BIO = "Ciallo～(∠・ω< )⌒☆"
    const val AUTHOR_GITHUB_URL = "https://github.com/sofa7320"

    const val GITHUB_REPO_URL = "https://github.com/sofa7320/Honor-Cards-Personality"
    const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/Honor-Cards-Personality/issues/new"

    const val CREDITS_STATEMENT =
        "本软件使用DeepSeek V4.1-Flash实现卡面自定义的核心功能、由Gemini 4 Neon/Hydrogen进行界面与软件体验优化。" +
            "AI制作可能存在部分缺陷，若您在使用过程中遇到问题，请导出日志，并通过“发送错误报告”向我反馈问题，感谢各位的支持。"

    fun openExternalUrl(ctx: Context, url: String) = ctx.openExternalUrl(url)
}
