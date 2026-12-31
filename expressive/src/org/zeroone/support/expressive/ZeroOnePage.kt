/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Wider than this, a page keeps its lines short and leaves the rest of the window empty. */
private val PAGE_WIDTH = 640.dp
private val SIDE = 12.dp

/** The colors of the field a composable stands in, or null outside of one. */
val LocalField = compositionLocalOf<FieldColors?> { null }

/** A round button of the bar above a page. */
@Composable
fun ZeroOneBarButton(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    val field = rememberFieldColors(LocalFieldTone.current)
    val animate = LocalAnimationsEnabled.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 14.dp else 24.dp,
        animationSpec = expressiveSpring(animate, Spring.DampingRatioMediumBouncy),
        label = "bar_button",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = if (expressive) field.container else Color.Transparent,
        contentColor = field.content.copy(alpha = if (enabled) 1f else 0.4f),
        modifier = modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, modifier = Modifier.size(24.dp))
        }
    }
}

/** The bar above a page: it stays while the page scrolls, so the way back is always there. */
@Composable
private fun PageBar(
    title: String,
    onBack: (() -> Unit)?,
    ground: Color,
    ink: Color,
    start: Dp,
    end: Dp,
    actions: @Composable RowScope.() -> Unit,
) {
    StatusBarIcons(ground)
    CompositionLocalProvider(LocalContentColor provides ink) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ground)
                .statusBarsPadding()
                .defaultMinSize(minHeight = 60.dp)
                .padding(start = (start - 4.dp).coerceAtLeast(0.dp), end = (end - 4.dp).coerceAtLeast(0.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onBack != null) {
                ZeroOneBarButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = systemText("action_bar_up_description", "Back"),
                    onClick = onBack,
                )
            }
            BrandText(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBack != null) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp)
                    .semantics { heading() },
            )
            actions()
        }
    }
}

/** The same bar for a page that is not a list of rows, such as a log that scrolls by itself. */
@Composable
fun ZeroOneTopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val grounds = rememberGrounds()
    val field = rememberFieldColors(LocalFieldTone.current)
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    PageBar(
        title = title,
        onBack = onBack,
        ground = if (expressive) grounds.page else field.container,
        ink = if (expressive) MaterialTheme.colorScheme.onSurface else field.content,
        start = SIDE,
        end = SIDE,
        actions = actions,
    )
}

/** Lets an item of a padded list reach the edges of the window. */
private fun Modifier.bleed(start: Dp, end: Dp): Modifier = layout { measurable, constraints ->
    val before = start.roundToPx()
    val width = constraints.maxWidth + before + end.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-before, 0) }
}

/**
 * The colored top of a page. In the ZeroOne look it goes on from the bar and ends in a slanted
 * edge; in the expressive one it is a rounded field of its own. [flush] lets [content] reach its
 * lower edge.
 */
@Composable
private fun PageField(
    colors: FieldColors,
    start: Dp,
    end: Dp,
    flush: Boolean,
    content: (@Composable ColumnScope.() -> Unit)?,
) {
    if (LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE) {
        if (content == null) return
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(40.dp))
                .background(colors.container)
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (flush) 0.dp else 24.dp),
            content = content,
        )
    } else {
        val slash = remember { SlashFieldShape() }
        Column(
            modifier = Modifier
                .bleed(start, end)
                .fillMaxWidth()
                .clip(slash)
                .background(colors.container)
                .padding(
                    start = start + 8.dp,
                    end = end + 8.dp,
                    top = if (content == null) 0.dp else 6.dp,
                    bottom = if (flush) 0.dp else if (content == null) 36.dp else 48.dp,
                ),
            content = content ?: {},
        )
    }
}

/**
 * A field without a page of its own, as wide as its place: for lists that are not made of
 * composables, such as the pages of Settings.
 */
@Composable
fun ZeroOneField(
    modifier: Modifier = Modifier,
    tone: FieldTone = LocalFieldTone.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val field = rememberFieldColors(tone)
    CompositionLocalProvider(
        LocalFieldTone provides tone,
        LocalField provides field,
        LocalContentColor provides field.content,
    ) {
        Box(modifier.fillMaxWidth().padding(horizontal = SIDE)) {
            PageField(field, SIDE, SIDE, flush = false, content = content)
        }
    }
}

/**
 * A page: the bar, the field with what matters most, then groups of rows. The field is always the
 * first item of the list, also when it is empty, so the items of [content] start at 1.
 *
 * @param subtitle a sentence on the field, above [hero] when there is one
 * @param hero what the field shows
 */
