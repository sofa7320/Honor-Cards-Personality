package com.cardpersonality.honor.ui.miuix

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.components.LocalMiuixOverlayBackdrop
import com.cardpersonality.honor.ui.components.MiuixAdaptiveTopAppBar
import com.cardpersonality.honor.ui.components.MiuixSymbolIcon
import com.cardpersonality.honor.ui.components.MiuixTopBarActionButton
import com.cardpersonality.honor.ui.components.PanelDialog
import com.cardpersonality.honor.ui.theme.AppBottomBarStyle
import com.cardpersonality.honor.ui.theme.AppThemeMode
import com.cardpersonality.honor.ui.theme.AppUiStyle
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.MiuixBgEffectVariant
import com.cardpersonality.honor.ui.util.Haptics
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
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
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.abs
import kotlin.math.roundToInt

private val UI_SCALE_KEY_POINTS = listOf(0.75f, 0.85f, 1.0f, 1.15f)

/**
 * Pure Miuix 0.9.5-rc06 Theme Settings screen:
 * UI Style, Theme Mode (no Monet), Blur, Glass effect toggle, About BgEffect variant (OS2 / OS3),
 * Bottom Bar Style, Predictive Back, Swipe Back, and 4-point UI Scale slider + Dialog.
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
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }

    var sliderScale by remember(appearance.uiScale) { mutableFloatStateOf(appearance.uiScale) }
    var showScaleDialog by remember { mutableStateOf(false) }

    @Composable
    fun ThemeDropdown(
        title: String,
        summary: String,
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
                        item(key = "miuix_theme_card") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                cornerRadius = 16.dp,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                ThemeDropdown(
                                    title = "界面风格",
                                    summary = "可切换Miuix或COUI风格",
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
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                ThemeDropdown(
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
                                        "启用顶栏、底栏渐变模糊及关于页动态背景"
                                    } else {
                                        "当前系统版本不支持实时渲染模糊（需 Android 13+）"
                                    },
                                    checked = appearance.miuixBlurEnabled,
                                    enabled = shaderSupported,
                                    onCheckedChange = { appearance.updateMiuixBlurEnabled(it) },
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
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
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                ThemeDropdown(
                                    title = "动态背景变体",
                                    summary = if (!shaderSupported) {
                                        "当前系统版本不支持动态背景着色器（需 Android 13+）"
                                    } else if (!appearance.miuixBlurEnabled) {
                                        "需先开启上方「模糊」开关以启用关于页动态背景"
                                    } else {
                                        "选择关于页 HyperOS 动态背景变体（OS2 / OS3）"
                                    },
                                    items = MiuixBgEffectVariant.entries.map { it.label },
                                    selectedIndex = appearance.miuixBgEffectVariant.ordinal,
                                    enabled = shaderSupported && appearance.miuixBlurEnabled,
                                    onSelectedIndexChange = { idx ->
                                        appearance.updateMiuixBgEffectVariant(MiuixBgEffectVariant.entries[idx])
                                    },
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                SwitchPreference(
                                    title = "动态背景全屏",
                                    summary = if (!shaderSupported) {
                                        "当前系统版本不支持动态背景着色器（需 Android 13+）"
                                    } else if (!appearance.miuixBlurEnabled) {
                                        "需先开启上方「模糊」开关以启用关于页动态背景"
                                    } else {
                                        "开启后，在关于页向下滑动时仍持续显示动态背景"
                                    },
                                    checked = appearance.miuixBgEffectFullScreen,
                                    enabled = shaderSupported && appearance.miuixBlurEnabled,
                                    onCheckedChange = { appearance.updateMiuixBgEffectFullScreen(it) },
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                ThemeDropdown(
                                    title = "底栏设置",
                                    summary = if (appearance.bottomBarStyle == AppBottomBarStyle.LIQUID_GLASS && !shaderSupported) {
                                        "当前系统版本不支持液态玻璃折射（需 Android 13+），已回退为普通底栏"
                                    } else {
                                        "选择普通底栏、悬浮底栏或液态玻璃底栏"
                                    },
                                    items = AppBottomBarStyle.entries.map { it.label },
                                    selectedIndex = appearance.bottomBarStyle.ordinal,
                                    onSelectedIndexChange = { idx ->
                                        appearance.updateBottomBarStyle(AppBottomBarStyle.entries[idx])
                                    },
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
                    title = "选择界面缩放",
                    summary = "调整全局 UI 与字体密度比例（当前 ${(appearance.uiScale * 100f).roundToInt()}%）",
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
