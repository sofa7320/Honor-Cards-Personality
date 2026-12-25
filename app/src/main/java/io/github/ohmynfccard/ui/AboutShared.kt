package io.github.ohmynfccard.ui

import android.content.Context
import io.github.ohmynfccard.R

/**
 * Shared constants and actions for both Miuix [AboutTabContent] and COUI
 * [io.github.ohmynfccard.ui.coui.CouiAboutTabContent], eliminating duplication across themes.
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

    const val GITHUB_REPO_URL = "https://github.com/sofa7320/oh-my-nfc-card"
    const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/oh-my-nfc-card/issues/new"

    const val CREDITS_STATEMENT =
        "本模块的核心逻辑制作使用了 AI 介入，若您在使用过程中遇到问题，请导出日志并向我们反馈问题，感谢支持！"

    fun openExternalUrl(ctx: Context, url: String) = ctx.openExternalUrl(url)
}
