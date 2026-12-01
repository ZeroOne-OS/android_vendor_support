/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Connected group corner geometry:
 * - Single item: 28 dp all corners
 * - First item: 28 dp top, 8 dp bottom
 * - Middle item: 8 dp all corners
 * - Last item: 8 dp top, 28 dp bottom
 */
fun connectedItemShape(
    index: Int,
    count: Int,
    outer: Dp = 28.dp,
    inner: Dp = 8.dp,
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
    index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    else -> RoundedCornerShape(inner)
}

@Composable
private fun connectedSurfaceColor(): Color {
    val colors = MaterialTheme.colorScheme
    return if (isSystemInDarkTheme()) colors.surfaceContainerHigh else colors.surfaceContainerLowest
}

@Composable
fun ExpressiveSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 12.dp, top = 10.dp, bottom = 8.dp),
    )
}

/**
 * Vertical connected group with an optional small uppercase label and 2 dp gaps between items.
 */
@Composable
fun ConnectedGroup(
    modifier: Modifier = Modifier,
    label: String? = null,
    labelColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            ExpressiveSectionLabel(text = label, color = labelColor)
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

/** M3 Expressive switch whose thumb grows and shows a checkmark when checked. */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/** Connected navigation/action row inside a [ConnectedGroup]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConnectedNavRow(
    title: String,
    index: Int,
    count: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    tone: ExpressiveTone = ExpressiveTone.PRIMARY,
    badge: String? = null,
    trailingIcon: ImageVector? = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    showTrailing: Boolean = onClick != null,
    enabled: Boolean = true,
    monoSummary: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    val tonePair = rememberTonePair(tone)
    val shape = connectedItemShape(index, count)
    val badgeBg = if (isDark) tonePair.badge else tonePair.container
    val badgeFg = if (isDark) tonePair.onBadge else tonePair.onContainer

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clip(shape)
            .let { base ->
                if (enabled && (onClick != null || onLongClick != null)) {
                    base.combinedClickable(
                        onClick = {
                            onClick?.let {
                                haptic(Haptic.CLICK)
                                it()
                            }
                        },
                        onLongClick = onLongClick?.let {
                            {
                                haptic(Haptic.CONFIRM)
                                it()
                            }
                        },
                    )
                } else {
                    base
                }
            },
        shape = shape,
        color = connectedSurfaceColor(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                CookieIconBadge(
                    icon = icon,
                    containerColor = badgeBg,
                    iconTint = badgeFg,
                    lobes = tone.cookieLobes,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!badge.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        ExpressiveChip(
                            label = badge,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                        )
                    }
                }
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = if (monoSummary) {
                            MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        color = colors.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showTrailing && trailingIcon != null) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Connected switch row with M3 Expressive checkmark switch and tonal highlight. */
@Composable
fun ConnectedSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    tone: ExpressiveTone = ExpressiveTone.PRIMARY,
    enabled: Boolean = true,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    val tonePair = rememberTonePair(tone)
    val shape = connectedItemShape(index, count)
    val badgeBg = if (isDark) tonePair.badge else tonePair.container
    val badgeFg = if (isDark) tonePair.onBadge else tonePair.onContainer
    val inactiveBadgeBg = if (isDark) colors.surfaceContainerHighest else colors.surfaceContainerHigh
    val toggle = { next: Boolean ->
        haptic(if (next) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
        onCheckedChange(next)
    }

    Surface(
        onClick = { toggle(!checked) },
        enabled = enabled,
        shape = shape,
        color = connectedSurfaceColor(),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .semantics { role = Role.Switch },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                CookieIconBadge(
                    icon = icon,
                    containerColor = if (checked && enabled) badgeBg else inactiveBadgeBg,
                    iconTint = if (checked && enabled) badgeFg else colors.onSurfaceVariant,
                    lobes = tone.cookieLobes,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            ExpressiveSwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = toggle,
            )
        }
    }
}

/** Compact pill chip for status/metadata labels. */
@Composable
fun ExpressiveChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Expressive quick-toggle tile: pill-shaped when off, squarer with spring morph when on.
 */
@Composable
fun ExpressiveQuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animationsEnabled = LocalAnimationsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = rememberMorphingTileShape(
        selected = active && enabled,
        pressed = pressed,
        idleRadius = 28.dp,
        activeRadius = 18.dp,
    )
    val inactiveSurface = connectedSurfaceColor()
    val bg by animateColorAsState(
        targetValue = if (active && enabled) colors.primary else inactiveSurface,
        animationSpec = expressiveSpring(animationsEnabled),
        label = "quick_tile_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active && enabled) colors.onPrimary else colors.onSurface,
        animationSpec = expressiveSpring(animationsEnabled),
        label = "quick_tile_fg",
    )
    val subFg by animateColorAsState(
        targetValue = if (active && enabled) colors.onPrimary.copy(alpha = 0.82f) else colors.onSurfaceVariant,
        animationSpec = expressiveSpring(animationsEnabled),
        label = "quick_tile_sub",
    )

    Surface(
        onClick = {
            haptic(if (!active) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = bg,
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .semantics {
                role = Role.Switch
                contentDescription = "$title, $subtitle"
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Connected segmented button group: outer ends rounded, inner joints tight; selected segment
 * morphs into a pill with tonal primary fill and spring motion.
 */
@Composable
fun <T> ConnectedSegmentedGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animationsEnabled = LocalAnimationsEnabled.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val startOuter = if (index == 0) 24.dp else 8.dp
            val endOuter = if (index == options.lastIndex) 24.dp else 8.dp
            val targetStart = if (isSelected) 24.dp else startOuter
            val targetEnd = if (isSelected) 24.dp else endOuter
            val startRadius by animateDpAsState(
                targetValue = targetStart,
                animationSpec = expressiveSpring(animationsEnabled, Spring.DampingRatioMediumBouncy),
                label = "seg_start",
            )
            val endRadius by animateDpAsState(
                targetValue = targetEnd,
                animationSpec = expressiveSpring(animationsEnabled, Spring.DampingRatioMediumBouncy),
                label = "seg_end",
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                animationSpec = expressiveSpring(animationsEnabled),
                label = "seg_bg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onPrimary else colors.onSurface,
                animationSpec = expressiveSpring(animationsEnabled),
                label = "seg_fg",
            )
            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius,
            )
            Surface(
                onClick = {
                    if (!isSelected) {
                        haptic(Haptic.CLICK)
                        onSelect(value)
                    }
                },
                shape = shape,
                color = bg,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
