/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val SHOWN_MILLIS = 4500L

/** Says what a tap has just changed and takes it back on request. */
@Stable
class ZeroOneToastState {
    internal class Message(val text: String, val undo: (() -> Unit)?)

    internal var message by mutableStateOf<Message?>(null)

    /** [undo] puts everything back as it was; without it the toast only says something. */
    fun show(text: String, undo: (() -> Unit)? = null) {
        message = Message(text, undo)
    }

    fun clear() {
        message = null
    }
}

/** Where rows say what they changed. Null where nobody shows it. */
val LocalZeroOneToast = staticCompositionLocalOf<ZeroOneToastState?> { null }

/** Shows what [state] has to say; put it above the bottom bar. */
@Composable
fun ZeroOneToastHost(state: ZeroOneToastState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val accessibility = LocalAccessibilityManager.current
    val message = state.message
    // The system has this word in every language already
    val undoLabel = remember(context, context.resources.configuration) {
        val id = context.resources.getIdentifier("undo", "string", "android")
        if (id != 0) context.getString(id) else "Undo"
    }
    // What was shown last stays readable while it leaves
    val last = remember { arrayOfNulls<ZeroOneToastState.Message>(1) }
    if (message != null) last[0] = message
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val hasUndo = message.undo != null
        delay(
            accessibility?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = SHOWN_MILLIS,
                containsIcons = false,
                containsText = true,
                containsControls = hasUndo,
            ) ?: SHOWN_MILLIS,
        )
        if (state.message === message) state.clear()
    }
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        val shown = message ?: last[0] ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(27.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 54.dp)
                    .padding(start = 20.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = shown.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (shown.undo != null) {
                    TextButton(
                        onClick = {
                            haptic(Haptic.CLICK)
                            state.clear()
                            shown.undo.invoke()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.inversePrimary,
                        ),
                    ) {
                        Text(undoLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private class Asked(val value: Any?, val before: Any?)

/**
 * Wraps [set] so that a change can be taken back. The toast comes only once [value] really is what
 * was asked for: a change that failed, or that a dialog still has to confirm, offers no undo.
 *
 * @param text what to say about a value, such as "Battery icon: Ring"
 */
@Composable
fun <T> rememberUndoable(value: T, text: @Composable (T) -> String, set: (T) -> Unit): (T) -> Unit {
    val toast = LocalZeroOneToast.current
    val latest by rememberUpdatedState(set)
    val now by rememberUpdatedState(value)
    val said = text(value)
    val asked = remember { arrayOfNulls<Asked>(1) }
    LaunchedEffect(value) {
        val request = asked[0] ?: return@LaunchedEffect
        if (request.value != value) return@LaunchedEffect
        asked[0] = null
        @Suppress("UNCHECKED_CAST")
        val before = request.before as T
        toast?.show(said) { latest(before) }
    }
    return remember {
        { next: T ->
            if (next != now) asked[0] = Asked(next, now)
            latest(next)
        }
    }
}
