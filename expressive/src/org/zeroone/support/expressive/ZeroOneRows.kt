/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Rows of settings. They lie on the page itself, each on a ground of its own, close together:
 * nothing is a card inside a card, and a group is told from the next one by its round ends.
 */

private val OUTER = 28.dp
private val INNER = 7.dp

/**
 * Lays rows out with a small gap and remembers where each one is, so that [SegmentedColumn] can
 * draw a ground of its own behind every row. The rows need not know about it.
 */
class SegmentArrangement(private val gap: Dp = 3.dp) : Arrangement.Vertical {
    override val spacing: Dp get() = gap

    private var last: List<Int> = emptyList()

    /** Top and height of every row, one after the other. */
    internal var rows by mutableStateOf<List<Int>>(emptyList())
        private set

    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val space = gap.roundToPx()
        val found = ArrayList<Int>(sizes.size * 2)
        var y = 0
        sizes.forEachIndexed { index, height ->
            outPositions[index] = y
            if (height > 0) {
                found += y
                found += height
            }
            y += height + space
        }
        // Compared with a plain copy: reading the state here would lay the column out twice
        if (found != last) {
            last = found
            rows = found
        }
    }
}

/** Counts the rows of one group, so that neighbours never get the same icon colors. */
class SegmentCounter {
    private var next = 0

    fun take(): Int = next++
}

/** Set for the rows of a [SegmentedColumn]: the column draws their ground. */
val LocalSegments = compositionLocalOf<SegmentCounter?> { null }

/** Rows under each other, each on its own ground: round at the ends of the group. */
@Composable
fun SegmentedColumn(
    modifier: Modifier = Modifier,
    color: Color = rememberGrounds().row,
    content: @Composable ColumnScope.() -> Unit,
) {
    val arrangement = remember { SegmentArrangement() }
    val counter = remember { SegmentCounter() }
    CompositionLocalProvider(
        LocalSegments provides counter,
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .drawWithCache {
                    val outer = CornerRadius(OUTER.toPx())
                    val inner = CornerRadius(INNER.toPx())
                    val rows = arrangement.rows
                    val path = Path()
                    for (i in rows.indices step 2) {
                        val top = if (i == 0) outer else inner
                        val bottom = if (i == rows.size - 2) outer else inner
                        path.addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = rows[i].toFloat(),
                                right = size.width,
                                bottom = (rows[i] + rows[i + 1]).toFloat(),
                                topLeftCornerRadius = top,
                                topRightCornerRadius = top,
                                bottomRightCornerRadius = bottom,
                                bottomLeftCornerRadius = bottom,
                            ),
                        )
                    }
                    onDrawBehind { drawPath(path, color) }
                }
                .clip(RoundedCornerShape(OUTER)),
            verticalArrangement = arrangement,
            content = content,
        )
    }
}

/** The name of a group of rows. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = text,
            style = if (expressive) {
                MaterialTheme.typography.titleLarge
            } else {
                MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
            },
            color = if (expressive) colors.onSurface else colors.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

/** A sentence that explains a group, under or above it. */
@Composable
fun SectionNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = rowSummaryStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** [SectionTitle], its rows and, if there is one, the sentence that explains them. */
@Composable
fun Section(
    title: String?,
    modifier: Modifier = Modifier,
    note: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank() || trailing != null) SectionTitle(title.orEmpty(), trailing = trailing)
        SegmentedColumn(content = content)
        if (!note.isNullOrBlank()) SectionNote(note)
    }
}

@Composable
fun rowSummaryStyle(): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp)

private val BADGE_LOBES = intArrayOf(9, 4, 8, 6)
private val BADGE_DEPTH = floatArrayOf(0.06f, 0.11f, 0.09f, 0.05f)

/**
 * The icon of a row. One quiet color in the ZeroOne look, colors and shapes in turn otherwise.
 * [turn] is the place in the group, for rows outside of a [SegmentedColumn].
 */
