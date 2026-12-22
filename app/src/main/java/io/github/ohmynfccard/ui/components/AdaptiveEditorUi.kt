package io.github.ohmynfccard.ui.components

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ohmynfccard.ui.coui.CouiSettingsArrowRow
import io.github.ohmynfccard.ui.coui.CouiSettingsSwitchRow
import io.github.ohmynfccard.ui.coui.CouiTopBarIconButton
import io.github.ohmynfccard.ui.theme.LocalAppAppearanceState
import io.github.ohmynfccard.ui.theme.LocalResolvedUiStyle
import io.github.ohmynfccard.ui.theme.ResolvedUiStyle
import io.github.ohmynfccard.ui.util.Haptics
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.layout.rememberCouiImeInsets
import com.itos.coui.segmentbutton.SegmentedControl as CouiSegmentedControl
import com.itos.coui.shape.CouiShape
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.text.rememberCouiTextStyle
import com.itos.coui.textfield.CouiTextFieldDefaults
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBar as CouiTopAppBar
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ColorPicker
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlin.math.roundToInt

/** Theme-neutral color & typography tokens for EditorScreen across Miuix and COUI. */
@Immutable
data class EditorColors(
    val surface: Color,
    val cardSurface: Color,
    val secondaryContainer: Color,
    val secondaryVariant: Color,
    val onSecondaryVariant: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val onSurface: Color,
    val onSurfaceSummary: Color,
    val onSurfaceActions: Color,
    val disabledOnSurface: Color,
    val outline: Color,
    val error: Color,
    val isDark: Boolean,
    val body1Style: TextStyle,
    val body2Style: TextStyle,
    val footnote1Style: TextStyle,
    val footnote2Style: TextStyle,
)

@Composable
fun rememberEditorColors(): EditorColors {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val scheme = CouiTheme.colorScheme
        val pageColors = CouiPageDefaults.themeColors()
        val isDark = CouiTheme.isDark
        val bodyStyle = rememberCouiTextStyle(CouiTextKind.ItemTitle)
        val summaryStyle = rememberCouiTextStyle(CouiTextKind.ItemSummary)
        val valueStyle = rememberCouiTextStyle(CouiTextKind.ItemValue)
        val groupStyle = rememberCouiTextStyle(CouiTextKind.GroupTitle)
        val neutralChipBg = if (isDark) Color(0x1FFFFFFF) else Color(0x14000000)
        val accentChipBg = scheme.accent.copy(alpha = 0.14f)
        val errColor = if (isDark) CouiColor.Night.RED else CouiColor.Day.RED
        return EditorColors(
            surface = pageColors.background,
            cardSurface = pageColors.card,
            secondaryContainer = neutralChipBg,
            secondaryVariant = neutralChipBg,
            onSecondaryVariant = pageColors.title,
            tertiaryContainer = accentChipBg,
            onTertiaryContainer = scheme.accentOnSurface,
            primary = scheme.controlAccent,
            onPrimary = scheme.onAccent,
            primaryContainer = accentChipBg,
            onPrimaryContainer = scheme.accentOnSurface,
            onSurface = pageColors.title,
            onSurfaceSummary = pageColors.summary,
            onSurfaceActions = pageColors.summary,
            disabledOnSurface = pageColors.disabled,
            outline = scheme.outlineVariant,
            error = errColor,
            isDark = isDark,
            body1Style = bodyStyle,
            body2Style = summaryStyle,
            footnote1Style = valueStyle,
            footnote2Style = groupStyle,
        )
    }

    val c = MiuixTheme.colorScheme
    val ts = MiuixTheme.textStyles
    return EditorColors(
        surface = c.surface,
        cardSurface = c.surfaceContainer,
        secondaryContainer = c.secondaryContainer,
        secondaryVariant = c.secondaryVariant,
        onSecondaryVariant = c.onSecondaryVariant,
        tertiaryContainer = c.tertiaryContainer,
        onTertiaryContainer = c.onTertiaryContainer,
        primary = c.primary,
        onPrimary = c.onPrimary,
        primaryContainer = c.primaryContainer,
        onPrimaryContainer = c.onPrimaryContainer,
        onSurface = c.onSurface,
        onSurfaceSummary = c.onSurfaceVariantSummary,
        onSurfaceActions = c.onSurfaceVariantActions,
        disabledOnSurface = c.disabledOnSurface,
        outline = c.outline,
        error = c.error,
        isDark = c.surface.luminance() <= 0.5f,
        body1Style = ts.body1,
        body2Style = ts.body2,
        footnote1Style = ts.footnote1,
        footnote2Style = ts.footnote2,
    )
}

