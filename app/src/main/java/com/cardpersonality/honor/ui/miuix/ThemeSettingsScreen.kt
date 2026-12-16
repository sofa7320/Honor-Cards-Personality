package com.cardpersonality.honor.ui.miuix

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.LocalMiuixOverlayBackdrop
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.MiuixTopBarActionButton
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.theme.AppAppearanceState
import com.cardpersonality.honor.ui.theme.AppBottomBarStyle
import com.cardpersonality.honor.ui.theme.AppThemeMode
import com.cardpersonality.honor.ui.theme.AppUiStyle
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.MiuixBgEffectVariant
import com.cardpersonality.honor.ui.theme.rememberAppMiuixController
import com.cardpersonality.honor.ui.theme.withPureBlackBackground
import com.cardpersonality.honor.ui.util.Haptics
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.abs
import kotlin.math.roundToInt

private val UI_SCALE_KEY_POINTS = listOf(0.75f, 0.85f, 1.0f, 1.15f)

private val MIUIX_KEY_COLOR_LABELS = listOf(
    "默认（跟随系统）", "红色", "粉色", "紫色", "深紫", "靛蓝", "蓝色", "青色",
    "蓝绿", "绿色", "黄色", "琥珀", "橙色", "棕色", "蓝灰", "樱花",
)

private val MIUIX_KEY_COLOR_VALUES = listOf(
    0,
    0xFFF44336.toInt(),
    0xFFE91E63.toInt(),
    0xFF9C27B0.toInt(),
    0xFF673AB7.toInt(),
    0xFF3F51B5.toInt(),
    0xFF2196F3.toInt(),
    0xFF00BCD4.toInt(),
    0xFF009688.toInt(),
    0xFF4FAF50.toInt(),
    0xFFFFEB3B.toInt(),
    0xFFFFC107.toInt(),
    0xFFFF9800.toInt(),
    0xFF795548.toInt(),
    0xFF607D8F.toInt(),
    0xFFFF9CA8.toInt(),
)