@Composable
fun RowBadge(
    icon: ImageVector?,
    painter: Painter? = null,
    size: Dp = 44.dp,
    turn: Int? = null,
    picture: ImageBitmap? = null,
) {
    val counter = LocalSegments.current
    val index = turn ?: remember(counter) { counter?.take() ?: 0 }
    val scheme = MaterialTheme.colorScheme
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    val field = rememberFieldColors(LocalFieldTone.current)
    val look = if (expressive) index.mod(4) else 0
    val (ground, ink) = if (!expressive) {
        field.container to field.content
    } else {
        // Only the accents: in every theme these three are about as bright as each other. The text
        // colors of the containers are not, some themes have them black in the dark.
        when (index.mod(3)) {
            0 -> scheme.primary to scheme.onPrimary
            1 -> scheme.tertiary to scheme.onTertiary
            else -> scheme.secondary to scheme.onSecondary
        }
    }
    val badge = LocalIconBadgeShape.current
    val shape = rememberIconBadgeShape(badge, BADGE_LOBES[look], BADGE_DEPTH[look])
    val bare = badge == IconBadgeShape.NONE
    if (picture != null) {
        Image(
            bitmap = picture,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(if (bare) CircleShape else shape),
        )
        return
    }
    Box(
        modifier = Modifier.size(size).clip(shape).background(if (bare) Color.Transparent else ground),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (bare) scheme.primary else ink
        val glyph = Modifier.size(size * 0.5f)
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = glyph)
        } else if (painter != null) {
            Icon(painter, contentDescription = null, tint = tint, modifier = glyph)
        }
    }
}

/** The ground of a row that stands alone; inside a [SegmentedColumn] the column has drawn it. */
@Composable
private fun Modifier.rowGround(color: Color): Modifier =
    if (LocalSegments.current != null) {
        clip(RoundedCornerShape(INNER))
    } else {
        clip(RoundedCornerShape(OUTER)).background(color)
    }

