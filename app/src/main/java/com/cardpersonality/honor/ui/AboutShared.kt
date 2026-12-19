package com.cardpersonality.honor.ui

import android.content.Context
import androidx.compose.ui.res.painterResource
import com.cardpersonality.honor.R

/**
 * Shared constants and actions for both Miuix [AboutTabContent] and COUI
 * [com.cardpersonality.honor.ui.coui.CouiAboutTabContent], eliminating duplication across themes.
 */
internal data class AboutAuthor(
    val name: String,
    val bio: String,
    val githubUrl: String,
    val avatarRes: Int,
)

internal object AboutShared {
    val AUTHORS = listOf(
        AboutAuthor(
            name = "SOFA沙发",
            bio = "Ciallo～(∠・ω< )⌒☆",
            githubUrl = "https://github.com/sofa7320",
            avatarRes = R.drawable.author_sofa,
        ),
        AboutAuthor(
            name = "云萧是个咕咕怪",
            bio = "以万象之不息，致不息之万象",
            githubUrl = "https://github.com/crrashh1542",
            avatarRes = R.drawable.author_crrashh,
        ),
    )

    const val GITHUB_REPO_URL = "https://github.com/sofa7320/Honor-Cards-Personality"
    const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/Honor-Cards-Personality/issues/new"

    const val CREDITS_STATEMENT =
        "本软件使用DeepSeek V4.1-Flash实现卡面自定义的核心功能、由Gemini 4 Neon/Hydrogen进行界面与软件体验优化。" +
            "AI制作可能存在部分缺陷，若您在使用过程中遇到问题，请导出日志，并通过“发送错误报告”向我反馈问题，感谢各位的支持。"

    fun openExternalUrl(ctx: Context, url: String) = ctx.openExternalUrl(url)
}