/** Clips/backgrounds with Miuix squircle or COUI smooth shape. */
@Composable
fun Modifier.adaptiveShapeClip(cornerRadius: Dp): Modifier {
    return if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        this.clip(CouiShape(cornerRadius))
    } else {
        this.squircleClip(cornerRadius)
    }
}

@Composable
fun Modifier.adaptiveShapeBackground(color: Color, cornerRadius: Dp): Modifier {
    return if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        this.clip(CouiShape(cornerRadius)).background(color)
    } else {
        this.squircleBackground(color, cornerRadius)
    }
}

@Composable
fun EditorText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        BasicText(
            text = text,
            modifier = modifier,
            style = style.copy(
                color = color,
                textAlign = textAlign ?: style.textAlign,
            ),
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
        )
    } else {
        Text(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
        )
    }
}

/** Renders a Miuix symbol in Miuix mode or an ImageVector via COUI Icon in COUI mode. */
@Composable
fun EditorSymbolIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp),
    weight: Float = SymbolWeights.Regular,
    couiVector: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val vector = couiVector ?: remember(symbol, weight) {
            symbol.toImageVector(weight = weight)
        }
        CouiIcon(
            modifier = modifier,
            imageVector = vector,
            contentDescription = contentDescription,
            tint = tint,
        )
    } else {
        MiuixSymbolIcon(
            symbol = symbol,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier,
            weight = weight,
        )
    }
}

/**
 * Miuix 标题左对齐
 */
private val ForceStartAlignedTitle = 10_000.dp

