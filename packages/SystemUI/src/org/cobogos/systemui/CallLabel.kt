/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.app.Notification
import android.app.Person
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel.Content
import org.cobogos.brise.resources.R as BriseR

/** The label a call keeps in the status bar while its screen is away: who it is with, and the time. */
object CallLabel {
    /** Who the call of [notification] is with, or null when it is not of a call. */
    @JvmStatic
    fun caller(notification: Notification): String? {
        val extras = notification.extras ?: return null
        if (!extras.containsKey(Notification.EXTRA_CALL_TYPE)) return null
        val person = extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
        return (person?.name ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString()?.trim()?.ifEmpty { null }
    }

    /** What the label says of a call with [caller]. A call that was not answered has no [timer]. */
    fun content(caller: String?, timer: Content.Timer?): Content =
        when {
            timer != null -> timer.copy(name = caller)
            caller != null -> Content.Text(caller, canBeCut = true)
            else -> Content.IconOnly
        }
}

/** [name] in one line of at most [maxWidth], cut at its end when it is longer. */
@Composable
fun Name(name: String, style: TextStyle, color: Color, maxWidth: Dp, modifier: Modifier = Modifier) =
    Text(name, modifier.widthIn(max = maxWidth), color, style = style, overflow = TextOverflow.Ellipsis, maxLines = 1)

/** The [time] of a call after its [name]. The name is the one that gives way when there is no room. */
@Composable
fun WithName(name: String?, style: TextStyle, color: Color, maxWidth: Dp, time: @Composable () -> Unit) {
    if (name == null) return time()
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(BriseR.dimen.brise_space_2)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Name(name, style, color, maxWidth, Modifier.weight(1f, fill = false))
        time()
    }
}

/** Lays [content] out from the side the language is read from, whatever holds it. */
@Composable
fun InDirectionOfLanguage(content: @Composable () -> Unit) {
    val rtl = LocalConfiguration.current.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, content = content)
}
