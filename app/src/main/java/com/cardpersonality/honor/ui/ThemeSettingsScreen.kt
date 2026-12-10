package com.cardpersonality.honor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.theme.AppThemeMode
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.abs
import kotlin.math.roundToInt

private val UI_SCALE_KEY_POINTS = listOf(0.75f, 0.85f, 1.0f, 1.15f)

/**
 * Pure Miuix Theme Settings screen:
 * Theme (System / Light / Dark, strictly no Monet), Blur, Floating Bottom Bar,
 * Predictive Back, Swipe Back, and UI Scale 4-point slider.
 */
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit) {
    val appearance = LocalAppAppearanceState.current
    val scrollBehavior = MiuixScrollBehavior()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = appearance.miuixBlurEnabled && shaderSupported
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val topBarBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = surfaceColor.copy(alpha = 0.78f),
                mode = BlurBlendMode.SrcOver,
            ),
        ),
    )

    var sliderScale by remember(appearance.uiScale) { mutableFloatStateOf(appearance.uiScale) }
    var showScaleDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = "主题设置",
                largeTitle = "主题设置",
                scrollBehavior = scrollBehavior,
                color = if (blurEnabled) Color.Transparent else surfaceColor,
                modifier = if (blurEnabled) {
                    Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        blurRadius = 24f,
                        colors = topBarBlurColors,
                    )
                } else {
                    Modifier
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Back,
                            contentDescription = "返回",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                            weight = SymbolWeights.Medium,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .scrollEndHaptic(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 6.dp,
                    bottom = innerPadding.calculateBottomPadding() + 32.dp,
                ),
            ) {
                item(key = "miuix_theme_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        cornerRadius = 16.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        WindowDropdownPreference(
                            title = "主题",
                            summary = "选择应用的主题模式",
                            items = AppThemeMode.entries.map { it.label },
                            selectedIndex = appearance.themeMode.ordinal,
                            onSelectedIndexChange = { idx ->
                                appearance.updateThemeMode(AppThemeMode.entries[idx])
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "模糊",
                            summary = if (shaderSupported) {
                                "启用顶栏、底栏模糊及关于页动态背景"
                            } else {
                                "当前系统版本不支持实时渲染模糊（需 Android 13+）"
                            },
                            checked = appearance.miuixBlurEnabled,
                            enabled = shaderSupported,
                            onCheckedChange = { appearance.updateMiuixBlurEnabled(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "悬浮底栏",
                            summary = if (appearance.liquidGlassBottomBar && shaderSupported) {
                                "已由液态玻璃底栏接管"
                            } else {
                                "使用类 Apple 风格的悬浮底栏"
                            },
                            checked = appearance.miuixFloatingBottomBar,
                            enabled = !(appearance.liquidGlassBottomBar && shaderSupported),
                            onCheckedChange = { appearance.updateMiuixFloatingBottomBar(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "液态玻璃底栏",
                            summary = if (shaderSupported) {
                                "使用 AndroidLiquidGlass 实时折射液态玻璃底栏"
                            } else {
                                "当前系统版本不支持液态玻璃折射（需 Android 13+）"
                            },
                            checked = appearance.liquidGlassBottomBar,
                            enabled = shaderSupported,
                            onCheckedChange = { appearance.updateLiquidGlassBottomBar(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "预测性返回手势",
                            summary = "启用对预测性返回手势的支持",
                            checked = appearance.predictiveBackEnabled,
                            onCheckedChange = { appearance.updatePredictiveBackEnabled(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "横移返回手势",
                            summary = "从屏幕边缘横移返回上一页",
                            checked = appearance.swipeBackEnabled,
                            onCheckedChange = { appearance.updateSwipeBackEnabled(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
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
                                    val stepped = (raw * 20f).roundToInt() / 20f
                                    sliderScale = stepped.coerceIn(0.75f, 1.15f)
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
            }
        }
    }

    PanelDialog(
        show = showScaleDialog,
        title = "选择界面缩放",
        summary = "调整全局 UI 与字体密度比例（当前 ${(appearance.uiScale * 100f).roundToInt()}%）",
        onDismissRequest = { showScaleDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UI_SCALE_KEY_POINTS.forEach { preset ->
                val isSelected = abs(appearance.uiScale - preset) < 0.01f
                Button(
                    onClick = {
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