@Composable
private fun RowScaffold(
    title: String,
    summary: String?,
    modifier: Modifier,
    icon: ImageVector?,
    painter: Painter?,
    enabled: Boolean,
    mono: Boolean,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rowGround(rememberGrounds().row)
            .then(modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .defaultMinSize(minHeight = if (icon != null || painter != null || leading != null) 68.dp else 60.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (leading != null) leading() else if (icon != null || painter != null) RowBadge(icon, painter)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = if (mono) {
                        rowSummaryStyle().copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    } else {
                        rowSummaryStyle()
                    },
                    color = colors.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Opens a page or runs something. [value] is what the setting is set to now; [leading] stands where
 * the icon would, [trailing] where the arrow would.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZeroOneRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    painter: Painter? = null,
    value: String? = null,
    enabled: Boolean = true,
    mono: Boolean = false,
    chevron: ImageVector? = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val click = when {
        onClick == null && onLongClick == null -> Modifier
        onLongClick == null -> Modifier.clickable(enabled = enabled, role = Role.Button) {
            haptic(Haptic.CLICK)
            onClick?.invoke()
        }
        else -> Modifier.combinedClickable(
            enabled = enabled,
            role = Role.Button,
            onLongClick = {
                haptic(Haptic.CONFIRM)
                onLongClick()
            },
            onClick = {
                haptic(Haptic.CLICK)
                onClick?.invoke()
            },
        )
    }
    RowScaffold(title, summary, modifier.then(click), icon, painter, enabled, mono, leading) {
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 124.dp),
            )
        }
        when {
            trailing != null -> trailing()
            chevron != null && onClick != null -> Icon(
                imageVector = chevron,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Turns something on or off. With [onOpen] the row opens a page and only the switch switches;
 * [leading] stands where the icon would.
 */
@Composable
fun ZeroOneSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    painter: Painter? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    onOpen: (() -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val change: (Boolean) -> Unit = {
        haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
        onCheckedChange(it)
    }
    if (onOpen != null) {
        val open = Modifier.clickable(role = Role.Button) {
            haptic(Haptic.CLICK)
            onOpen()
        }
        RowScaffold(title, summary, modifier.then(open), icon, painter, enabled, mono = false, leading = leading) {
            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = change,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = title },
            )
        }
    } else {
        // The whole row is the switch, also for a screen reader
        val toggle = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = change,
        )
        RowScaffold(title, summary, modifier.then(toggle), icon, painter, enabled, mono = false, leading = leading) {
            ExpressiveSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

/**
 * One of two to four choices next to each other. The chosen one turns into a pill. Where a word
 * would not fit, with long names or large text, the choices wrap instead.
 */
@Composable
fun <T> ZeroOneSegments(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ground: Color = rememberGrounds().well,
    onSelect: (T) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fits = remember(options.map { it.second }, maxWidth, style, density) {
            val room = with(density) {
                ((maxWidth - SEGMENT_GAP * (options.size - 1)) / options.size - SEGMENT_SIDE * 2).toPx()
            }
            options.all { (_, label) ->
                label.split(' ').all { measurer.measure(it, style).size.width <= room }
            }
        }
        if (!fits) {
            ZeroOneChips(options, selected, enabled = enabled, ground = ground, onSelect = onSelect)
            return@BoxWithConstraints
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .alpha(if (enabled) 1f else 0.45f)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(SEGMENT_GAP),
        ) {
            options.forEach { (value, label) ->
                Choice(
                    label = label,
                    selected = value == selected,
                    enabled = enabled,
                    ground = ground,
                    minHeight = 52.dp,
                    sidePadding = SEGMENT_SIDE,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { onSelect(value) }
            }
        }
    }
}

private val SEGMENT_GAP = 4.dp
private val SEGMENT_SIDE = 6.dp

/** A choice on its own or among others that wrap. */
@Composable
fun ZeroOneChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    ground: Color = rememberGrounds().well,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
    onClick: () -> Unit,
) {
    Choice(
        label = label,
        selected = selected,
        enabled = enabled,
        ground = ground,
        minHeight = 46.dp,
        sidePadding = 16.dp,
        modifier = modifier,
        icon = icon,
        accent = accent,
        onAccent = onAccent,
        onClick = onClick,
    )
}

/** Something that is on or off, as a chip among others: for a group of small switches. */
@Composable
fun ZeroOneToggleChip(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    ground: Color = rememberGrounds().well,
    onCheckedChange: (Boolean) -> Unit,
) {
    Choice(
        label = label,
        selected = checked,
        enabled = enabled,
        ground = ground,
        minHeight = 46.dp,
        sidePadding = 16.dp,
        modifier = modifier,
        icon = icon,
        role = Role.Switch,
    ) { onCheckedChange(!checked) }
}

/** Something to do, as a chip among others. */
@Composable
fun ZeroOneActionChip(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    ground: Color = rememberGrounds().well,
    onClick: () -> Unit,
) {
    Choice(
        label = label,
        selected = false,
        enabled = enabled,
        ground = ground,
        minHeight = 46.dp,
        sidePadding = 16.dp,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        icon = icon,
        role = Role.Button,
        onClick = onClick,
    )
}

/** One of many choices, as chips that wrap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ZeroOneChips(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ground: Color = rememberGrounds().well,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.alpha(if (enabled) 1f else 0.45f).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            ZeroOneChip(label, value == selected, enabled = enabled, ground = ground) { onSelect(value) }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    ground: Color,
    minHeight: Dp,
    sidePadding: Dp,
    modifier: Modifier,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
    role: Role = Role.RadioButton,
    onClick: () -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animate = LocalAnimationsEnabled.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 8.dp else if (selected) minHeight / 2 else 12.dp,
        animationSpec = expressiveSpring(animate, Spring.DampingRatioMediumBouncy),
        label = "choice_corner",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) accent else ground,
        animationSpec = expressiveSpring(animate),
        label = "choice_bg",
    )
    val ink by animateColorAsState(
        targetValue = if (selected) onAccent else LocalContentColor.current,
        animationSpec = expressiveSpring(animate),
        label = "choice_ink",
    )
    val ripple = androidx.compose.material3.ripple(color = colors.onSurface)
    Row(
        modifier = modifier
            // A bouncy spring may overshoot below zero, which a corner cannot be
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(bg)
            .then(
                when (role) {
                    Role.Switch -> Modifier.toggleable(
                        value = selected,
                        interactionSource = source,
                        indication = ripple,
                        enabled = enabled,
                        role = role,
                    ) {
                        haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                        onClick()
                    }
                    Role.Button -> Modifier.clickable(
                        interactionSource = source,
                        indication = ripple,
                        enabled = enabled,
                        role = role,
                    ) {
                        haptic(Haptic.CLICK)
                        onClick()
                    }
                    else -> Modifier.selectable(
                        selected = selected,
                        interactionSource = source,
                        indication = ripple,
                        enabled = enabled,
                        role = role,
                    ) {
                        haptic(Haptic.CLICK)
                        onClick()
                    }
                },
            )
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = sidePadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One of a list of choices that need a line of explanation. */
data class ZeroOneChoice<T>(
    val value: T,
    val title: String,
    val summary: String? = null,
    val icon: ImageVector? = null,
)

/** The chosen one says so with its color, its shape and a check mark, never with color alone. */
@Composable
fun <T> ZeroOneChoiceList(
    choices: List<ZeroOneChoice<T>>,
    selected: T,
    modifier: Modifier = Modifier,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animate = LocalAnimationsEnabled.current
    val pick = rememberUndoable(
        value = selected,
        text = { value -> choices.firstOrNull { it.value == value }?.title.orEmpty() },
        set = onSelect,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(if (LocalSegments.current != null) 6.dp else 0.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        choices.forEach { choice ->
            val isSelected = choice.value == selected
            val can = enabled(choice.value)
            val ground by animateColorAsState(
                targetValue = if (isSelected) colors.primary else colors.primary.copy(alpha = 0f),
                animationSpec = expressiveSpring(animate),
                label = "choice_ground",
            )
            val ink = if (isSelected) colors.onPrimary else colors.onSurface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (can) 1f else 0.45f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ground)
                    .selectable(selected = isSelected, enabled = can, role = Role.RadioButton) {
                        if (!isSelected) {
                            haptic(Haptic.CLICK)
                            pick(choice.value)
                        }
                    }
                    .defaultMinSize(minHeight = 54.dp)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (choice.icon != null) {
                    Icon(
                        choice.icon,
                        contentDescription = null,
                        tint = if (isSelected) ink else colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(choice.title, style = MaterialTheme.typography.titleMedium, color = ink)
                    if (!choice.summary.isNullOrEmpty()) {
                        Text(
                            choice.summary,
                            style = rowSummaryStyle(),
                            color = if (isSelected) ink.copy(alpha = 0.86f) else colors.onSurfaceVariant,
                        )
                    }
                }
                if (isSelected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

/**
 * Choices as tiles with a picture and a name, [columns] in a row.
 *
 * @param ground what the tiles are made of: the well on a row, the row color on the page itself
 * @param toast whether a choice can be taken back from the message at the bottom
 * @param picture draws a choice in the color it is given, in place of its icon
 */
@Composable
fun <T> ZeroOneChoiceGrid(
    choices: List<ZeroOneChoice<T>>,
    selected: T,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    enabled: Boolean = true,
    ground: Color = rememberGrounds().well,
    toast: Boolean = true,
    picture: (@Composable (ZeroOneChoice<T>, Color) -> Unit)? = null,
    onSelect: (T) -> Unit,
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animate = LocalAnimationsEnabled.current
    val narrow = columns >= 4
    val undoable = rememberUndoable(
        value = selected,
        text = { value -> choices.firstOrNull { it.value == value }?.title.orEmpty() },
        set = onSelect,
    )
    val pick = if (toast) undoable else onSelect
    val inset = if (LocalSegments.current != null) 12.dp else 0.dp
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val label = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 15.sp)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(inset)) {
        // Four tiles in a row are narrow: a word stays in one piece, so all names get smaller
        val small = remember(choices.map { it.title }, maxWidth, density, label) {
            val room = with(density) { ((maxWidth - TILE_GAP * (columns - 1)) / columns - 8.dp).toPx() }
            val words = choices.flatMap { it.title.split(' ', '-') }
            val sizes = if (narrow) listOf(13f, 12f, 11f, 10f, 9f) else listOf(13f)
            sizes.map { label.copy(fontSize = it.sp) }.let { styles ->
                styles.firstOrNull { style -> words.all { measurer.measure(it, style).size.width <= room } }
                    ?: styles.last()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.45f)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        ) {
            choices.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
                ) {
                    row.forEach { choice ->
                        val isSelected = choice.value == selected
                        val tile by animateColorAsState(
                            targetValue = if (isSelected) colors.primary else ground,
                            animationSpec = expressiveSpring(animate),
                            label = "tile_ground",
                        )
                        val corner by animateDpAsState(
                            targetValue = if (isSelected) 28.dp else 12.dp,
                            animationSpec = expressiveSpring(animate),
                            label = "tile_corner",
                        )
                        val ink = if (isSelected) colors.onPrimary else colors.onSurface
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                                .background(tile)
                                .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton) {
                                    if (!isSelected) {
                                        haptic(Haptic.CLICK)
                                        pick(choice.value)
                                    }
                                }
                                .defaultMinSize(minHeight = 84.dp)
                                .padding(horizontal = if (narrow) 4.dp else 12.dp, vertical = if (narrow) 6.dp else 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 8.dp, Alignment.CenterVertically),
                        ) {
                            if (picture != null) {
                                picture(choice, ink)
                            } else if (choice.icon != null) {
                                Icon(choice.icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
                            }
                            if (narrow) {
                                Text(
                                    choice.title,
                                    style = small,
                                    color = ink,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    choice.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ink,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val TILE_GAP = 4.dp