@Composable
fun ZeroOnePage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    tone: FieldTone = LocalFieldTone.current,
    subtitle: String? = null,
    hero: (@Composable ColumnScope.() -> Unit)? = null,
    heroFlush: Boolean = false,
    bottomPadding: Dp = 28.dp,
    listState: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val grounds = rememberGrounds()
    val field = rememberFieldColors(tone)
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()
    val spare = ((LocalConfiguration.current.screenWidthDp.dp - PAGE_WIDTH) / 2).coerceAtLeast(SIDE)
    val start = maxOf(spare, insets.calculateStartPadding(direction) + SIDE)
    val end = maxOf(spare, insets.calculateEndPadding(direction) + SIDE)
    CompositionLocalProvider(
        LocalFieldTone provides tone,
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = modifier.fillMaxSize().background(grounds.page)) {
            PageBar(
                title = title,
                onBack = onBack,
                ground = if (expressive) grounds.page else field.container,
                ink = if (expressive) MaterialTheme.colorScheme.onSurface else field.content,
                start = start,
                end = end,
                actions = actions,
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                state = listState,
                contentPadding = PaddingValues(
                    start = start,
                    end = end,
                    bottom = insets.calculateBottomPadding() + bottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "__field__") {
                    val body: (@Composable ColumnScope.() -> Unit)? = when {
                        hero != null && !subtitle.isNullOrBlank() -> {
                            {
                                FieldText(subtitle)
                                Spacer(Modifier.height(14.dp))
                                hero()
                            }
                        }
                        hero != null -> hero
                        !subtitle.isNullOrBlank() -> {
                            { FieldText(subtitle) }
                        }
                        else -> null
                    }
                    CompositionLocalProvider(
                        LocalContentColor provides field.content,
                        LocalField provides field,
                    ) {
                        // Never nothing at all: the list keeps its place by its first item
                        Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 1.dp)) {
                            PageField(field, start, end, heroFlush && hero != null, body)
                        }
                    }
                }
                content()
            }
        }
    }
}

/** The one short sentence a field is there for. */
@Composable
fun FieldTitle(text: String, modifier: Modifier = Modifier) {
    val expressive = LocalZeroOneStyle.current == ZeroOneStyle.EXPRESSIVE
    BrandText(
        text = text,
        style = MaterialTheme.typography.displaySmall.copy(
            fontSize = if (expressive) 32.sp else 30.sp,
            lineHeight = if (expressive) 36.sp else 34.sp,
        ),
        modifier = modifier.semantics { heading() },
    )
}

/** What the sentence above means, in smaller text. */
@Composable
fun FieldText(text: String, modifier: Modifier = Modifier) {
    val muted = LocalField.current?.muted ?: MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
        color = muted,
        modifier = modifier,
    )
}

/** A field that says something: the sentence and its meaning, with a [mark] beside them. */
@Composable
fun FieldStatement(
    title: String,
    text: String?,
    modifier: Modifier = Modifier,
    mark: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            FieldTitle(title)
            if (!text.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                FieldText(text)
            }
        }
        mark?.invoke()
    }
}

/** A place the bar at the bottom leads to. */
@Immutable
data class NavPlace(val key: String, val label: String, val icon: ImageVector)

/** Room a page must leave under its last row for [ZeroOneNavBar]. */
val NAV_BAR_ROOM = 116.dp

/**
 * The bar that floats above the bottom edge, where a thumb reaches it. Every place shows its icon
 * and its name all the time: a name that only appears once chosen cannot help to choose.
 *
 * @param fade whether rows fade out behind the bar; not over a picture, which stays visible
 */
@Composable
fun ZeroOneNavBar(
    places: List<NavPlace>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    fade: Boolean = true,
) {
    val grounds = rememberGrounds()
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(33.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (fade) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0f to grounds.page.copy(alpha = 0f),
                            0.6f to grounds.page.copy(alpha = 0.94f),
                            1f to grounds.page,
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 22.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(elevation = if (dark) 10.dp else 8.dp, shape = shape)
                .background(if (dark) grounds.well else grounds.row, shape)
                .padding(6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            places.forEach { place ->
                NavPlaceButton(place, place.key == selected, Modifier.weight(1f)) { onSelect(place.key) }
            }
        }
    }
}

@Composable
private fun NavPlaceButton(place: NavPlace, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val animate = LocalAnimationsEnabled.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 14.dp else 27.dp,
        animationSpec = expressiveSpring(animate, Spring.DampingRatioMediumBouncy),
        label = "place_corner",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.primary.copy(alpha = 0f),
        animationSpec = expressiveSpring(animate),
        label = "place_bg",
    )
    val ink by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = expressiveSpring(animate),
        label = "place_ink",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(bg)
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = ripple(color = colors.primary),
                role = Role.Tab,
            ) {
                haptic(Haptic.CLICK)
                onClick()
            }
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(place.icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        // Long names and large text get smaller instead of losing their end
        Text(
            text = place.label,
            color = ink,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
            fontWeight = FontWeight.SemiBold,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
