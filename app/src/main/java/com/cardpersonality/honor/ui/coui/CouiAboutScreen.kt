package com.cardpersonality.honor.ui.coui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.R
import com.cardpersonality.honor.ui.AboutShared
import com.cardpersonality.honor.ui.LogExportDialog
import com.cardpersonality.honor.ui.rememberLogExportController
import com.cardpersonality.honor.ui.WalletPackages
import com.cardpersonality.honor.ui.rememberLauncherIconBitmap
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.TopAppBarSurface

/** COUI-Kit About tab (Tab 1 in bottom navigation). */
@Composable
fun CouiAboutTabContent(
    ctx: Context,
    onOpenThemeSettings: () -> Unit,
    onOpenOpenSource: () -> Unit,
    onOpenInjectionStatus: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 0.dp,
) {
    val pageColors = CouiPageDefaults.themeColors()
    val logExport = rememberLogExportController(ctx)
    val exporting = logExport.busy
    val launcherIcon = rememberLauncherIconBitmap(ctx)

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroTopSpace = (screenHeight * 0.11f).coerceIn(64.dp, 120.dp)
    val heroBottomSpace = (screenHeight * 0.06f).coerceIn(36.dp, 68.dp)
    val topBackdrop = rememberCouiBackdrop()
    val isScrolled by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12 }
    }
    val topMaskAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "couiAboutTopMaskAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageColors.background),
    ) {
        LazyColumn(
            state = listState,
            overscrollEffect = rememberCouiOverscrollEffect(),
            modifier = Modifier
                .fillMaxSize()
                .couiBackdrop(topBackdrop)
                .background(pageColors.background),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomContentPadding + 24.dp,
            ),
        ) {
        item(key = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = heroTopSpace,
                        bottom = heroBottomSpace,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (launcherIcon != null) {
                    Image(
                        bitmap = launcherIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CouiShape(24.dp)),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CouiShape(24.dp)),
                    )
                }
                Spacer(Modifier.height(16.dp))
                androidx.compose.foundation.text.BasicText(
                    text = stringResource(R.string.app_name),
                    style = CouiTheme.typography.body.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pageColors.title,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                CouiText(
                    text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    kind = CouiTextKind.ItemSummary,
                    color = pageColors.summary,
                )
            }
        }

        item(key = "author_card") {
            CouiGroup {
                AboutShared.AUTHORS.forEachIndexed { index, author ->
                    if (index > 0) {
                        CouiDivider()
                    }
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = true, list = true)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Button,
                            ) {
                                AboutShared.openExternalUrl(ctx, author.githubUrl)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(author.avatarRes),
                            contentDescription = author.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 0.5.dp,
                                    color = CouiTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                ),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            CouiText(
                                text = author.name,
                                kind = CouiTextKind.ItemTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            CouiText(
                                text = author.bio,
                                kind = CouiTextKind.ItemSummary,
                                color = pageColors.summary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        CouiIcon(
                            modifier = Modifier.size(16.dp),
                            imageVector = CouiIcons.Filled.Next,
                            contentDescription = null,
                            tint = pageColors.summary,
                        )
                    }
                }
            }
        }

        item(key = "appearance_card") {
            CouiGroup {
                CouiSettingsArrowRow(
                    title = "主题设置",
                    summary = "自定义外观与主题选项",
                    onClick = onOpenThemeSettings,
                )
            }
        }

        item(key = "diag_card") {
            CouiGroup {
                CouiSettingsArrowRow(
                    title = "导出日志",
                    summary = "可供诊断问题或提交报告的模块运行信息",
                    enabled = !exporting,
                    isFirst = true,
                    isMultiItem = true,
                    onClick = { logExport.openDialog() },
                )
                CouiDivider()
                CouiSettingsArrowRow(
                    title = "发送错误报告",
                    summary = "通过 GitHub Issues 提交日志与问题描述",
                    isMultiItem = true,
                    onClick = { AboutShared.openExternalUrl(ctx, AboutShared.GITHUB_ISSUES_URL) },
                )
                CouiDivider()
                CouiSettingsArrowRow(
                    title = "注入状态",
                    isMultiItem = true,
                    onClick = onOpenInjectionStatus,
                )
                CouiDivider()
                CouiSettingsArrowRow(
                    title = "GitHub 仓库",
                    isLast = true,
                    isMultiItem = true,
                    onClick = { AboutShared.openExternalUrl(ctx, AboutShared.GITHUB_REPO_URL) },
                )
            }
        }

        item(key = "wallets_card") {
            CouiGroup(title = "已适配版本") {
                CouiSettingsArrowRow(
                    title = "荣耀钱包",
                    summary = WalletPackages.HONOR,
                    valueText = WalletPackages.HONOR_SUPPORTED_VERSION,
                    showArrow = false,
                    isFirst = true,
                    isMultiItem = true,
                )
                CouiDivider()
                CouiSettingsArrowRow(
                    title = "欧加钱包",
                    summary = WalletPackages.OPPO,
                    valueText = WalletPackages.OPPO_SUPPORTED_VERSION,
                    showArrow = false,
                    isMultiItem = true,
                )
                CouiDivider()
                CouiSettingsArrowRow(
                    title = "小米智能卡",
                    summary = WalletPackages.XIAOMI,
                    valueText = WalletPackages.XIAOMI_SUPPORTED_VERSION.ifEmpty { "待适配" },
                    showArrow = false,
                    isLast = true,
                    isMultiItem = true,
                )
            }
        }

        item(key = "opensource_card") {
            CouiGroup {
                CouiSettingsArrowRow(
                    title = "开源支持",
                    summary = "查看第三方开源组件与致谢项目",
                    onClick = onOpenOpenSource,
                )
            }
        }

        item(key = "credits_card") {
            CouiGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    CouiText(
                        text = AboutShared.CREDITS_STATEMENT,
                        kind = CouiTextKind.ItemSummary,
                        color = pageColors.summary,
                    )
                }
            }
        }
    }

        if (topMaskAlpha > 0.01f) {
            TopAppBarSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                backdrop = topBackdrop,
                fadeHeight = CouiTopAppBarDefaults.fadeHeight,
                referenceBlurRadius = CouiTopAppBarDefaults.referenceBlurRadius,
                bottomExtension = 18.dp,
                backgroundAlpha = topMaskAlpha,
                gradientColor = pageColors.background,
                dark = CouiTheme.isDark,
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(CouiTopAppBarDefaults.collapsedHeight),
                )
            }
        }
    }
    LogExportDialog(logExport)
}