@Composable
fun EditorScaffold(
    title: String,
    subtitle: String,
    saveLabel: String,
    saveEnabled: Boolean,
    editorColors: EditorColors,
    onBack: () -> Unit,
    onOpenLayers: () -> Unit,
    onSave: () -> Unit,
    miuixGlassEnabled: Boolean = false,
    miuixBlurEnabled: Boolean = false,
    overlays: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val pageColors = CouiPageDefaults.themeColors()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageColors.background)
                .windowInsetsPadding(rememberCouiImeInsets()),
        ) {
            CouiScaffold(
                containerColor = pageColors.background,
                topBar = {
                    CouiTopAppBar(
                        title = {
                            Column {
                                BasicText(
                                    text = title,
                                    style = rememberCouiTextStyle(CouiTextKind.TopBar).copy(
                                        color = pageColors.title,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (subtitle.isNotBlank()) {
                                    BasicText(
                                        text = subtitle,
                                        style = rememberCouiTextStyle(CouiTextKind.GroupTitle).copy(
                                            color = pageColors.summary,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            CouiTopBarIconButton(
                                icon = CouiIcons.Filled.Back,
                                contentDescription = "返回",
                                onClick = onBack,
                            )
                        },
                        actions = {
                            CouiTopBarIconButton(
                                icon = CouiIcons.Outlined.LayoutSpliced,
                                contentDescription = "图层管理",
                                onClick = onOpenLayers,
                            )
                            Spacer(Modifier.width(6.dp))
                            CouiButton(
                                onClick = onSave,
                                enabled = saveEnabled,
                                style = if (saveEnabled) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 36.dp),
                            ) {
                                CouiText(text = saveLabel, kind = CouiTextKind.Button)
                            }
                        },
                    )
                },
                content = content,
            )
            overlays()
        }
        return
    }

    val surfaceColor = editorColors.surface
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val useGlassChrome = miuixGlassEnabled && shaderSupported
    val pageOverlayBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)

    Scaffold(
        containerColor = Color.Transparent,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useGlassChrome || (miuixBlurEnabled && shaderSupported)) Modifier.layerBackdrop(pageOverlayBackdrop) else Modifier),
            ) {
                Scaffold(
                    popupHost = { },
                    topBar = {
                        if (useGlassChrome) {
                            GlassTopAppBar(
                                title = title,
                                subtitle = subtitle,
                                expandable = false,
                                progressiveBlur = false,
                                backdrop = null,
                                titleBlurRadius = if (miuixBlurEnabled) GlassTopAppBarDefaults.TitleBlurRadius else 0.dp,
                                centerObstructionStart = ForceStartAlignedTitle,
                                modifier = Modifier.background(surfaceColor),
                                contentModifier = Modifier.padding(top = 12.dp),
                                navigationIcon = {
                                    GlassIconButton(onClick = onBack) {
                                        MiuixSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Back,
                                            contentDescription = "返回",
                                            tint = editorColors.onSurface,
                                            modifier = Modifier.size(22.dp),
                                            weight = SymbolWeights.Medium,
                                        )
                                    }
                                },
                                actions = {
                                    GlassIconButton(onClick = onOpenLayers) {
                                        MiuixSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Layers,
                                            contentDescription = "图层管理",
                                            tint = editorColors.onSurface,
                                            modifier = Modifier.size(21.dp),
                                            weight = SymbolWeights.Medium,
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    TextButton(
                                        text = saveLabel,
                                        onClick = onSave,
                                        enabled = saveEnabled,
                                        colors = if (saveEnabled) {
                                            ButtonDefaults.textButtonColorsPrimary()
                                        } else {
                                            ButtonDefaults.textButtonColors()
                                        },
                                    )
                                },
                            )
                        } else {
                            SmallTopAppBar(
                                title = title,
                                subtitle = subtitle,
                                color = surfaceColor,
                                centerObstructionStart = ForceStartAlignedTitle,
                                modifier = Modifier
                                    .background(surfaceColor)
                                    .padding(top = 12.dp),
                                navigationIcon = {
                                    IconButton(onClick = onBack) {
                                        MiuixSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Back,
                                            contentDescription = "返回",
                                            tint = editorColors.onSurface,
                                            modifier = Modifier.size(22.dp),
                                            weight = SymbolWeights.Medium,
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = onOpenLayers) {
                                        MiuixSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Layers,
                                            contentDescription = "图层管理",
                                            tint = editorColors.onSurface,
                                            modifier = Modifier.size(21.dp),
                                            weight = SymbolWeights.Medium,
                                        )
                                    }
                                    TextButton(
                                        text = saveLabel,
                                        onClick = onSave,
                                        enabled = saveEnabled,
                                        colors = if (saveEnabled) {
                                            ButtonDefaults.textButtonColorsPrimary()
                                        } else {
                                            ButtonDefaults.textButtonColors()
                                        },
                                    )
                                },
                            )
                        }
                    },
                    content = content,
                )
            }

            CompositionLocalProvider(
                LocalMiuixOverlayBackdrop provides if (miuixBlurEnabled && shaderSupported) pageOverlayBackdrop else null,
            ) {
                overlays()
            }
        }
    }
}

@Composable
fun EditorGroupCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val baseColors = CouiPageDefaults.themeColors()
        val colors = if (containerColor != null) baseColors.copy(card = containerColor) else baseColors
        CouiGroup(
            modifier = modifier,
            colors = colors,
            content = content,
        )
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            cornerRadius = 16.dp,
            colors = if (containerColor != null) {
                CardDefaults.defaultColors(color = containerColor)
            } else {
                CardDefaults.defaultColors()
            },
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    }
}

@Composable
fun EditorDivider(
    horizontalIndent: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiDivider(
            modifier = modifier,
            startIndent = horizontalIndent,
            endIndent = horizontalIndent,
        )
    } else {
        HorizontalDivider(modifier = modifier.padding(horizontal = horizontalIndent))
    }
}

@Composable
fun EditorSectionTitle(text: String) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val pageColors = CouiPageDefaults.themeColors()
        CouiText(
            text = text,
            kind = CouiTextKind.GroupTitle,
            color = pageColors.summary,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, end = 32.dp, top = 12.dp, bottom = 4.dp),
        )
    } else {
        SmallTitle(text)
    }
}

