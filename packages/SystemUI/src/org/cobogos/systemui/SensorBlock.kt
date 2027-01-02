/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.R as AndroidR
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LevelListDrawable
import android.widget.ImageView
import com.android.systemui.keyguard.ui.view.DeviceEntryIconView
import com.android.systemui.keyguard.ui.view.DeviceEntryIconView.IconType
import org.cobogos.brise.resources.R as BriseR

/** What the lock screen shows of the ways in that need no swipe. */
enum class Sensor {
    /** Nothing: there is none, or it is on a button or on the back. */
    NONE,

    /** A block where the sensor is under the glass. The maker of the phone says where. */
    UNDER_GLASS,

    /** A block over the hint. It looks by itself. */
    FACE,
}

/** Under the glass the fingerprint has its block, and a face that is recognized opens the same one. */
fun sensorOf(underGlass: Boolean, face: Boolean): Sensor =
    when {
        underGlass -> Sensor.UNDER_GLASS
        face -> Sensor.FACE
        else -> Sensor.NONE
    }

/** The block of the fingerprint and of the face. Android's own view keeps the work and says the state. */
object SensorBlock {
    /** The icon, as a share of the block. */
    private const val ICON = 0.53f

    fun shape(context: Context) =
        GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = context.resources.getDimension(BriseR.dimen.brise_radius_surface)
        }

    /** It takes the Accent once the phone knows who it is. */
    fun paint(view: DeviceEntryIconView, type: IconType) {
        val color =
            when (type) {
                IconType.UNLOCK -> view.context.getColor(AndroidR.color.system_primary_container_dark)
                IconType.NONE -> Color.TRANSPARENT
                else -> Unlock.KEY
            }
        view.bgView.imageTintList = ColorStateList.valueOf(color)
        view.iconView.imageTintList = ColorStateList.valueOf(Color.WHITE)
    }

    /** What a sensor that is not open shows: a lock where the finger goes, or a face with [Sensor.FACE]. */
    @JvmStatic
    fun locked(context: Context) =
        LevelListDrawable().apply {
            addLevel(0, 0, context.getDrawable(BriseR.drawable.brise_icon_lock))
            addLevel(1, 1, context.getDrawable(BriseR.drawable.brise_icon_face))
        }

    fun show(view: DeviceEntryIconView, sensor: Sensor) =
        view.iconView.setImageLevel(if (sensor == Sensor.FACE) 1 else 0)

    /** The sensor of each phone has its own size, and the icon follows it. */
    fun fit(icon: ImageView, side: Int) {
        val around = (side * (1 - ICON) / 2).toInt()
        icon.setPadding(around, around, around, around)
    }
}
