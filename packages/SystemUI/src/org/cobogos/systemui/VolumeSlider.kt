/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package org.cobogos.systemui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.dimensionResource
import org.cobogos.brise.resources.R as BriseR

/** The thin track of the volume, along the longer side. */
@Composable
fun VolumeTrack(isVertical: Boolean) {
    val thickness = dimensionResource(BriseR.dimen.brise_size_slider)
    val radius = dimensionResource(BriseR.dimen.brise_radius_inner)
    val color = Brise.border
    Box(
        Modifier.fillMaxSize().drawBehind {
            val across = thickness.toPx()
            drawRoundRect(
                color,
                if (isVertical) Offset((size.width - across) / 2, 0f) else Offset(0f, (size.height - across) / 2),
                if (isVertical) Size(across, size.height) else Size(size.width, across),
                CornerRadius(radius.toPx().coerceAtMost(across / 2)),
            )
        }
    )
}

/** What is dragged. In Classic it is a square. */
@Composable
fun VolumeThumb() {
    Box(
        Modifier.size(dimensionResource(BriseR.dimen.brise_size_slider_thumb))
            .background(Brise.accentFill, RoundedCornerShape(dimensionResource(BriseR.dimen.brise_radius_inner)))
    )
}
