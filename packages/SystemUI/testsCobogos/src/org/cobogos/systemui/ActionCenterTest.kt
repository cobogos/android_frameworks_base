/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.test.annotation.UiThreadTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.row.ExpandableNotificationRow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@SmallTest
@RunWith(AndroidJUnit4::class)
class ActionCenterTest {
    private val context =
        ContextThemeWrapper(InstrumentationRegistry.getInstrumentation().targetContext, R.style.Theme_SystemUI)

    @Test
    fun anAppTakesThePlaceOfItsFirstNotification() {
        val shown = byApp(listOf("mail 1", "chat 1", "mail 2", "phone 1", "chat 2")) { it.substringBefore(' ') }
        assertEquals(
            listOf(
                AppNotifications("mail", listOf("mail 1", "mail 2")),
                AppNotifications("chat", listOf("chat 1", "chat 2")),
                AppNotifications("phone", listOf("phone 1")),
            ),
            shown,
        )
    }

    private fun heading(vararg cards: ExpandableNotificationRow) =
        (LayoutInflater.from(context).inflate(R.layout.brise_app_heading, null) as AppHeadingView).apply {
            this.cards = cards.toList()
        }

    @Test
    @UiThreadTest
    fun theCardsOfAnAppFollowItsHeading() {
        val card = mock<ExpandableNotificationRow>()
        val heading = heading(card)
        heading.translationX = 300f
        verify(card).translation = 300f
        heading.dismissCards()
        verify(card).performDismiss(false)
        assertEquals(300f, heading.translationX)
    }

    @Test
    @UiThreadTest
    fun aHeadingComesBackWhenACardOfItsAppStays() {
        val card = mock<ExpandableNotificationRow>()
        val heading = heading(card).apply { staysWhenDismissed = true }
        heading.translationX = 1080f
        heading.dismissCards()
        assertEquals(0f, heading.translationX)
        // The dismissed card is not brought back with it.
        verify(card, never()).translation = 0f
    }

    @Test
    @UiThreadTest
    fun aHeadingWithNothingToDismissCannotBeSwiped() {
        assertEquals(false, heading().isDismissable)
    }

    @Test
    fun theBackgroundNeverGoesUnderItsLeastOpacity() {
        assertEquals(listOf(0.86f, 0.86f, 1f, 1f), listOf(0, 86, 100, 400).map(ActionCenterTransparency::opacityOf))
    }
}
