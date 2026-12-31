/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

private const val ZERO = "zero"

/** The zero of "0ne" where a word starts with it, as in "0ne Sound"; not the one in "10ne". */
private val BRAND_WORD = Regex("(?<![\\p{L}\\p{N}])0(?=ne(?![\\p{L}\\p{N}]))")

/** The slashed zero of the ZeroOne logo, cut to its own edges so that it stands like a digit. */
private val SlashedZero: ImageVector by lazy {
    val ink = SolidColor(Color.Black)
    ImageVector.Builder(
        name = "SlashedZero",
        defaultWidth = 13.8.dp,
        defaultHeight = 18.3.dp,
        viewportWidth = 13.8f,
        viewportHeight = 18.3f,
    )
        .addGroup(translationX = -5.1f, translationY = -2.85f)
        .addPath(
            pathData = addPathNodes("M14.3,4.65 A4.4,4.4 0,0 0,7.6 8.4 L7.6,13.45"),
            stroke = ink,
            strokeLineWidth = 2.3f,
        )
        .addPath(
            pathData = addPathNodes("M16.4,10.55 L16.4,15.6 A4.4,4.4 0,0 1,9.7 19.35"),
            stroke = ink,
            strokeLineWidth = 2.3f,
        )
        .addPath(
            pathData = addPathNodes("M5.1,19.7 L5.1,17.3 L18.9,4.3 L18.9,6.7 Z"),
            fill = ink,
        )
        .clearGroup()
        .build()
}

/**
 * Text in which the zero of "0ne" is the slashed zero of the logo. It has the height of a digit
 * and the color of the text around it, and is still read out and copied as "0".
 */
@Composable
internal fun BrandText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val parts = remember(text) { text.split(BRAND_WORD) }
    if (parts.size == 1) {
        Text(text = text, style = style, maxLines = maxLines, overflow = overflow, modifier = modifier)
        return
    }
    val branded = remember(parts) {
        buildAnnotatedString {
            parts.forEachIndexed { index, part ->
                if (index > 0) appendInlineContent(ZERO, "0")
                append(part)
            }
        }
    }
    Text(
        text = branded,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        inlineContent = remember {
            mapOf(
                ZERO to InlineTextContent(
                    Placeholder(0.61.em, 0.71.em, PlaceholderVerticalAlign.AboveBaseline)
                ) {
                    Icon(SlashedZero, contentDescription = null, modifier = Modifier.fillMaxSize())
                }
            )
        },
        modifier = modifier,
    )
}
