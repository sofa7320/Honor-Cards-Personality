package com.cardpersonality.honor.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.R
import com.cardpersonality.honor.ui.components.HyperOSDynamicBackground
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.hyperOSHeroTitleColor
import com.cardpersonality.honor.ui.components.rememberHyperOSClock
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
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt

private const val GITHUB_REPO_URL = "https://github.com/sofa7320/Honor-Cards-Personality"
private const val GITHUB_ISSUES_URL = "https://github.com/sofa7320/Honor-Cards-Personality/issues/new"
private const val MIUIX_URL = "https://github.com/compose-miuix-ui/miuix"
private const val LSPOSED_URL = "https://github.com/LSPosed/LSPosed"
private const val OPLUS_CARD_CUSTOMIZER_URL = "https://github.com/crrashh1542/oplus-card-customizer"
private const val CARDFACE_MIUIX_URL = "https://github.com/MiamBao/cardface-miuix"

/**
 * Pure Miuix "About" tab (Tab 1 in bottom navigation):
 * Renders over the video-calibrated HyperOS fluid pastel gradient with translucent cards,
 * dynamic hero title tint, theme settings entry, prominent diagnostic log export, supported wallets,
 * feedback, open-source credits, and acknowledgements.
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

    val diagSummary = when {
        exporting -> "正在收集设备 / Root / LSPosed / 操作记录…"
        bridgeConnected ->
            "OPPO bridge：已连接（端口 $bridgePort，进程 ${bridgeHelloProcess.ifEmpty { "未知" }}）；" +
                "点击导出完整诊断日志"
        else -> "收集设备、Root、LSPosed 与最近 300 条操作记录（排查问题必备）"
    }

    val isDark = MiuixTheme.colorScheme.surface.luminance() <= 0.5f
    val dynamicBgEnabled = appearance.miuixBlurEnabled && remember { isRuntimeShaderSupported() }
    val clockState = rememberHyperOSClock(enabled = dynamicBgEnabled)
    val cardColors = if (dynamicBgEnabled) {
        CardDefaults.defaultColors(
            color = if (isDark) {
                MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
            } else {
                Color.White.copy(alpha = 0.52f)
            },
        )
    } else {
        CardDefaults.defaultColors()
    }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroTopSpace = (screenHeight * 0.13f).coerceIn(76.dp, 132.dp)
    val heroBottomSpace = (screenHeight * 0.085f).coerceIn(52.dp, 88.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!dynamicBgEnabled) {
                    Modifier.background(MiuixTheme.colorScheme.surface)
                } else {
                    Modifier
                },
            ),
    ) {
        if (dynamicBgEnabled) {
            HyperOSDynamicBackground(
                isDark = isDark,
                readTime = { clockState.value },
                modifier = Modifier.fillMaxSize(),
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic(),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomContentPadding + 28.dp,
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
                                .size(92.dp)
                                .squircleClip(24.dp),
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .size(92.dp)
                                .squircleClip(24.dp),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    HeroDynamicTitle(
                        text = stringResource(R.string.app_name),
                        clockState = clockState,
                        isDark = isDark,
                        dynamicTint = dynamicBgEnabled,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            item(key = "appearance_card") {
                val scalePct = (appearance.uiScale * 100f).roundToInt()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = cardColors,
                ) {
                    ArrowPreference(
                        title = "外观设置",
                        summary = "${appearance.themeMode.label} · 缩放 $scalePct%",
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

            item(key = "diag_title") { SmallTitle("诊断与反馈") }
            item(key = "diag_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = cardColors,
                ) {
                    ArrowPreference(
                        title = "导出诊断报告",
                        summary = diagSummary,
                        enabled = !exporting,
                        endActions = {
                            if (exporting) {
                                CircularProgressIndicator(size = 22.dp, strokeWidth = 2.dp)
                            }
                        },
                        onClick = { exportDiagnostics() },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "发送错误报告",
                        summary = "通过 GitHub Issues 提交日志与问题描述",
                        onClick = { openUrl(GITHUB_ISSUES_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "GitHub 仓库",
                        summary = "查看源码与更新日志",
                        onClick = { openUrl(GITHUB_REPO_URL) },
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
                    colors = cardColors,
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

            item(key = "opensource_title") { SmallTitle("开源支持") }
            item(key = "opensource_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(0.dp),
                    colors = cardColors,
                ) {
                    ArrowPreference(
                        title = "Miuix",
                        summary = "界面组件与设计规范",
                        onClick = { openUrl(MIUIX_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "LSPosed",
                        summary = "Xposed 框架与模块加载",
                        onClick = { openUrl(LSPOSED_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "oplus-card-customizer",
                        summary = "OPPO 钱包卡面自定义支持（实现参考）",
                        onClick = { openUrl(OPLUS_CARD_CUSTOMIZER_URL) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = "卡面工坊",
                        summary = "为我提供了小米智能卡卡面自定义支持",
                        onClick = { openUrl(CARDFACE_MIUIX_URL) },
                    )
                }
            }

            item(key = "credits_title") { SmallTitle("致谢与隐私") }
            item(key = "credits_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    colors = cardColors,
                ) {
                    Text(
                        text = "感谢 Miuix（界面组件）、LSPosed（模块框架）以及所有开源贡献者。\n" +
                            "本应用只在本机修改卡面显示，图片与排版全部离线处理，不收集、不上传任何数据。",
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
private fun HeroDynamicTitle(
    text: String,
    clockState: State<Float>,
    isDark: Boolean,
    dynamicTint: Boolean,
) {
    val tint = if (dynamicTint) {
        hyperOSHeroTitleColor(timeSec = clockState.value, isDark = isDark)
    } else {
        MiuixTheme.colorScheme.onSurface
    }
    Text(
        text = text,
        style = MiuixTheme.textStyles.title1.copy(
            fontSize = 34.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
        ),
        color = tint,
    )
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
