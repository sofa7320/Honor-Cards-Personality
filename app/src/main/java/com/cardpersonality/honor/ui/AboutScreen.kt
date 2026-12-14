package com.cardpersonality.honor.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.BuildConfig
import com.cardpersonality.honor.R
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.effect.BgEffectBackground
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Pure Miuix 0.9.5-rc06 "About" tab (Tab 1 in bottom navigation):
 * Renders over official [BgEffectBackground] (OS2 / OS3 selectable in Theme Settings) with
 * official Lab/ColorDodge hero title blending, progressive top status-bar blur mask on scroll,
 * [GlassCard]/translucent cards, author card, diagnostic export, wallet support, and acknowledgements.
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun AboutTabContent(
    ctx: Context,
    onOpenThemeSettings: () -> Unit,
    onOpenOpenSource: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 0.dp,
) {
    val appearance = LocalAppAppearanceState.current
    var exporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val bridge = remember { AboutShared.readBridgeSummary() }
    val launcherIcon = rememberLauncherIconBitmap(ctx)

    fun exportDiagnostics() {
        if (exporting) return
        exporting = true
        scope.launch {
            AboutShared.exportDiagnosticsWithToast(ctx)
            exporting = false
        }
    }

    val diagSummary = AboutShared.diagnosticSummary(exporting, bridge)

    val surfaceColor = MiuixTheme.colorScheme.surface
    val isDark = surfaceColor.luminance() <= 0.5f
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val dynamicBgEnabled = appearance.miuixBlurEnabled && shaderSupported
    val useGlassCards = appearance.miuixGlassEnabled && shaderSupported && dynamicBgEnabled
    val bgBackdrop = if (dynamicBgEnabled) rememberLayerBackdrop(backgroundColor = surfaceColor) else null
    val topMaskBackdrop = if (appearance.miuixBlurEnabled && shaderSupported) {
        rememberLayerBackdrop(backgroundColor = surfaceColor)
    } else {
        null
    }

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroTopSpace = (screenHeight * 0.13f).coerceIn(76.dp, 132.dp)
    val heroBottomSpace = (screenHeight * 0.085f).coerceIn(52.dp, 88.dp)

    val scrollProgress by remember(listState) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val hero = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "hero" }
                    if (hero != null && hero.size > 0) {
                        (listState.firstVisibleItemScrollOffset.toFloat() / (hero.size * 0.85f)).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
            }
        }
    }
    val topMaskVisible by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }
    val topMaskAlpha by animateFloatAsState(
        targetValue = if (topMaskVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "aboutTopMaskAlpha",
    )

    val listContentPadding = PaddingValues(
        top = 8.dp,
        bottom = bottomContentPadding + 28.dp,
    )

    val logoBlend = remember(isDark) {
        if (isDark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }

    val translucentCardColors = if (dynamicBgEnabled) {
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

    @Composable
    fun AboutSectionCard(content: @Composable ColumnScope.() -> Unit) {
        val mod = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
        if (useGlassCards) {
            GlassCard(
                modifier = mod,
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(0.dp),
                colors = GlassCardDefaults.colors(
                    color = if (isDark) {
                        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.44f)
                    } else {
                        Color.White.copy(alpha = 0.56f)
                    },
                ),
                content = content,
            )
        } else {
            Card(
                modifier = mod,
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(0.dp),
                colors = translucentCardColors,
                content = content,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (topMaskBackdrop != null) Modifier.layerBackdrop(topMaskBackdrop) else Modifier)
                .then(if (!dynamicBgEnabled) Modifier.background(surfaceColor) else Modifier),
        ) {
            BgEffectBackground(
                dynamicBackground = dynamicBgEnabled,
                effectBackground = dynamicBgEnabled,
                isOs3Effect = appearance.miuixBgEffectVariant.isOs3,
                isFullSize = true,
                modifier = Modifier.fillMaxSize(),
                bgModifier = if (bgBackdrop != null) Modifier.layerBackdrop(bgBackdrop) else Modifier,
                alpha = { if (appearance.miuixBgEffectFullScreen) 1f else (1f - scrollProgress) },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic(),
                    contentPadding = listContentPadding,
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
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    val p = (scrollProgress / 0.65f).coerceIn(0f, 1f)
                                    alpha = 1f - p
                                    scaleX = 1f - (p * 0.05f)
                                    scaleY = 1f - (p * 0.05f)
                                },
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
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MiuixTheme.textStyles.title1.copy(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.5.sp,
                                ),
                                color = MiuixTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .graphicsLayer {
                                        val p = ((scrollProgress - 0.08f) / 0.5f).coerceIn(0f, 1f)
                                        alpha = 1f - p
                                        scaleX = 1f - (p * 0.05f)
                                        scaleY = 1f - (p * 0.05f)
                                    }
                                    .then(
                                        if (dynamicBgEnabled && bgBackdrop != null) {
                                            Modifier.textureBlur(
                                                backdrop = bgBackdrop,
                                                shape = RoundedCornerShape(16.dp),
                                                blurRadius = 100f,
                                                colors = BlurDefaults.blurColors(blendColors = logoBlend),
                                                contentBlendMode = BlendMode.DstIn,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.graphicsLayer {
                                    val p = ((scrollProgress - 0.02f) / 0.4f).coerceIn(0f, 1f)
                                    alpha = 1f - p
                                    scaleX = 1f - (p * 0.05f)
                                    scaleY = 1f - (p * 0.05f)
                                },
                            )
                        }
                    }

                    item(key = "author_card") {
                        AboutSectionCard {
                            ArrowPreference(
                                title = AboutShared.AUTHOR_NAME,
                                summary = AboutShared.AUTHOR_BIO,
                                startAction = {
                                    Image(
                                        painter = painterResource(R.drawable.author_sofa_avatar),
                                        contentDescription = AboutShared.AUTHOR_NAME,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .padding(end = 14.dp)
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 0.5.dp,
                                                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                                                shape = CircleShape,
                                            ),
                                    )
                                },
                                onClick = { AboutShared.openExternalUrl(ctx, AboutShared.AUTHOR_GITHUB_URL) },
                            )
                        }
                    }

                    item(key = "appearance_card") {
                        AboutSectionCard {
                            ArrowPreference(
                                title = "主题设置",
                                summary = "主题模式、模糊、界面缩放等",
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

                    item(key = "diag_card") {
                        AboutSectionCard {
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
                                onClick = { AboutShared.openExternalUrl(ctx, AboutShared.GITHUB_ISSUES_URL) },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ArrowPreference(
                                title = "GitHub 仓库",
                                summary = "查看源码与更新日志",
                                onClick = { AboutShared.openExternalUrl(ctx, AboutShared.GITHUB_REPO_URL) },
                            )
                        }
                    }

                    item(key = "wallets_card") {
                        AboutSectionCard {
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

                    item(key = "opensource_card") {
                        AboutSectionCard {
                            ArrowPreference(
                                title = "开源支持",
                                summary = "查看第三方开源组件与致谢项目",
                                onClick = onOpenOpenSource,
                            )
                        }
                    }

                    item(key = "credits_card") {
                        AboutSectionCard {
                            Text(
                                text = AboutShared.CREDITS_STATEMENT,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            )
                        }
                    }
                }

                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(listState),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(),
                    trackPadding = listContentPadding,
                )
            }
        }

        // Progressive top gradient blur mask synced with Home ("卡面") top app bar blur band.
        if (topMaskBackdrop != null && topMaskAlpha > 0.01f) {
            val density = LocalDensity.current
            val glassTopMode = appearance.miuixGlassEnabled && shaderSupported
            val bandHeight = if (glassTopMode) {
                56.dp + GlassTopAppBarDefaults.BandOverhang
            } else {
                56.dp
            }
            val topMaskBlurRadiusPx = if (glassTopMode) {
                with(density) { GlassTopAppBarDefaults.ProgressiveBlurRadius.toPx() }
            } else {
                25f
            }
            val topMaskGradient = remember(glassTopMode) {
                if (glassTopMode) {
                    ProgressiveBlur.Top
                } else {
                    ProgressiveBlur.Top.copy(startFraction = 0.58f, endFraction = 1f)
                }
            }
            val bandTintBase = if (dynamicBgEnabled) {
                surfaceColor.copy(alpha = 0.62f)
            } else {
                surfaceColor
            }
            val glassBandBrush = remember(bandTintBase) {
                GlassTopAppBarDefaults.bandBrush(bandTintBase)
            }
            val nonGlassBlurColors = BlurDefaults.blurColors(
                blendColors = listOf(
                    BlendColorEntry(
                        color = surfaceColor.copy(alpha = if (dynamicBgEnabled) 0.56f else 0.80f),
                        mode = BlurBlendMode.SrcOver,
                    ),
                ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = topMaskAlpha }
                    .progressiveTextureBlur(
                        backdrop = topMaskBackdrop,
                        shape = RectangleShape,
                        blurRadius = topMaskBlurRadiusPx,
                        colors = if (glassTopMode) BlurDefaults.blurColors() else nonGlassBlurColors,
                        gradient = topMaskGradient,
                    )
                    .then(if (glassTopMode) Modifier.background(glassBandBrush) else Modifier),
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(bandHeight),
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
internal fun rememberLauncherIconBitmap(ctx: Context): ImageBitmap? {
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
