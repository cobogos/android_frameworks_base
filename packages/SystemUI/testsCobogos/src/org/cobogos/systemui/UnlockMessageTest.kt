/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.android.keyguard.BouncerKeyguardMessageArea
import com.android.systemui.res.R
import org.junit.Assert.assertEquals
import org.junit.Test

/** The line under the title, when one message follows another closely. */
class UnlockMessageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun a_message_is_not_taken_away_by_the_one_that_was_leaving() {
        lateinit var line: BouncerKeyguardMessageArea
        instrumentation.runOnMainSync {
            val page = LinearLayout(ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_SystemUI))
            LayoutInflater.from(page.context).inflate(R.layout.bouncer_message_view, page)
            line = page.requireViewById(R.id.bouncer_primary_message_area)
            line.setMessage("Wrong", false)
            line.setMessage(null, true)
            line.setMessage("Two tries left", false)
        }
        Thread.sleep(600)
        instrumentation.runOnMainSync {
            assertEquals("Two tries left", line.text.toString())
            assertEquals(1f, line.alpha)
        }
    }
}
