/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.LayoutDirection
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryColors
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryGlyph
import org.cobogos.brise.resources.R as BriseR

/**
 * The battery of the status bar: one block, solid as far as the charge goes, with the sign of its
 * state whole beside it. The drawing is the one of brise/icons/status in the cobogos repository.
 *
 * It takes the color of the icons beside it, except when the charge is critical.
 */
@Composable
fun StatusBattery(
    state: BatteryGlyph?,
    level: () -> Int?,
    digits: () -> List<BatteryGlyph>,
    isFull: () -> Boolean,
    colors: () -> BatteryColors,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
) {
    val errorOnDark = colorResource(BriseR.color.brise_color_semantic_error_on_dark)
    val errorOnLight = colorResource(BriseR.color.brise_color_semantic_error_on_light)
    val beside = state != null
    val width = if (beside) BLOCK_WIDTH + GAP + SIGN_BESIDE else BLOCK_WIDTH
    val sign = remember(state) { state?.let(::signOf) }

    Canvas(
        // Offscreen, so that what is solid replaces what is off, and not the wallpaper.
        modifier =
            modifier
                .aspectRatio(width / BOX_HEIGHT, matchHeightConstraintsFirst = true)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        contentDescription = contentDescription,
    ) {
        val ofIcons = colors()
        val onLight = ofIcons is BatteryColors.LightTheme
        val color =
            when (ofIcons) {
                BatteryColors.LightTheme.Error -> errorOnLight
                BatteryColors.DarkTheme.Error -> errorOnDark
                else -> ofIcons.attribution
            }
        val mirrored = layoutDirection == LayoutDirection.Rtl
        val glyphs = digits()
        val full = if (isFull()) BLOCK_WIDTH else BLOCK_WIDTH * (level() ?: 0).coerceIn(0, 100) / 100f
        val start = if (beside && mirrored) SIGN_BESIDE + GAP else 0f

        withTransform({ scale(size.height / BOX_HEIGHT, size.height / BOX_HEIGHT, Offset.Zero) }) {
            block(color.copy(alpha = color.alpha * OFF), start, BLOCK_WIDTH)
            // Drawn over what is off, so it has to replace it and not add to it.
            block(color, if (mirrored) start + BLOCK_WIDTH - full else start, full)
            if (glyphs.isNotEmpty()) digits(glyphs, start, onLight)
            if (sign != null) {
                sign(sign, if (mirrored) SIGN_BESIDE / 2 else width - SIGN_BESIDE / 2, color)
            }
        }
    }
}

private fun DrawScope.block(color: Color, left: Float, width: Float) =
    drawRect(color, Offset(left, BLOCK_TOP), Size(width, BLOCK_HEIGHT), blendMode = BlendMode.Src)

private fun DrawScope.sign(sign: Path, center: Float, color: Color) =
    withTransform({
        translate(center - SIGN_CENTER, 0f)
        scale(SIGN_SCALE, SIGN_SCALE, Offset(SIGN_CENTER, BOX_HEIGHT / 2))
    }) {
        drawPath(sign, color)
    }

/** The percentage: Android's own digits, made for a frame 13 tall, in the color that reads over the block. */
private fun DrawScope.digits(glyphs: List<BatteryGlyph>, start: Float, onLight: Boolean) {
    val scale = BLOCK_HEIGHT / DIGITS_FRAME
    val between = 0.8f
    var left = start + (BLOCK_WIDTH - scale * (glyphs.sumOf { it.width.toDouble() }.toFloat() + between * (glyphs.size - 1))) / 2
    for (glyph in glyphs) {
        withTransform({
            translate(left, BLOCK_TOP + (BLOCK_HEIGHT - glyph.height * scale) / 2)
            scale(scale, scale, Offset.Zero)
        }) {
            drawPath(glyph.path, if (onLight) Color.White else Color.Black)
        }
        left += (glyph.width + between) * scale
    }
}

/** The bolt is Brise's. The other signs are Android's, set to the height of the block. */
private fun signOf(state: BatteryGlyph): Path {
    if (state is BatteryGlyph.Bolt) return BOLT
    val scale = SIGN_HEIGHT / state.height
    return Path().apply {
        addPath(state.path)
        transform(
            androidx.compose.ui.graphics.Matrix().apply {
                translate(SIGN_CENTER - state.width * scale / 2, (BOX_HEIGHT - SIGN_HEIGHT) / 2)
                scale(scale, scale)
            }
        )
    }
}

// In the 16 by 16 box of the icons, less the margins above and below the tallest of them.
private const val BOX_HEIGHT = 12f
private const val BLOCK_WIDTH = 15f
private const val BLOCK_HEIGHT = 8f
private const val BLOCK_TOP = 2f
private const val OFF = 0.3f
private const val GAP = 1f
private const val SIGN_BESIDE = 6f
private const val SIGN_SCALE = 0.72f
private const val SIGN_CENTER = 7.5f
private const val SIGN_HEIGHT = 6f
private const val DIGITS_FRAME = 13f

private val BOLT =
    Path().apply {
        moveTo(9.1f, -0.7f)
        for ((x, y) in listOf(9.5f to -0.7f, 8.4f to 4.7f, 11.7f to 4.7f, 6.4f to 12.7f, 6f to 12.7f, 7.2f to 7.2f, 3.9f to 7.2f)) lineTo(x, y)
        close()
    }