@Composable
fun EditorButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    insideMargin: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val pad = insideMargin ?: if (compact) {
            PaddingValues(horizontal = 6.dp, vertical = 10.dp)
        } else {
            CouiButtonDefaults.contentPadding
        }
        CouiButton(
            modifier = modifier.defaultMinSize(minWidth = if (compact) 0.dp else 44.dp),
            onClick = onClick,
            enabled = enabled,
            style = if (primary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
            contentPadding = pad,
            content = content,
        )
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minWidth = if (compact) 0.dp else ButtonDefaults.MinWidth,
            insideMargin = insideMargin ?: ButtonDefaults.InsideMargin,
            colors = if (primary) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
            content = content,
        )
    }
}

@Composable
fun EditorSwitchRow(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiSettingsSwitchRow(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = onCheckedChange,
            isFirst = isFirst,
            isLast = isLast,
            isMultiItem = isMultiItem,
        )
    } else {
        SwitchPreference(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun EditorArrowRow(
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
    startIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiSettingsArrowRow(
            title = title,
            summary = summary,
            icon = startIcon,
            enabled = enabled,
            isFirst = isFirst,
            isLast = isLast,
            isMultiItem = isMultiItem,
            onClick = onClick,
        )
    } else {
        ArrowPreference(
            title = title,
            summary = summary,
            enabled = enabled,
            startAction = startIcon?.let { iconContent ->
                {
                    Box(modifier = Modifier.padding(end = 14.dp)) {
                        iconContent()
                    }
                }
            },
            onClick = onClick,
        )
    }
}

@Composable
fun EditorSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    } else {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun EditorIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val interaction = remember { MutableInteractionSource() }
        Box(
            modifier = modifier
                .clip(CircleShape)
                .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
    }
}

@Composable
fun EditorSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    keyPoints: List<Float>,
    showKeyPoints: Boolean,
    magnetThreshold: Float,
    modifier: Modifier = Modifier,
    onCouiDragFinished: (() -> Unit)? = null,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        // COUI Slider uses `steps` only when showKeyPoints && keyPoints are evenly spaced; otherwise continuous.
        CouiSlider(
            modifier = modifier.semantics { contentDescription = title },
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = 0,
            showTickMarks = false,
            onValueChangeFinished = { onCouiDragFinished?.invoke() },
        )
    } else {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = modifier,
            showKeyPoints = showKeyPoints,
            keyPoints = keyPoints,
            magnetThreshold = magnetThreshold,
            hapticEffect = SliderDefaults.SliderHapticEffect.None,
        )
    }
}

@Composable
fun EditorTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    miuixGlassEnabled: Boolean = false,
    miuixBlurEnabled: Boolean = false,
    backdrop: Backdrop? = null,
    couiBackdrop: CouiBackdrop? = null,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        if (Build.VERSION.SDK_INT >= 34 && couiBackdrop != null) {
            val floatingRenderer = remember { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
            if (floatingRenderer != null) {
                CouiSegmentedControl(
                    modifier = modifier,
                    labels = tabs,
                    selectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex),
                    onSelected = onTabSelected,
                    backdrop = couiBackdrop,
                    renderer = floatingRenderer,
                )
            } else {
                CouiSegmentedControl(
                    modifier = modifier,
                    labels = tabs,
                    selectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex),
                    onSelected = onTabSelected,
                )
            }
        } else {
            CouiSegmentedControl(
                modifier = modifier,
                labels = tabs,
                selectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex),
                onSelected = onTabSelected,
            )
        }
    } else if (miuixGlassEnabled && backdrop != null) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex),
            onSelect = onTabSelected,
            backdrop = backdrop,
            surfaceAlpha = if (miuixBlurEnabled) 1f else 0f,
            modifier = modifier.miuixTabDragSwitch(
                tabCount = tabs.size,
                selectedIndex = selectedIndex,
                consumeDrag = false,
                onTabSelected = onTabSelected,
            ),
        )
    } else {
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier.miuixTabDragSwitch(
                tabCount = tabs.size,
                selectedIndex = selectedIndex,
                consumeDrag = true,
                onTabSelected = onTabSelected,
            ),
        )
    }
}

/**
 * Adds COUI-style live horizontal drag-to-switch support to Miuix editor tab bars so sliding
 * a finger across segments switches pages immediately with haptic feedback.
 */
