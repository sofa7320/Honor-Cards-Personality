package com.cardpersonality.honor.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator as M3CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.R
import com.cardpersonality.honor.ui.components.HyperOSDynamicBackground
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.theme.AppAppearanceState
import com.cardpersonality.honor.ui.theme.DesignSystem
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.util.DiagnosticExporter
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val GITHUB_REPO_URL = "https://github.com/sofa7320/Honor-Cards-Personality"
private const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/Honor-Cards-Personality/issues/new"
private const val MIUIX_URL = "https://github.com/compose-miuix-ui/miuix"
private const val LSPOSED_URL = "https://github.com/LSPosed/LSPosed"
private const val OPLUS_CARD_CUSTOMIZER_URL = "https://github.com/crrashh1542/oplus-card-customizer"
private const val CARDFACE_MIUIX_URL = "https://github.com/MiamBao/cardface-miuix"

/**
 * "About" tab content (Tab 1 in the bottom navigation shell).
 * - Under Miuix: renders over the animated HyperOS dynamic gradient background (Fig 1) with translucent cards.
 * - Under Material 3 Expressive: renders with M3 Expressive grouped rounded cards.
 */
@Composable
fun AboutTabContent(
    ctx: Context,
    onOpenThemeSettings: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 0.dp,
) {
    val appearance = LocalAppAppearanceState.current
    var exporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val bridgeConnected = remember {
        runCatching {
            com.cardpersonality.honor.data.bridge.PanelBridgeServer.isConnected()
        }.getOrDefault(false)
    }
    val bridgePort = remember {
        runCatching {
            com.cardpersonality.honor.data.bridge.PanelBridgeServer.port()
        }.getOrDefault(0)
    }
    val bridgeHelloProcess = remember {
        runCatching {
            com.cardpersonality.honor.data.bridge.PanelBridgeServer.lastHelloProcess()
        }.getOrDefault("")
    }
    val launcherIcon = rememberLauncherIconBitmap(ctx)

    fun exportDiagnostics() {
        if (exporting) return
        exporting = true
        scope.launch {
            val result = DiagnosticExporter.export(ctx)
            exporting = false
            if (result.ok) {
                val suffix = result.error?.let { "（$it）" } ?: ""
                Toast.makeText(
                    ctx,
                    "已导出诊断报告：${result.path}$suffix",
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(
                    ctx,
                    "导出失败：" + (result.error ?: "未知错误"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun openUrl(url: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (t: Throwable) {
            Toast.makeText(
                ctx,
                "无法打开链接：" + (t.message?.take(80) ?: t.javaClass.simpleName),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val diagSummary = if (exporting) {
        "正在收集设备 / Root / LSPosed / 操作记录…"
    } else if (bridgeConnected) {
        "OPPO bridge：已连接（端口 $bridgePort，进程 ${bridgeHelloProcess.ifEmpty { "未知" }}）；" +
            "点击导出设备 / Root / LSPosed / 操作记录"
    } else {
        "OPPO bridge：未连接（请打开欧加钱包并确认模块已启用 v44+）；" +
            "点击导出设备 / Root / LSPosed / 操作记录"
    }

    if (appearance.designSystem == DesignSystem.MATERIAL_EXPRESSIVE) {
        Material3AboutTabContent(
            appearance = appearance,
            launcherIcon = launcherIcon,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            exporting = exporting,
            diagSummary = diagSummary,
            onOpenThemeSettings = onOpenThemeSettings,
            onOpenUrl = { openUrl(it) },
            onExportDiagnostics = { exportDiagnostics() },
        )
    } else {
        MiuixAboutTabContent(
            appearance = appearance,
            launcherIcon = launcherIcon,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            exporting = exporting,
            diagSummary = diagSummary,
            onOpenThemeSettings = onOpenThemeSettings,
            onOpenUrl = { openUrl(it) },
            onExportDiagnostics = { exportDiagnostics() },
        )
    }
}

@Composable
private fun MiuixAboutTabContent(
    appearance: AppAppearanceState,
    launcherIcon: ImageBitmap?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    exporting: Boolean,
    diagSummary: String,
    onOpenThemeSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() <= 0.5f
    val translucentCardColors = CardDefaults.defaultColors(
        color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.72f else 0.78f),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        HyperOSDynamicBackground(
            isDark = isDark,
            modifier = Modifier.fillMaxSize(),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = bottomContentPadding + 28.dp,
            ),
        ) {
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (launcherIcon != null) {
                        Image(
                            bitmap = launcherIcon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(88.dp)
                                .squircleClip(24.dp),
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .size(88.dp)
                                .squircleClip(24.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "为本机钱包自定义卡面：图片、文字、贴纸与组件显示，全部离线处理。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            item(key = "appearance_title") { SmallTitle("外观与设计") }
            item(key = "appearance_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = translucentCardColors,
                ) {
                    WindowDropdownPreference(
                        title = "设计规范",
                        summary = "切换 Miuix 或 Material 3 Expressive 界面风格",
                        items = DesignSystem.entries.map { it.label },
                        selectedIndex = appearance.designSystem.ordinal,
                        onSelectedIndexChange = { idx ->
                            appearance.updateDesignSystem(DesignSystem.entries[idx])
                        },
                        startAction = {
                            MiuixSymbolIcon(
                                symbol = MiuixIcons.Symbol.Settings,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier
                                    .padding(end = 14.dp)
                                    .size(22.dp),
                            )
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "主题设置",
                        summary = "${appearance.themeMode.label} · 模糊 / 悬浮底栏 / 返回手势 / 缩放",
                        startAction = {
                            MiuixSymbolIcon(
                                symbol = MiuixIcons.Symbol.Theme,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier
                                    .padding(end = 14.dp)
                                    .size(22.dp),
                            )
                        },
                        onClick = onOpenThemeSettings,
                    )
                }
            }

            item(key = "wallets_title") { SmallTitle("支持的钱包") }
            item(key = "wallets_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = translucentCardColors,
                ) {
                    WalletSupportRow(
                        label = "荣耀钱包",
                        value = WalletPackages.HONOR_SUPPORTED_VERSION,
                        summary = WalletPackages.HONOR,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    WalletSupportRow(
                        label = "欧加钱包",
                        value = WalletPackages.OPPO_SUPPORTED_VERSION,
                        summary = WalletPackages.OPPO,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    WalletSupportRow(
                        label = "小米智能卡",
                        value = WalletPackages.XIAOMI_SUPPORTED_VERSION.ifEmpty { "待适配" },
                        summary = WalletPackages.XIAOMI,
                    )
                }
            }

            item(key = "feedback_title") { SmallTitle("反馈与诊断") }
            item(key = "feedback_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = translucentCardColors,
                ) {
                    ArrowPreference(
                        title = "GitHub 仓库",
                        onClick = { onOpenUrl(GITHUB_REPO_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "发送错误报告",
                        onClick = { onOpenUrl(GITHUB_ISSUES_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "导出诊断报告",
                        summary = diagSummary,
                        enabled = !exporting,
                        endActions = {
                            if (exporting) {
                                CircularProgressIndicator(size = 22.dp, strokeWidth = 2.dp)
                            }
                        },
                        onClick = onExportDiagnostics,
                    )
                }
            }

            item(key = "opensource_title") { SmallTitle("开源支持") }
            item(key = "opensource_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = translucentCardColors,
                ) {
                    ArrowPreference(
                        title = "Miuix",
                        summary = "界面组件与设计规范",
                        onClick = { onOpenUrl(MIUIX_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "LSPosed",
                        summary = "Xposed 框架与模块加载",
                        onClick = { onOpenUrl(LSPOSED_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "oplus-card-customizer",
                        summary = "OPPO 钱包卡面自定义支持（实现参考）",
                        onClick = { onOpenUrl(OPLUS_CARD_CUSTOMIZER_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "卡面工坊",
                        summary = "为我提供了小米智能卡卡面自定义支持",
                        onClick = { onOpenUrl(CARDFACE_MIUIX_URL) },
                    )
                }
            }

            item(key = "credits_title") { SmallTitle("致谢") }
            item(key = "credits_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    colors = translucentCardColors,
                ) {
                    Text(
                        text = "感谢 Miuix（界面组件）、LSPosed（模块框架）以及所有开源贡献者。\n" +
                            "本应用只在本机修改卡面显示，不收集、不上传任何数据。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "本软件使用 DeepSeek V4.1-Flash 制作，可能存在部分问题。若您在使用过程中遇到问题，" +
                            "请导出诊断报告，并通过“发送错误报告”向我反馈问题，感谢各位的支持。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun Material3AboutTabContent(
    appearance: AppAppearanceState,
    launcherIcon: ImageBitmap?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    exporting: Boolean,
    diagSummary: String,
    onOpenThemeSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val cardColor = if (isLight) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    var showDesignSystemDialog by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding + 28.dp,
        ),
    ) {
        item(key = "m3_about_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (launcherIcon != null) {
                    Image(
                        bitmap = launcherIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    )
                }
                Spacer(Modifier.height(12.dp))
                M3Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    M3Text(
                        text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                M3Text(
                    text = "为本机钱包自定义卡面：图片、文字、贴纸与组件显示，全部离线处理。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        item(key = "m3_appearance") {
            M3SectionTitle("外观与设计")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                M3AboutNavCard(
                    shape = m3GroupShape(index = 0, count = 2),
                    containerColor = cardColor,
                    title = "设计规范",
                    summary = "切换 Miuix 或 Material 3 Expressive 界面风格",
                    trailingValue = appearance.designSystem.label,
                    onClick = { showDesignSystemDialog = true },
                )
                M3AboutNavCard(
                    shape = m3GroupShape(index = 1, count = 2),
                    containerColor = cardColor,
                    title = "主题设置",
                    summary = "${appearance.themeMode.label} · ${appearance.m3PaletteStyle.label} · ${appearance.m3ColorSpec.label}",
                    onClick = onOpenThemeSettings,
                )
            }
        }

        item(key = "m3_wallets") {
            M3SectionTitle("支持的钱包")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val wallets = listOf(
                    Triple("荣耀钱包", WalletPackages.HONOR, WalletPackages.HONOR_SUPPORTED_VERSION),
                    Triple("欧加钱包", WalletPackages.OPPO, WalletPackages.OPPO_SUPPORTED_VERSION),
                    Triple(
                        "小米智能卡",
                        WalletPackages.XIAOMI,
                        WalletPackages.XIAOMI_SUPPORTED_VERSION.ifEmpty { "待适配" },
                    ),
                )
                wallets.forEachIndexed { idx, (name, pkg, ver) ->
                    M3AboutNavCard(
                        shape = m3GroupShape(idx, wallets.size),
                        containerColor = cardColor,
                        title = name,
                        summary = pkg,
                        trailingValue = ver,
                        showArrow = false,
                        onClick = null,
                    )
                }
            }
        }

        item(key = "m3_feedback") {
            M3SectionTitle("反馈与诊断")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                M3AboutNavCard(
                    shape = m3GroupShape(0, 3),
                    containerColor = cardColor,
                    title = "GitHub 仓库",
                    summary = "查看源码与更新日志",
                    onClick = { onOpenUrl(GITHUB_REPO_URL) },
                )
                M3AboutNavCard(
                    shape = m3GroupShape(1, 3),
                    containerColor = cardColor,
                    title = "发送错误报告",
                    summary = "在 GitHub Issues 提交反馈",
                    onClick = { onOpenUrl(GITHUB_ISSUES_URL) },
                )
                M3AboutNavCard(
                    shape = m3GroupShape(2, 3),
                    containerColor = cardColor,
                    title = "导出诊断报告",
                    summary = diagSummary,
                    enabled = !exporting,
                    trailingCustom = if (exporting) {
                        { M3CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
                    } else {
                        null
                    },
                    onClick = onExportDiagnostics,
                )
            }
        }

        item(key = "m3_opensource") {
            M3SectionTitle("开源支持")
            val libs = listOf(
                Triple("Miuix", "界面组件与设计规范", MIUIX_URL),
                Triple("LSPosed", "Xposed 框架与模块加载", LSPOSED_URL),
                Triple("oplus-card-customizer", "OPPO 钱包卡面自定义支持（实现参考）", OPLUS_CARD_CUSTOMIZER_URL),
                Triple("卡面工坊", "为我提供了小米智能卡卡面自定义支持", CARDFACE_MIUIX_URL),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                libs.forEachIndexed { idx, (name, desc, url) ->
                    M3AboutNavCard(
                        shape = m3GroupShape(idx, libs.size),
                        containerColor = cardColor,
                        title = name,
                        summary = desc,
                        onClick = { onOpenUrl(url) },
                    )
                }
            }
        }

        item(key = "m3_credits") {
            M3SectionTitle("致谢")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    M3Text(
                        text = "感谢 Miuix（界面组件）、LSPosed（模块框架）以及所有开源贡献者。\n" +
                            "本应用只在本机修改卡面显示，不收集、不上传任何数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    M3Text(
                        text = "本软件使用 DeepSeek V4.1-Flash 制作，可能存在部分问题。若您在使用过程中遇到问题，" +
                            "请导出诊断报告，并通过“发送错误报告”向我反馈问题，感谢各位的支持。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showDesignSystemDialog) {
        AlertDialog(
            onDismissRequest = { showDesignSystemDialog = false },
            title = { M3Text("选择设计规范", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    DesignSystem.entries.forEach { ds ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    appearance.updateDesignSystem(ds)
                                    showDesignSystemDialog = false
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = ds == appearance.designSystem,
                                onClick = {
                                    appearance.updateDesignSystem(ds)
                                    showDesignSystemDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            M3Text(ds.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                M3TextButton(onClick = { showDesignSystemDialog = false }) { M3Text("关闭") }
            },
        )
    }
}

internal fun m3GroupShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(20.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
        else -> RoundedCornerShape(4.dp)
    }
}

@Composable
private fun M3SectionTitle(text: String) {
    M3Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun M3AboutNavCard(
    shape: RoundedCornerShape,
    containerColor: Color,
    title: String,
    summary: String? = null,
    trailingValue: String? = null,
    showArrow: Boolean = true,
    enabled: Boolean = true,
    trailingCustom: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    Surface(
        shape = shape,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null && enabled) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                M3Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    M3Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (trailingCustom != null) {
                Spacer(Modifier.width(12.dp))
                trailingCustom()
            } else if (trailingValue != null) {
                Spacer(Modifier.width(12.dp))
                M3Text(
                    text = trailingValue,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (showArrow && onClick != null) {
                Spacer(Modifier.width(12.dp))
                MiuixSymbolIcon(
                    symbol = MiuixIcons.Symbol.ChevronForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun WalletSupportRow(
    label: String,
    value: String,
    summary: String,
) {
    BasicComponent(
        title = label,
        summary = summary,
        endActions = {
            Text(
                text = value,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        },
    )
}

/**
 * Reads the real launcher icon (the same AdaptiveIconDrawable the desktop uses); avoids drawing a
 * look-alike vector and works with adaptive icons that Compose painterResource cannot decode.
 */
@Composable
private fun rememberLauncherIconBitmap(ctx: Context): ImageBitmap? {
    return remember(ctx) {
        runCatching {
            val drawable = ctx.packageManager.getApplicationIcon(ctx.packageName)
            val size = 256
            val bitmap = android.graphics.Bitmap.createBitmap(
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(bitmap)
            if (drawable is android.graphics.drawable.AdaptiveIconDrawable) {
                drawable.setBounds(0, 0, size, size)
                val maskPath: android.graphics.Path? = if (
                    android.os.Build.VERSION.SDK_INT >= 33
                ) {
                    runCatching { drawable.iconMask }.getOrNull()
                } else {
                    null
                }
                canvas.save()
                if (maskPath != null && !maskPath.isEmpty) {
                    val bounds = android.graphics.RectF()
                    maskPath.computeBounds(bounds, true)
                    if (bounds.width() > 0f && bounds.height() > 0f) {
                        val scaleX = size / bounds.width()
                        val scaleY = size / bounds.height()
                        val matrix = android.graphics.Matrix()
                        matrix.setScale(scaleX, scaleY)
                        matrix.postTranslate(-bounds.left * scaleX, -bounds.top * scaleY)
                        maskPath.transform(matrix)
                    }
                    canvas.clipPath(maskPath)
                }
                drawable.background?.let { layer ->
                    layer.setBounds(0, 0, size, size)
                    layer.draw(canvas)
                }
                drawable.foreground?.let { layer ->
                    layer.setBounds(0, 0, size, size)
                    layer.draw(canvas)
                }
                canvas.restore()
            } else {
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
            }
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
