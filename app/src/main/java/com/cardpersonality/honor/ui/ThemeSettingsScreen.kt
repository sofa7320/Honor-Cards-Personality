package com.cardpersonality.honor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold as M3Scaffold
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch as M3Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.theme.AppAppearanceState
import com.cardpersonality.honor.ui.theme.AppThemeMode
import com.cardpersonality.honor.ui.theme.DesignSystem
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.M3ColorSpec
import com.cardpersonality.honor.ui.theme.M3PaletteStyle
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
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt

private val UI_SCALE_KEY_POINTS = listOf(0.75f, 0.85f, 1.0f, 1.15f)

private val M3_SEED_PRESETS = listOf(
    0xFF3482FF.toInt(),
    0xFF6750A4.toInt(),
    0xFF006A60.toInt(),
    0xFF006874.toInt(),
    0xFF386A20.toInt(),
    0xFF7D5700.toInt(),
    0xFFBA1A1A.toInt(),
    0xFF984061.toInt(),
    0xFF8E4585.toInt(),
    0xFF3F51B5.toInt(),
    0xFFE91E63.toInt(),
    0xFFFF5722.toInt(),
)

/**
 * Dedicated Theme Settings screen:
 * - Under Miuix (Fig 4): Theme (System/Light/Dark, NO Monet), Blur, Floating Bottom Bar,
 *   Predictive Back, Swipe Back, and UI Scale 4-point slider.
 * - Under Material 3 Expressive (Fig 3): Theme, Accent Color (Monet seed), Palette Style,
 *   Color Spec, Predictive Back, Swipe Back, and UI Scale slider inside expressive grouped cards.
 */
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit) {
    val appearance = LocalAppAppearanceState.current
    if (appearance.designSystem == DesignSystem.MATERIAL_EXPRESSIVE) {
        Material3ThemeSettingsContent(appearance = appearance, onBack = onBack)
    } else {
        MiuixThemeSettingsContent(appearance = appearance, onBack = onBack)
    }
}

