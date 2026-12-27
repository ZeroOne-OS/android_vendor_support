/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity

/**
 * A sheet from the bottom edge that keeps the status bar readable. It is a window of its own and
 * would color the icons for its own text, but they lie on the page behind it, which is darkened and
 * may have any color. Only a sheet that is as tall as the display has them on itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroOneSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color = rememberGrounds().page,
    contentColor: Color = contentColorFor(containerColor),
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val plain = rememberGrounds().page
    val scrim = BottomSheetDefaults.ScrimColor
    val behind = scrim.compositeOver(groundOfPage() ?: plain)
    val bar = WindowInsets.statusBars.getTop(LocalDensity.current)
    val atTop by remember(sheetState, bar) {
        // The sheet has no place before its first layout
        derivedStateOf { runCatching { sheetState.requireOffset() }.getOrDefault(Float.MAX_VALUE) < bar / 2f }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = containerColor,
        contentColor = contentColor,
        scrimColor = scrim,
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = darkIconsOn(if (atTop) containerColor else behind),
            isAppearanceLightNavigationBars = darkIconsOn(containerColor),
        ),
        content = content,
    )
}
