package com.cardpersonality.honor.ui.coui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.theme.AppThemeMode
import com.cardpersonality.honor.ui.theme.AppUiStyle
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.UiScale
import com.cardpersonality.honor.ui.util.Haptics
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.shape.CouiShape
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import kotlin.math.abs

/**
 * COUI-Kit Theme & Appearance Settings screen:
 * UI Style (Auto by wallet / Miuix / COUI), Theme Mode, Contour Glow, Predictive Back,
 * Swipe Back, and UI Scale 4-point slider + SingleChoiceDialog.
 */
@Composable
fun CouiThemeSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val appearance = LocalAppAppearanceState.current
    val pageColors = CouiPageDefaults.themeColors()
    val contourSupported = Build.VERSION.SDK_INT >= 33

    var sliderScale by remember(appearance.uiScale) { mutableFloatStateOf(appearance.uiScale) }
    var showScaleDialog by remember { mutableStateOf(false) }

    CouiSubpageScaffold(
        title = "主题设置",
        onBack = onBack,
        overlay = {
            val selectedScalePreset = UiScale.KEY_POINTS.firstOrNull {
                UiScale.isSelected(appearance.uiScale, it)
            }
            SingleChoiceDialog(
                visible = showScaleDialog,
                title = "调整界面缩放比例",
                items = UiScale.KEY_POINTS.map { preset ->
                    CouiSingleChoiceItem(
                        value = preset,
                        text = UiScale.presetLabel(preset),
                    )
                },
                selectedValue = selectedScalePreset,
                onItemSelected = { preset ->
                    Haptics.click(ctx)
                    sliderScale = preset
                    appearance.updateUiScale(preset)
                    showScaleDialog = false
                },
                onDismissRequest = { showScaleDialog = false },
                actionRows = listOf(
                    listOf(
                        CouiDialogAction("关闭", onClick = { showScaleDialog = false }),
                    ),
                ),
            )
        },
    ) {
        item(key = "coui_style_group") {
            CouiGroup(title = "界面风格与配色") {
                CouiSettingsMenuRow(
                    title = "界面风格",
                    selectedLabel = appearance.uiStyle.label,
                    items = AppUiStyle.entries.map { style ->
                        CouiMenuItem(
                            value = style,
                            text = style.label,
                            selected = appearance.uiStyle == style,
                            enabled = style != AppUiStyle.COUI || appearance.couiSupported,
                        )
                    },
                    onSelect = { appearance.updateUiStyle(it) },
                    isFirst = true,
                    isMultiItem = true,
                )
                CouiDivider()
                CouiSettingsMenuRow(
                    title = "主题模式",
                    selectedLabel = appearance.themeMode.label,
                    items = AppThemeMode.entries.map { mode ->
                        CouiMenuItem(
                            value = mode,
                            text = mode.label,
                            selected = appearance.themeMode == mode,
                        )
                    },
                    onSelect = { appearance.updateThemeMode(it) },
                    isMultiItem = true,
                )
                CouiDivider()
                CouiSettingsSwitchRow(
                    title = "流光轮廓",
                    summary = if (contourSupported) {
                        "为胶囊导航栏与浮动控件启用轮廓光效"
                    } else {
                        "当前系统版本不支持流光轮廓（需 Android 13+）"
                    },
                    checked = appearance.couiContourGlowEnabled,
                    enabled = contourSupported,
                    onCheckedChange = { appearance.updateCouiContourGlowEnabled(it) },
                    isLast = true,
                    isMultiItem = true,
                )
            }
        }

        item(key = "coui_behavior_group") {
            CouiGroup(title = "交互与显示") {
                CouiSettingsSwitchRow(
                    title = "预测性返回手势",
                    checked = appearance.predictiveBackEnabled,
                    onCheckedChange = { appearance.updatePredictiveBackEnabled(it) },
                    isFirst = true,
                    isMultiItem = true,
                )
                CouiDivider()
                CouiSettingsSwitchRow(
                    title = "横移返回手势",
                    summary = "从屏幕侧边内部区域横滑返回上一页",
                    checked = appearance.swipeBackEnabled,
                    onCheckedChange = { appearance.updateSwipeBackEnabled(it) },
                    isMultiItem = true,
                )
                CouiDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CouiShape(8.dp))
                            .clickable { showScaleDialog = true }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CouiText(text = "界面缩放", kind = CouiTextKind.ItemTitle)
                            Spacer(Modifier.height(2.dp))
                            CouiText(
                                text = "调整全局显示比例",
                                kind = CouiTextKind.ItemSummary,
                                color = pageColors.summary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CouiText(
                                text = UiScale.percentLabel(sliderScale),
                                kind = CouiTextKind.ItemValue,
                                color = pageColors.summary,
                            )
                            Spacer(Modifier.width(4.dp))
                            CouiTrailingArrow()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    CouiSlider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "界面缩放" },
                        value = sliderScale,
                        onValueChange = { raw ->
                            val stepped = UiScale.snap(raw)
                            if (abs(stepped - sliderScale) > 0.001f) {
                                if (UiScale.isKeyPoint(stepped)) Haptics.click(ctx) else Haptics.tick(ctx)
                                sliderScale = stepped
                            }
                        },
                        valueRange = UiScale.MIN..UiScale.MAX,
                        steps = 7,
                        showTickMarks = true,
                        onValueChangeFinished = {
                            appearance.updateUiScale(sliderScale)
                        },
                    )
                }
            }
        }
    }
}
