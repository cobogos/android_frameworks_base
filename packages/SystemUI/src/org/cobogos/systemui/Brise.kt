/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.graphics.Typeface
import android.view.animation.AnimationUtils
import androidx.annotation.DimenRes
import androidx.annotation.StyleRes
import androidx.compose.animation.core.Easing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.cobogos.brise.resources.R as BriseR

/**
 * Brise in SystemUI. Sizes and type come from the Brise Tokens, by name. Colors come from Android's
 * roles, which CobogOS gives the values of Brise: that is what follows the Accent and the theme.
 */
internal object Brise {
    val accentFill: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

    val onAccent: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimaryContainer

    val surfaceRaised: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHighest

    val border: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

    val textPrimary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface

    val textSecondary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant

    /** The easing of almost every motion. */
    val easing: Easing
        @Composable
        get() {
            val context = LocalContext.current
            return remember(context) {
                val curve = AnimationUtils.loadInterpolator(context, BriseR.interpolator.brise_motion_easing_standard)
                Easing(curve::getInterpolation)
            }
        }

    /** A Brise Token that is a plain number. */
    @Composable
    fun number(@DimenRes token: Int): Float {
        val resources = LocalResources.current
        return remember(token, resources) { resources.getFloat(token) }
    }

    private val attributes =
        intArrayOf(
                android.R.attr.fontFamily,
                android.R.attr.textFontWeight,
                android.R.attr.textSize,
                android.R.attr.letterSpacing,
                android.R.attr.lineHeight,
            )
            .sortedArray()

    /** One of the styles named Brise.Type. */
    @Composable
    fun type(@StyleRes style: Int): TextStyle {
        val context = LocalContext.current
        val density = LocalDensity.current
        val configuration = LocalConfiguration.current
        return remember(style, context, density, configuration) {
            val values = context.obtainStyledAttributes(style, attributes)
            fun index(attribute: Int) = attributes.indexOf(attribute)
            val family = Typeface.create(values.getString(index(android.R.attr.fontFamily)), Typeface.NORMAL)
            val weight = values.getInt(index(android.R.attr.textFontWeight), 400)
            val pixels = density.density * density.fontScale
            TextStyle(
                    fontFamily = FontFamily(Typeface.create(family, weight, false)),
                    fontSize = (values.getDimension(index(android.R.attr.textSize), 0f) / pixels).sp,
                    lineHeight = (values.getDimension(index(android.R.attr.lineHeight), 0f) / pixels).sp,
                    letterSpacing = values.getFloat(index(android.R.attr.letterSpacing), 0f).em,
                )
                .also { values.recycle() }
        }
    }
}
