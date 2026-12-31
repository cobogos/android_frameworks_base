/*
 * Copyright (C) 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.shade

import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintSet
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.res.R

/** Standard implementation of [CombinedShadeHeadersConstraintManager]. */
@SysUISingleton
object CombinedShadeHeadersConstraintManagerImpl : CombinedShadeHeadersConstraintManager {

    override fun privacyChipVisibilityConstraints(chipVisible: Boolean): ConstraintsChanges {
        val headerIconsVisibility = if (chipVisible) View.INVISIBLE else View.VISIBLE
        return ConstraintsChanges(
            qqsConstraintsChanges = {
                setVisibility(R.id.shade_header_system_icons, headerIconsVisibility)
            }
        )
    }

    override fun emptyCutoutConstraints(): ConstraintsChanges {
        return ConstraintsChanges(
            qqsConstraintsChanges = {
                // CobogOS: the icons end where the clock begins (res/xml/qqs_header.xml).
                connect(R.id.shade_header_system_icons, ConstraintSet.END, R.id.clock, ConstraintSet.START)
                setHorizontalBias(R.id.shade_header_system_icons, 0f)
                constrainWidth(R.id.shade_header_system_icons, ViewGroup.LayoutParams.WRAP_CONTENT)
                constrainedWidth(R.id.shade_header_system_icons, true)
            }
        )
    }

    override fun edgesGuidelinesConstraints(
        cutoutStart: Int,
        paddingStart: Int,
        cutoutEnd: Int,
        paddingEnd: Int,
    ): ConstraintsChanges {
        val change: ConstraintChange = {
            setGuidelineBegin(R.id.begin_guide, Math.max(cutoutStart - paddingStart, 0))
            setGuidelineEnd(R.id.end_guide, Math.max(cutoutEnd - paddingEnd, 0))
        }
        return ConstraintsChanges(
            qqsConstraintsChanges = change,
            qsConstraintsChanges = change,
            largeScreenConstraintsChanges = change,
        )
    }

    override fun centerCutoutConstraints(rtl: Boolean, offsetFromEdge: Int): ConstraintsChanges {
        val centerStart = if (!rtl) R.id.center_left else R.id.center_right
        val centerEnd = if (!rtl) R.id.center_right else R.id.center_left
        // Use guidelines to block the center cutout area.
        return ConstraintsChanges(
            qqsConstraintsChanges = {
                setGuidelineBegin(centerStart, offsetFromEdge)
                setGuidelineEnd(centerEnd, offsetFromEdge)
                // CobogOS: the icons are at the start of the screen, and stop at the cutout.
                // The guidelines are not placed until the header is laid out again, so they do not help.
                connect(R.id.shade_header_system_icons, ConstraintSet.END, R.id.clock, ConstraintSet.START)
                if (offsetFromEdge > 0) constrainMaxWidth(R.id.shade_header_system_icons, offsetFromEdge)
                setHorizontalBias(R.id.shade_header_system_icons, 0f)
                constrainedWidth(R.id.shade_header_system_icons, true)
            },
            qsConstraintsChanges = {
                setGuidelineBegin(centerStart, offsetFromEdge)
                setGuidelineEnd(centerEnd, offsetFromEdge)
                connect(R.id.privacy_container, ConstraintSet.START, centerEnd, ConstraintSet.END)
            },
        )
    }
}
