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
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import java.util.WeakHashMap

/** A page and whether the icons above it are dark. */
private class PageIcons(var dark: Boolean)

/** The pages in each window. There are two while one makes way for another; the last is in front. */
private val pagesOf = WeakHashMap<Window, MutableList<PageIcons>>()

private tailrec fun Context.window(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.window()
    else -> null
}

private fun Window.updateStatusBarIcons() {
    val page = pagesOf[this]?.lastOrNull()
    WindowCompat.getInsetsController(this, decorView).isAppearanceLightStatusBars =
        page?.dark ?: !context.resources.configuration.isNightModeActive
}

/**
 * Makes the icons of the status bar as dark or as bright as [ink], the text on [ground]. The theme
 * cannot tell: a field of color may be bright in the dark theme, where white icons vanish on it.
 * A [ZeroOnePage] does this itself; a page of another kind, such as a photo over the whole display,
 * has to call it.
 */
@Composable
fun StatusBarIcons(ground: Color, ink: Color) {
    val context = LocalContext.current
    val window = remember(context) { context.window() } ?: return
    val configuration = LocalConfiguration.current
    val dark = ink.luminance() < ground.luminance()
    val page = remember(window) { PageIcons(dark) }
    DisposableEffect(window, page) {
        pagesOf.getOrPut(window) { mutableListOf() }.add(page)
        window.updateStatusBarIcons()
        onDispose {
            val pages = pagesOf[window]
            pages?.remove(page)
            if (pages.isNullOrEmpty()) pagesOf.remove(window)
            window.updateStatusBarIcons()
        }
    }
    LaunchedEffect(window, page, dark, configuration) {
        page.dark = dark
        window.updateStatusBarIcons()
    }
}
