/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel.Content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class CallLabelTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun aCallSaysWhoItIsWith() {
        val end = PendingIntent.getBroadcast(context, 0, Intent("end").setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE)
        val call = Notification.Builder(context, "calls")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setStyle(Notification.CallStyle.forOngoingCall(Person.Builder().setName("Ana").build(), end))
            .build()
        assertEquals("Ana", CallLabel.caller(call))
    }

    @Test
    fun aMessageIsNotACall() {
        assertNull(CallLabel.caller(Notification.Builder(context, "messages").setContentTitle("Ana").build()))
    }

    @Test
    fun aCallThatWasNotAnsweredShowsTheNameAlone() {
        assertEquals(Content.Text("Ana", canBeCut = true), CallLabel.content("Ana", timer = null))
    }

    @Test
    fun aCallWithoutANameShowsTheIcon() {
        assertEquals(Content.IconOnly, CallLabel.content(null, timer = null))
    }
}
