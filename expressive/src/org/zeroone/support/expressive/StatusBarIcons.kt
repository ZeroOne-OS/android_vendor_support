/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import java.util.WeakHashMap

/** Up to this luminance white has a contrast of 4.5:1 or more, above it black has. */
private const val HALFWAY = 0.183f

/**
 * Whether black is easier to see than white on [ground]: the one rule for the icons of the status
 * bar and for text. The theme cannot tell, the system has bright colors in the dark theme and dark
 * ones in the light theme.
 */
fun darkIconsOn(ground: Color): Boolean = ground.luminance() > HALFWAY

/** What a page has below the status bar. */
private class PageGround(ground: Color) {
    var ground by mutableStateOf(ground)
}

/** The pages in each window. There are two while one makes way for another; the last is in front. */
private val pagesOf = WeakHashMap<Window, SnapshotStateList<PageGround>>()

private fun Window.pages() = pagesOf.getOrPut(this) { mutableStateListOf() }

private tailrec fun Context.window(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.window()
    else -> null
}

private fun Window.updateStatusBarIcons() {
    val page = pages().lastOrNull()
    WindowCompat.getInsetsController(this, decorView).isAppearanceLightStatusBars =
        if (page != null) darkIconsOn(page.ground) else !context.resources.configuration.isNightModeActive
}

/**
 * Makes the icons of the status bar black or white, whichever is easier to see on [ground], the
 * color below them. A [ZeroOnePage] does this itself; a page of another kind has to call it.
 */
@Composable
fun StatusBarIcons(ground: Color) {
    val context = LocalContext.current
    val window = remember(context) { context.window() } ?: return
    val configuration = LocalConfiguration.current
    val page = remember(window) { PageGround(ground) }
    DisposableEffect(window, page) {
        window.pages().add(page)
        window.updateStatusBarIcons()
        onDispose {
            window.pages().remove(page)
            window.updateStatusBarIcons()
        }
    }
    LaunchedEffect(window, page, ground, configuration) {
        page.ground = ground
        window.updateStatusBarIcons()
    }
}

/** What the page in front has below the status bar, or null when no page has said so. */
@Composable
internal fun groundOfPage(): Color? {
    val context = LocalContext.current
    val window = remember(context) { context.window() }
    return window?.pages()?.lastOrNull()?.ground
}
