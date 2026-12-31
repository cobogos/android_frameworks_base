/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.View

/**
 * The Action Center comes down from the top of the screen in one piece, and goes back up the same
 * way. Android unfolds its panel in place instead: each part grows, fades, or slides by its own
 * rule. So those parts are told that the panel is open from the first pixel, and what moves is the
 * whole of it.
 */
class ActionCenterSheet(private val parts: () -> List<View?>) {
    /** Whether it moves in one piece now. A notification that is dragged open keeps Android's way. */
    var isWhole = false
        private set

    private var fraction = 0f

    /**
     * Call it before the parts hear of [newFraction], which goes from 0, closed, to 1, open.
     *
     * @param possible the phone is unlocked and the panel is as wide as the screen
     * @param fromNotification a notification at the top of the screen is opening the panel
     */
    fun moveTo(newFraction: Float, possible: Boolean, fromNotification: Boolean) {
        // Decided at either end and kept in between, so that it never changes halfway.
        if (!possible) {
            isWhole = false
        } else if (newFraction >= 1f) {
            isWhole = true
        } else if (fraction <= 0f || newFraction <= 0f) {
            isWhole = !fromNotification
        }
        fraction = newFraction
        parts().forEach { part -> part?.let { it.translationY = offset(it.rootView.height) } }
    }

    /** How open the parts believe the panel is. */
    fun shownFraction(): Float = if (isWhole && fraction > 0f) 1f else fraction

    /** How far above its place the sheet is, on a screen that is [height] tall. */
    fun offset(height: Int): Float = if (isWhole && fraction > 0f) (fraction - 1f) * height else 0f
}