@Composable
private fun MiuixThemeSettingsContent(
    appearance: AppAppearanceState,
    onBack: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurEnabled = appearance.miuixBlurEnabled && remember { isRuntimeShaderSupported() }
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
                        shape = androidx.compose.ui.graphics.RectangleShape,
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
                            summary = if (remember { isRuntimeShaderSupported() }) {
                                "启用顶栏和底栏的模糊效果"
                            } else {
                                "当前系统版本不支持实时渲染模糊（需 Android 13+）"
                            },
                            checked = appearance.miuixBlurEnabled,
                            enabled = remember { isRuntimeShaderSupported() },
                            onCheckedChange = { appearance.updateMiuixBlurEnabled(it) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = "悬浮底栏",
                            summary = "使用类 Apple 风格的悬浮底栏",
                            checked = appearance.miuixFloatingBottomBar,
                            onCheckedChange = { appearance.updateMiuixFloatingBottomBar(it) },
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
                                    .clickable { showScaleDialog = true },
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
                val isSelected = kotlin.math.abs(appearance.uiScale - preset) < 0.01f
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Material3ThemeSettingsContent(
    appearance: AppAppearanceState,
    onBack: () -> Unit,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val cardColor = if (isLight) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showSeedDialog by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    var showSpecDialog by remember { mutableStateOf(false) }
    var sliderScale by remember(appearance.uiScale) { mutableFloatStateOf(appearance.uiScale) }

    M3Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
            ),
        ) {
            item(key = "m3_header") {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    M3IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Back,
                            contentDescription = "返回",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                            weight = SymbolWeights.Medium,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    M3Text(
                        text = "主题设置",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            item(key = "m3_settings_group") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // 1. 主题 (top group shape)
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        containerColor = cardColor,
                        onClick = { showThemeDialog = true },
                        leading = { CrescentMoonGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "主题",
                        summary = "选择应用的主题模式",
                        trailing = {
                            M3Text(
                                text = appearance.themeMode.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                    )

                    // 2. 强调色
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(4.dp),
                        containerColor = cardColor,
                        onClick = { showSeedDialog = true },
                        leading = { PaletteGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "强调色",
                        summary = "在使用 Monet 时自定义种子色",
                        trailing = {
                            val customSeed = appearance.m3SeedColor
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (customSeed != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(customSeed))
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                M3Text(
                                    text = if (customSeed == null) {
                                        "默认"
                                    } else {
                                        String.format("#%06X", customSeed and 0xFFFFFF)
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )

                    // 3. 调色板风格
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(4.dp),
                        containerColor = cardColor,
                        onClick = { showStyleDialog = true },
                        leading = { SparklesGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "调色板风格",
                        summary = "用于推导 Material 3 调色板的色调算法",
                        trailing = {
                            M3Text(
                                text = appearance.m3PaletteStyle.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                    )

                    // 4. 色彩规范
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(4.dp),
                        containerColor = cardColor,
                        onClick = { showSpecDialog = true },
                        leading = { SwatchDeckGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "色彩规范",
                        summary = "Material 3 色彩规范版本",
                        trailing = {
                            M3Text(
                                text = appearance.m3ColorSpec.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                    )

                    // 5. 预测性返回手势
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(4.dp),
                        containerColor = cardColor,
                        onClick = { appearance.updatePredictiveBackEnabled(!appearance.predictiveBackEnabled) },
                        leading = { GestureBackGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "预测性返回手势",
                        summary = "启用对预测性返回手势的支持",
                        trailing = {
                            M3ExpressiveCheckSwitch(
                                checked = appearance.predictiveBackEnabled,
                                onCheckedChange = { appearance.updatePredictiveBackEnabled(it) },
                            )
                        },
                    )

                    // 6. 横移返回手势
                    M3ExpressiveRowCard(
                        shape = RoundedCornerShape(4.dp),
                        containerColor = cardColor,
                        onClick = { appearance.updateSwipeBackEnabled(!appearance.swipeBackEnabled) },
                        leading = { SwipeHorizontalGlyph(MaterialTheme.colorScheme.onSurfaceVariant) },
                        title = "横移返回手势",
                        summary = "从屏幕边缘横移返回上一页",
                        trailing = {
                            M3ExpressiveCheckSwitch(
                                checked = appearance.swipeBackEnabled,
                                onCheckedChange = { appearance.updateSwipeBackEnabled(it) },
                            )
                        },
                    )

                    // 7. 界面缩放 (bottom group shape)
                    Surface(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                        color = cardColor,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.size(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TuneScaleGlyph(MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    M3Text(
                                        text = "界面缩放",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    M3Text(
                                        text = "调整全局显示比例",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                M3Text(
                                    text = "${(sliderScale * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            M3Slider(
                                value = sliderScale,
                                onValueChange = { raw ->
                                    val stepped = (raw * 20f).roundToInt() / 20f
                                    sliderScale = stepped.coerceIn(0.75f, 1.15f)
                                },
                                onValueChangeFinished = {
                                    appearance.updateUiScale(sliderScale)
                                },
                                valueRange = 0.75f..1.15f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        M3RadioOptionDialog(
            title = "选择主题",
            options = AppThemeMode.entries,
            selected = appearance.themeMode,
            labelOf = { it.label },
            onSelect = {
                appearance.updateThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showStyleDialog) {
        M3RadioOptionDialog(
            title = "调色板风格",
            options = M3PaletteStyle.entries,
            selected = appearance.m3PaletteStyle,
            labelOf = { it.label },
            onSelect = {
                appearance.updateM3PaletteStyle(it)
                showStyleDialog = false
            },
            onDismiss = { showStyleDialog = false },
        )
    }

    if (showSpecDialog) {
        M3RadioOptionDialog(
            title = "色彩规范",
            options = M3ColorSpec.entries,
            selected = appearance.m3ColorSpec,
            labelOf = { it.label },
            onSelect = {
                appearance.updateM3ColorSpec(it)
                showSpecDialog = false
            },
            onDismiss = { showSpecDialog = false },
        )
    }

    if (showSeedDialog) {
        M3SeedColorDialog(
            currentSeed = appearance.m3SeedColor,
            onSelectSeed = { seed ->
                appearance.updateM3SeedColor(seed)
                showSeedDialog = false
            },
            onDismiss = { showSeedDialog = false },
        )
    }
}

@Composable
private fun M3ExpressiveRowCard(
    shape: RoundedCornerShape,
    containerColor: Color,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    title: String,
    summary: String,
    trailing: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = containerColor,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                leading()
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                M3Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                M3Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
private fun M3ExpressiveCheckSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    M3Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = if (checked) {
            {
                MiuixSymbolIcon(
                    symbol = MiuixIcons.Symbol.Ok,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                    weight = SymbolWeights.Medium,
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun <T> M3RadioOptionDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { M3Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) },
                        )
                        Spacer(Modifier.width(8.dp))
                        M3Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            M3TextButton(onClick = onDismiss) { M3Text("关闭") }
        },
    )
}

@Composable
private fun M3SeedColorDialog(
    currentSeed: Int?,
    onSelectSeed: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { M3Text("自定义强调色", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (currentSeed == null) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    onClick = { onSelectSeed(null) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        M3Text(
                            text = "默认（跟随系统 / 壁纸取色）",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f),
                        )
                        if (currentSeed == null) {
                            MiuixSymbolIcon(
                                symbol = MiuixIcons.Symbol.Ok,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                M3_SEED_PRESETS.chunked(6).forEach { rowSeeds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        rowSeeds.forEach { argb ->
                            val isSelected = currentSeed == argb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectSeed(argb) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    MiuixSymbolIcon(
                                        symbol = MiuixIcons.Symbol.Ok,
                                        contentDescription = null,
                                        tint = if (Color(argb).luminance() > 0.5f) Color.Black else Color.White,
                                        modifier = Modifier.size(16.dp),
                                        weight = SymbolWeights.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            M3TextButton(onClick = onDismiss) { M3Text("取消") }
        },
    )
}

@Composable
private fun CrescentMoonGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(w * 0.14f, h * 0.14f, w * 0.86f, h * 0.86f))
        }
        val cutout = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(w * 0.42f, h * 0.04f, w * 1.06f, h * 0.68f))
        }
        val crescent = androidx.compose.ui.graphics.Path.combine(
            androidx.compose.ui.graphics.PathOperation.Difference,
            path,
            cutout,
        )
        drawPath(crescent, color = tint)
    }
}

@Composable
private fun PaletteGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(
            color = tint,
            radius = w * 0.40f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = w * 0.10f),
        )
        val dotColor = Color(tint.red, tint.green, tint.blue, tint.alpha)
        drawCircle(dotColor, radius = w * 0.075f, center = Offset(w * 0.37f, h * 0.37f))
        drawCircle(dotColor, radius = w * 0.075f, center = Offset(w * 0.61f, h * 0.35f))
        drawCircle(dotColor, radius = w * 0.075f, center = Offset(w * 0.34f, h * 0.58f))
        drawCircle(dotColor, radius = w * 0.095f, center = Offset(w * 0.63f, h * 0.62f))
    }
}

@Composable
private fun SparklesGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        fun fourPointStar(cx: Float, cy: Float, r: Float): androidx.compose.ui.graphics.Path {
            val inner = r * 0.32f
            return androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + inner, cy - inner)
                lineTo(cx + r, cy)
                lineTo(cx + inner, cy + inner)
                lineTo(cx, cy + r)
                lineTo(cx - inner, cy + inner)
                lineTo(cx - r, cy)
                lineTo(cx - inner, cy - inner)
                close()
            }
        }
        drawPath(fourPointStar(w * 0.38f, h * 0.56f, w * 0.28f), color = tint)
        drawPath(fourPointStar(w * 0.72f, h * 0.28f, w * 0.16f), color = tint)
        drawPath(fourPointStar(w * 0.74f, h * 0.72f, w * 0.12f), color = tint)
    }
}

@Composable
private fun SwatchDeckGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.18f),
            size = Size(w * 0.38f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.08f),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.60f, h * 0.26f),
            end = Offset(w * 0.80f, h * 0.66f),
            strokeWidth = w * 0.16f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun GestureBackGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        drawArc(
            color = tint,
            startAngle = 210f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, h * 0.16f),
            size = Size(w * 0.56f, h * 0.42f),
            style = s,
        )
        drawLine(tint, Offset(w * 0.24f, h * 0.28f), Offset(w * 0.36f, h * 0.20f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.28f), Offset(w * 0.34f, h * 0.40f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.52f, h * 0.42f), Offset(w * 0.52f, h * 0.82f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
    }
}

@Composable
private fun SwipeHorizontalGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.30f, h * 0.18f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.30f, h * 0.38f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.82f, h * 0.28f), Offset(w * 0.70f, h * 0.18f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.82f, h * 0.28f), Offset(w * 0.70f, h * 0.38f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.42f), Offset(w * 0.50f, h * 0.84f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
    }
}

@Composable
private fun TuneScaleGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawLine(tint, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.15f), Offset(w * 0.36f, h * 0.37f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.66f, h * 0.39f), Offset(w * 0.66f, h * 0.61f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.74f), Offset(w * 0.84f, h * 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.44f, h * 0.63f), Offset(w * 0.44f, h * 0.85f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}