@Composable
private fun Modifier.miuixTabDragSwitch(
    tabCount: Int,
    selectedIndex: Int,
    consumeDrag: Boolean,
    onTabSelected: (Int) -> Unit,
): Modifier {
    if (tabCount <= 1) return this
    val ctx = LocalContext.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val latestSelected by rememberUpdatedState(selectedIndex.coerceIn(0, tabCount - 1))
    val latestOnSelect by rememberUpdatedState(onTabSelected)

    return this.pointerInput(tabCount, isLtr, consumeDrag) {
        val touchSlop = viewConfiguration.touchSlop
        fun xToIndex(x: Float): Int {
            val w = size.width.toFloat().coerceAtLeast(1f)
            val norm = (if (isLtr) x / w else 1f - x / w).coerceIn(0f, 0.9999f)
            return (norm * tabCount).toInt().coerceIn(0, tabCount - 1)
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val downPos = down.position
            var dragging = false
            var lastCommitted = latestSelected
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = change.position.x - downPos.x
                val dy = change.position.y - downPos.y
                if (!dragging) {
                    if (kotlin.math.abs(dy) > touchSlop * 1.4f && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.2f) {
                        break
                    }
                    if (kotlin.math.abs(dx) > touchSlop * 0.55f && kotlin.math.abs(dx) >= kotlin.math.abs(dy) * 0.85f) {
                        dragging = true
                    }
                }
                if (dragging) {
                    if (consumeDrag) {
                        change.consume()
                    }
                    val target = xToIndex(change.position.x)
                    if (target != lastCommitted) {
                        lastCommitted = target
                        Haptics.tick(ctx)
                        latestOnSelect(target)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorInlineSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdropOverride: Backdrop? = null,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        CouiSegmentedControl(
            modifier = modifier,
            labels = options,
            selectedIndex = selectedIndex.coerceIn(0, options.lastIndex),
            onSelected = onSelect,
            small = true,
        )
    } else {
        val appearance = LocalAppAppearanceState.current
        val activeBackdrop = backdropOverride ?: LocalMiuixOverlayBackdrop.current
        val shaderSupported = remember { isRuntimeShaderSupported() }
        val useGlass = appearance.miuixGlassEnabled && shaderSupported && activeBackdrop != null
        if (useGlass) {
            GlassSegmentedTabRow(
                tabs = options,
                selectedIndex = selectedIndex.coerceIn(0, options.lastIndex),
                onSelect = onSelect,
                backdrop = activeBackdrop,
                surfaceAlpha = if (appearance.miuixBlurEnabled) 1f else 0f,
                modifier = modifier.miuixTabDragSwitch(
                    tabCount = options.size,
                    selectedIndex = selectedIndex,
                    consumeDrag = false,
                    onTabSelected = onSelect,
                ),
            )
            return
        }
        val c = MiuixTheme.colorScheme
        Row(
            modifier = modifier
                .squircleBackground(c.secondaryContainer, 10.dp)
                .padding(3.dp)
                .miuixTabDragSwitch(
                    tabCount = options.size,
                    selectedIndex = selectedIndex,
                    consumeDrag = true,
                    onTabSelected = onSelect,
                ),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val bgColor by animateColorAsState(
                    targetValue = if (selected) c.surfaceVariant else Color.Transparent,
                    label = "segBg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .squircleClip(8.dp)
                        .background(bgColor)
                        .clickable { if (!selected) onSelect(index) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = if (selected) c.onSurface else c.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun EditorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    inDialog: Boolean = false,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
        val pad = if (inDialog) {
            PaddingValues(top = 10.dp, bottom = 11.dp)
        } else {
            CouiTextFieldDefaults.titledContentPadding
        }
        UnderlinedTextField(
            modifier = modifier,
            value = value,
            onValueChange = onValueChange,
            title = label,
            placeholder = label,
            minLines = 1,
            maxLines = 1,
            contentPadding = pad,
        )
    } else {
        val state = rememberTextFieldState(value)
        val currentOnValueChange by rememberUpdatedState(onValueChange)
        val currentValue by rememberUpdatedState(value)
        LaunchedEffect(value) {
            if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
        }
        LaunchedEffect(state) {
            snapshotFlow { state.text.toString() }.collect { text ->
                if (text != currentValue) currentOnValueChange(text)
            }
        }
        TextField(
            state = state,
            label = label,
            modifier = modifier,
        )
    }
}

@Composable
fun EditorColorPicker(
    color: Color,
    onColorChanged: (Color) -> Unit,
) {
    if (LocalResolvedUiStyle.current == ResolvedUiStyle.MIUIX) {
        ColorPicker(
            color = color,
            onColorChanged = onColorChanged,
            showPreview = true,
        )
        return
    }

    // Native COUI HSVA gradient slider stack (avoids MiuixTheme dependency in COUI mode).
    val pageColors = CouiPageDefaults.themeColors()
    val argb = color.toArgb()
    val hsv = remember(argb) {
        FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }
    }
    var hue by remember(argb) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(argb) { mutableFloatStateOf(hsv[1]) }
    var value by remember(argb) { mutableFloatStateOf(hsv[2]) }
    var alpha by remember(argb) { mutableFloatStateOf(AndroidColor.alpha(argb) / 255f) }

    fun emitColor(h: Float, s: Float, v: Float, a: Float) {
        val rgb = AndroidColor.HSVToColor((a * 255f).roundToInt().coerceIn(0, 255), floatArrayOf(h, s, v))
        onColorChanged(Color(rgb))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(CouiShape(12.dp))
                .background(color),
        )
        CouiGradientColorBar(
            label = "色相",
            fraction = (hue / 360f).coerceIn(0f, 1f),
            colors = listOf(
                Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red,
            ),
            onFractionChange = { f ->
                hue = (f * 360f).coerceIn(0f, 360f)
                emitColor(hue, sat, value, alpha)
            },
            labelColor = pageColors.summary,
        )
        val pureHueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, value.coerceAtLeast(0.05f))))
        CouiGradientColorBar(
            label = "饱和度",
            fraction = sat.coerceIn(0f, 1f),
            colors = listOf(Color(AndroidColor.HSVToColor(floatArrayOf(hue, 0f, value))), pureHueColor),
            onFractionChange = { f ->
                sat = f.coerceIn(0f, 1f)
                emitColor(hue, sat, value, alpha)
            },
            labelColor = pageColors.summary,
        )
        val maxValColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, 1f)))
        CouiGradientColorBar(
            label = "明度",
            fraction = value.coerceIn(0f, 1f),
            colors = listOf(Color.Black, maxValColor),
            onFractionChange = { f ->
                value = f.coerceIn(0f, 1f)
                emitColor(hue, sat, value, alpha)
            },
            labelColor = pageColors.summary,
        )
        val opaqueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
        CouiGradientColorBar(
            label = "不透明度",
            fraction = alpha.coerceIn(0f, 1f),
            colors = listOf(opaqueColor.copy(alpha = 0f), opaqueColor),
            onFractionChange = { f ->
                alpha = f.coerceIn(0f, 1f)
                emitColor(hue, sat, value, alpha)
            },
            labelColor = pageColors.summary,
            checkerboard = true,
        )
    }
}

@Composable
private fun CouiGradientColorBar(
    label: String,
    fraction: Float,
    colors: List<Color>,
    onFractionChange: (Float) -> Unit,
    labelColor: Color,
    checkerboard: Boolean = false,
) {
    val latestOnChange by rememberUpdatedState(onFractionChange)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            text = label,
            style = rememberCouiTextStyle(CouiTextKind.GroupTitle).copy(color = labelColor),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (size.width > 0) {
                            latestOnChange((pos.x / size.width.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            latestOnChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                },
        ) {
            if (checkerboard) {
                val cell = size.height / 2f
                val cols = (size.width / cell).toInt() + 1
                for (r in 0 until 2) {
                    for (c in 0 until cols) {
                        val isLightCell = (r + c) % 2 == 0
                        drawRect(
                            color = if (isLightCell) Color(0xFFE0E0E0) else Color(0xFFA0A0A0),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell),
                        )
                    }
                }
            }
            drawRoundRect(
                brush = Brush.horizontalGradient(colors),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            val thumbRadius = size.height * 0.42f
            val cx = (thumbRadius + fraction * (size.width - 2f * thumbRadius))
                .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            val cy = size.height / 2f
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}
