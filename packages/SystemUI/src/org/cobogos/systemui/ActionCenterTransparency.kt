/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings

/** The user sets how transparent the Action Center is, in Personalization. Home writes here how opaque that leaves it. */
object ActionCenterTransparency {
    private const val SETTING = "cobogos_action_center_opacity"

    /** The end of the slider in Home, the token actionCenter.opacityLeast. */
    private const val LEAST = 86

    /** How opaque the whole background is, from 0 to 1, over the app that is behind it. */
    @JvmStatic
    fun opacity(context: Context): Float =
        opacityOf(Settings.Secure.getIntForUser(context.contentResolver, SETTING, 100, UserHandle.USER_CURRENT))

    internal fun opacityOf(percent: Int): Float = percent.coerceIn(LEAST, 100) / 100f

    @JvmStatic
    fun whenChanged(context: Context, handler: Handler, action: Runnable) =
        context.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(SETTING),
            false,
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = action.run()
            },
            UserHandle.USER_ALL,
        )
}
