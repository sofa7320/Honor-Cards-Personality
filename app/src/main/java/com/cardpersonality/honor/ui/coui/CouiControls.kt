package com.cardpersonality.honor.ui.coui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Item
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBarButton

/**
 * Icon action button for COUI top app bars / toolbars.
 * Uses native floating [TopAppBarButton] on API 34+, falling back cleanly on API 31-33.
 */
@Composable
fun CouiTopBarIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(
            modifier = modifier,
            onClick = onClick,
            enabled = enabled,
        ) {
            CouiIcon(
                modifier = Modifier.size(22.dp),
                imageVector = icon,
                contentDescription = contentDescription,
            )
        }
    } else {
        val interaction = remember { MutableInteractionSource() }
        val tint = if (enabled) CouiTheme.contentColor else CouiTheme.contentColor.copy(alpha = 0.32f)
        Box(
            modifier = modifier
                .size(40.dp)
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
            CouiIcon(
                modifier = Modifier.size(22.dp),
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}

/** Standard multi-item top/bottom padding rule required by COUI-Kit `Group` guidelines. */
@Composable
internal fun couiItemPadding(
    isFirst: Boolean,
    isLast: Boolean,
    isMultiItem: Boolean,
): Pair<Modifier, PaddingValues> {
    val edge = 2.dp
    val topExtra = if (isMultiItem && isFirst) edge else 0.dp
    val bottomExtra = if (isMultiItem && isLast) edge else 0.dp
    val minHeight = CouiPageDefaults.rowMinHeight + (if (isMultiItem && (isFirst || isLast)) edge else 0.dp)
    return Modifier.defaultMinSize(minHeight = minHeight) to PaddingValues(
        start = CouiPageDefaults.rowPadding,
        top = CouiPageDefaults.contentPadding + topExtra,
        end = CouiPageDefaults.rowPadding,
        bottom = CouiPageDefaults.contentPadding + bottomExtra,
    )
}

/**
 * Idiomatic COUI settings switch row: whole-row click + haptics + draggable Switch sharing a single
 * [MutableInteractionSource], with `Item.onClick` omitted to prevent duplicate feedback.
 */
@Composable
fun CouiSettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
) {
    val colors = CouiPageDefaults.themeColors()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)
    Item(
        modifier = modifier
            .then(sizeMod)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled, list = true)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
            ) { target ->
                view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                onCheckedChange(target)
            },
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            Spacer(Modifier.width(12.dp))
            CouiSwitch(
                checked = checked,
                onCheckedChange = null,
                onDragCheckedChange = onCheckedChange,
                interactionSource = interaction,
                enabled = enabled,
            )
        },
    )
}

/**
 * Idiomatic COUI settings dropdown row with [Menu] anchored strictly to the trailing popup area
 * (never jumping to arbitrary row tap coordinates), hover-lock highlighting while expanded,
 * and permanently mounted [Menu] for exit motion.
 */
@Composable
fun <T> CouiSettingsMenuRow(
    title: String,
    selectedLabel: String,
    items: List<CouiMenuItem<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
) {
    val colors = CouiPageDefaults.themeColors()
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)

    Item(
        modifier = modifier
            .then(sizeMod)
            .couiButtonFeedback(
                dark = CouiTheme.isDark,
                interactionSource = interaction,
                enabled = enabled,
                list = true,
                hoverLocked = expanded,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                expanded = true
            },
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedLabel.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        CouiText(
                            text = selectedLabel,
                            kind = CouiTextKind.ItemValue,
                            color = if (enabled) colors.summary else colors.disabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    CouiIcon(
                        modifier = Modifier.size(16.dp),
                        imageVector = CouiIcons.Outlined.Popup,
                        contentDescription = null,
                        tint = if (enabled) colors.summary else colors.disabled,
                    )
                }
                Menu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    items = items,
                    onItemClick = { item ->
                        expanded = false
                        onSelect(item.value)
                    },
                    offset = DpOffset(0.dp, 6.dp),
                )
            }
        },
    )
}

/** Trailing chevron for tappable COUI rows. */
@Composable
internal fun CouiTrailingArrow(
    modifier: Modifier = Modifier,
    tint: Color = CouiPageDefaults.themeColors().summary,
) {
    CouiIcon(
        modifier = modifier.size(16.dp),
        imageVector = CouiIcons.Filled.Next,
        contentDescription = null,
        tint = tint,
    )
}

/** Idiomatic COUI navigation / action row inside a [com.itos.coui.layout.Group]. */
@Composable
fun CouiSettingsArrowRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    valueText: String? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = true,
    enabled: Boolean = true,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    isMultiItem: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = CouiPageDefaults.themeColors()
    val (sizeMod, contentPadding) = couiItemPadding(isFirst, isLast, isMultiItem)
    Item(
        modifier = modifier.then(sizeMod),
        icon = icon,
        onClick = onClick,
        enabled = enabled,
        contentPadding = contentPadding,
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = if (enabled) colors.title else colors.disabled,
            )
        },
        summary = summary?.let { s ->
            {
                CouiText(
                    text = s,
                    kind = CouiTextKind.ItemSummary,
                    color = if (enabled) colors.summary else colors.disabled,
                )
            }
        },
        trailing = {
            if (trailing != null) {
                trailing()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!valueText.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        CouiText(
                            text = valueText,
                            kind = CouiTextKind.ItemValue,
                            color = if (enabled) colors.summary else colors.disabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (showArrow && onClick != null) {
                        Spacer(Modifier.width(6.dp))
                        CouiTrailingArrow(tint = if (enabled) colors.summary else colors.disabled)
                    }
                }
            }
        },
    )
}