/**
 * Pure Miuix 0.9.5-rc06 Theme Settings screen:
 * UI Style, light/dark previews, follow-system, Material You (Monet) palette controls, Blur,
 * Glass effect toggle, About BgEffect variant (OS2 / OS3), Bottom Bar Style, Predictive Back,
 * Swipe Back, and 4-point UI Scale slider + Dialog.
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val appearance = LocalAppAppearanceState.current
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val glassEnabled = appearance.miuixGlassEnabled && shaderSupported
    val surfaceColor = MiuixTheme.colorScheme.surface
    val systemDark = isSystemInDarkTheme()
    val isDarkNow = appearance.themeMode == AppThemeMode.DARK ||
        (appearance.themeMode == AppThemeMode.SYSTEM && systemDark)
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }

    var sliderScale by remember(appearance.uiScale) { mutableFloatStateOf(appearance.uiScale) }
    var showScaleDialog by remember { mutableStateOf(false) }

    @Composable
    fun ThemeDropdown(
        title: String,
        summary: String? = null,
        items: List<String>,
        selectedIndex: Int,
        enabled: Boolean = true,
        onSelectedIndexChange: (Int) -> Unit,
    ) {
        if (glassEnabled) {
            GlassDropdownPreference(
                title = title,
                summary = summary,
                items = items,
                selectedIndex = selectedIndex,
                backdrop = if (blurEnabled) backdrop else null,
                enabled = enabled,
                onSelectedIndexChange = onSelectedIndexChange,
            )
        } else {
            WindowDropdownPreference(
                title = title,
                summary = summary,
                items = items,
                selectedIndex = selectedIndex,
                enabled = enabled,
                onSelectedIndexChange = onSelectedIndexChange,
            )
        }
    }

    Scaffold(
        topBar = {
            MiuixAdaptiveTopAppBar(
                title = "主题设置",
                largeTitle = "主题设置",
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                blurEnabled = blurEnabled,
                glassEnabled = glassEnabled,
                isContentScrolled = contentScrolled,
                navigationIcon = {
                    MiuixTopBarActionButton(
                        symbol = MiuixIcons.Symbol.Back,
                        contentDescription = "返回",
                        onClick = onBack,
                        glassEnabled = glassEnabled,
                    )
                },
            )
        },
    ) { innerPadding ->
        val listPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 6.dp,
            bottom = innerPadding.calculateBottomPadding() + 32.dp,
        )
        CompositionLocalProvider(
            LocalMiuixOverlayBackdrop provides if (blurEnabled) backdrop else null,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blurEnabled || glassEnabled) Modifier.layerBackdrop(backdrop) else Modifier),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        overscrollEffect = null,
                        contentPadding = listPadding,
                    ) {
                        item(key = "miuix_theme_group") {
                            Column {
                                ThemeModePreviews(appearance = appearance, isDarkTheme = isDarkNow)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    cornerRadius = 16.dp,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                ThemeDropdown(
                                    title = "界面风格",
                                    items = AppUiStyle.entries.map { it.label },
                                    selectedIndex = appearance.uiStyle.ordinal,
                                    onSelectedIndexChange = { idx ->
                                        val selected = AppUiStyle.entries[idx]
                                        if (!appearance.couiSupported && selected == AppUiStyle.COUI) {
                                            Toast.makeText(
                                                ctx,
                                                "COUI 主题需要 Android 12（API 31）及以上系统版本",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        } else {
                                            appearance.updateUiStyle(selected)
                                        }
                                    },
                                )
                                SwitchPreference(
                                    title = "跟随系统",
                                    checked = appearance.themeMode == AppThemeMode.SYSTEM,
                                    onCheckedChange = { followSystem ->
                                        val nextMode = if (followSystem) {
                                            AppThemeMode.SYSTEM
                                        } else if (isDarkNow) {
                                            AppThemeMode.DARK
                                        } else {
                                            AppThemeMode.LIGHT
                                        }
                                        appearance.updateThemeMode(nextMode)
                                    },
                                )
                                SwitchPreference(
                                    title = "Monet 动态取色",
                                    checked = appearance.miuixMonetEnabled,
                                    onCheckedChange = { appearance.updateMiuixMonetEnabled(it) },
                                )
                                AnimatedVisibility(visible = appearance.miuixMonetEnabled) {
                                    Column {
                                        ThemeDropdown(
                                            title = "主题色",
                                            items = MIUIX_KEY_COLOR_LABELS,
                                            selectedIndex = MIUIX_KEY_COLOR_VALUES
                                                .indexOf(appearance.miuixKeyColor)
                                                .takeIf { it >= 0 } ?: 0,
                                            onSelectedIndexChange = { idx ->
                                                appearance.updateMiuixKeyColor(MIUIX_KEY_COLOR_VALUES[idx])
                                            },
                                        )
                                        val paletteStyles = ThemePaletteStyle.entries
                                        ThemeDropdown(
                                            title = "配色风格",
                                            items = paletteStyles.map { it.name },
                                            selectedIndex = appearance.miuixPaletteStyle.ordinal,
                                            onSelectedIndexChange = { idx ->
                                                appearance.updateMiuixPaletteStyle(paletteStyles[idx])
                                            },
                                        )
                                        val isCmf = appearance.miuixPaletteStyle == ThemePaletteStyle.Cmf
                                        val colorSpecs = ThemeColorSpec.entries
                                        ThemeDropdown(
                                            title = "色彩规范",
                                            items = if (isCmf) listOf("Spec2026") else colorSpecs.map { it.name },
                                            selectedIndex = if (isCmf) {
                                                0
                                            } else {
                                                colorSpecs.indexOf(appearance.miuixColorSpec).coerceAtLeast(0)
                                            },
                                            enabled = !isCmf,
                                            onSelectedIndexChange = { idx ->
                                                if (!isCmf) appearance.updateMiuixColorSpec(colorSpecs[idx])
                                            },
                                        )
                                        SwitchPreference(
                                            title = "纯黑背景",
                                            summary = "深色模式下使用纯黑背景",
                                            checked = appearance.miuixPureBlack,
                                            onCheckedChange = { appearance.updateMiuixPureBlack(it) },
                                        )
                                    }
                                }
                                }
                            }
                        }
                        item(key = "miuix_interface_group") {
                            ThemeSettingsGroup(title = "界面") {
                                SwitchPreference(
                                    title = "模糊",
                                    summary = if (shaderSupported) {
                                        "启用顶栏、底栏渐变模糊及关于页动态背景"
                                    } else {
                                        "当前系统版本不支持实时渲染模糊（需 Android 13+）"
                                    },
                                    checked = appearance.miuixBlurEnabled,
                                    enabled = shaderSupported,
                                    onCheckedChange = { appearance.updateMiuixBlurEnabled(it) },
                                )
                                SwitchPreference(
                                    title = "玻璃效果",
                                    summary = if (shaderSupported) {
                                        "启用 Miuix 玻璃顶栏、悬浮底栏、弹窗与底抽屉效果"
                                    } else {
                                        "当前系统版本不支持 Miuix 玻璃效果（需 Android 13+）"
                                    },
                                    checked = appearance.miuixGlassEnabled,
                                    enabled = shaderSupported,
                                    onCheckedChange = { appearance.updateMiuixGlassEnabled(it) },
                                )
                                ThemeDropdown(
                                    title = "关于页面动态背景样式",
                                    summary = if (!shaderSupported) {
                                        "当前系统版本不支持动态背景着色器（需 Android 13+）"
                                    } else if (!appearance.miuixBlurEnabled) {
                                        "需先开启上方“模糊”开关"
                                    } else {
                                        null
                                    },
                                    items = MiuixBgEffectVariant.entries.map { it.label },
                                    selectedIndex = appearance.miuixBgEffectVariant.ordinal,
                                    enabled = shaderSupported && appearance.miuixBlurEnabled,
                                    onSelectedIndexChange = { idx ->
                                        appearance.updateMiuixBgEffectVariant(MiuixBgEffectVariant.entries[idx])
                                    },
                                )
                                SwitchPreference(
                                    title = "动态背景全屏",
                                    summary = if (!shaderSupported) {
                                        "当前系统版本不支持动态背景着色器（需 Android 13+）"
                                    } else if (!appearance.miuixBlurEnabled) {
                                        "需先开启上方“模糊”开关"
                                    } else {
                                        "开启后，在关于页向下滑动时仍持续显示动态背景"
                                    },
                                    checked = appearance.miuixBgEffectFullScreen,
                                    enabled = shaderSupported && appearance.miuixBlurEnabled,
                                    onCheckedChange = { appearance.updateMiuixBgEffectFullScreen(it) },
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .squircleClip(8.dp)
                                            .clickable { showScaleDialog = true }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "界面缩放",
                                                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "调整全局显示比例",
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${(sliderScale * 100f).roundToInt()}%",
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            MiuixSymbolIcon(
                                                symbol = MiuixIcons.Symbol.ChevronForward,
                                                contentDescription = null,
                                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Slider(
                                        value = sliderScale,
                                        onValueChange = { raw ->
                                            val stepped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.15f)
                                            if (abs(stepped - sliderScale) > 0.001f) {
                                                val isKeyPoint = UI_SCALE_KEY_POINTS.any { abs(stepped - it) < 0.005f }
                                                if (isKeyPoint) Haptics.click(ctx) else Haptics.tick(ctx)
                                                sliderScale = stepped
                                            }
                                        },
                                        onValueChangeFinished = {
                                            appearance.updateUiScale(sliderScale)
                                        },
                                        valueRange = 0.75f..1.15f,
                                        showKeyPoints = true,
                                        keyPoints = UI_SCALE_KEY_POINTS,
                                        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                                    )
                                }
                            }
                        }
                        item(key = "miuix_interaction_group") {
                            ThemeSettingsGroup(title = "交互") {
                                ThemeDropdown(
                                    title = "底栏设置",
                                    summary = if (appearance.bottomBarStyle == AppBottomBarStyle.LIQUID_GLASS && !shaderSupported) {
                                        "当前系统版本不支持液态玻璃折射（需 Android 13+）"
                                    } else {
                                        null
                                    },
                                    items = AppBottomBarStyle.entries.map { it.label },
                                    selectedIndex = appearance.bottomBarStyle.ordinal,
                                    onSelectedIndexChange = { idx ->
                                        appearance.updateBottomBarStyle(AppBottomBarStyle.entries[idx])
                                    },
                                )
                                SwitchPreference(
                                    title = "预测性返回手势",
                                    checked = appearance.predictiveBackEnabled,
                                    onCheckedChange = { appearance.updatePredictiveBackEnabled(it) },
                                )
                                SwitchPreference(
                                    title = "横移返回手势",
                                    summary = "从屏幕边缘横移返回上一页",
                                    checked = appearance.swipeBackEnabled,
                                    onCheckedChange = { appearance.updateSwipeBackEnabled(it) },
                                )
                            }
                        }
                    }

                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(listState),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = listPadding,
                        topAppBarScrollBehavior = scrollBehavior,
                    )
                }

                PanelDialog(
                    show = showScaleDialog,
                    title = "调整界面缩放比例",
                    onDismissRequest = { showScaleDialog = false },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UI_SCALE_KEY_POINTS.forEach { preset ->
                            val isSelected = abs(appearance.uiScale - preset) < 0.01f
                            Button(
                                onClick = {
                                    Haptics.click(ctx)
                                    sliderScale = preset
                                    appearance.updateUiScale(preset)
                                    showScaleDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = if (isSelected) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                            ) {
                                val label = if (preset == 1.0f) "100%（默认）" else "${(preset * 100f).roundToInt()}%"
                                Text(label)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ThemeSettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SmallTitle(title)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    }
}

@Composable
private fun ThemeModePreviews(appearance: AppAppearanceState, isDarkTheme: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ThemeModePreview(
            title = "浅色",
            dark = false,
            colors = previewMiuixColors(appearance, dark = false),
            selected = !isDarkTheme,
            onClick = { appearance.updateThemeMode(AppThemeMode.LIGHT) },
            modifier = Modifier.weight(1f),
        )
        ThemeModePreview(
            title = "深色",
            dark = true,
            colors = previewMiuixColors(appearance, dark = true),
            selected = isDarkTheme,
            onClick = { appearance.updateThemeMode(AppThemeMode.DARK) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun previewMiuixColors(appearance: AppAppearanceState, dark: Boolean): Colors? {
    val controller = rememberAppMiuixController(appearance, dark = dark)
    if (!appearance.miuixMonetEnabled) return null
    val colors = controller.currentColors()
    return if (dark && appearance.miuixPureBlack) {
        colors.withPureBlackBackground()
    } else {
        colors
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    colors: Colors?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MiuixTheme.colorScheme.primary
    Card(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(bottom = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
    ) {
        ThemeModeIllustration(
            dark = dark,
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(3.dp, if (selected) accent else Color.Transparent, 26.dp)
                .padding(6.dp),
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(dark: Boolean, colors: Colors?, modifier: Modifier = Modifier) {
    val gradient = remember { Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))) }
    val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
    val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)
    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .squircleClip(20.dp),
    ) {
        if (colors == null) drawRect(brush = gradient) else drawRect(color = colors.background)
        val unitX = size.width / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        repeat(2) { panel ->
            val top = 148f + 208f * panel
            val containerColor = if (panel == 0) colors?.secondaryContainerVariant else colors?.surfaceContainer
            val contentColor = if (panel == 0) colors?.onSecondaryContainerVariant else colors?.onSurfaceContainer
            drawRoundRect(
                color = containerColor ?: panelColor,
                topLeft = Offset(48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit),
            )
            repeat(2) { line ->
                drawRoundRect(
                    color = contentColor ?: lineColor,
                    topLeft = Offset(112f * unitX, (top + 52f + 48f * line) * unitY),
                    size = Size((if (line == 0) 460f else 312f) * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit),
                )
            }
        }
    }
}
