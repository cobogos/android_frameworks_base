/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.android.systemui.res.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What asks for the PIN and for the PUK of the SIM card. */
class SimCardTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun page(layout: Int, check: (View) -> Unit) =
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_SystemUI)
            check(LayoutInflater.from(context).inflate(layout, FrameLayout(context), false))
        }

    private fun title(page: View) =
        ((page.requireViewById<View>(R.id.brise_unlock_heading) as ViewGroup).getChildAt(0) as TextView).text.toString()

    @Test
    fun the_title_says_the_step_of_the_puk() =
        page(R.layout.keyguard_sim_puk_view) { page ->
            val context = page.context
            assertEquals(context.getString(R.string.brise_unlock_sim_puk), title(page))
            Unlock.title(page, R.string.brise_unlock_repeat_pin)
            assertEquals(context.getString(R.string.brise_unlock_repeat_pin), title(page))
        }

    @Test
    fun there_are_no_keys_while_the_card_answers() =
        page(R.layout.keyguard_sim_pin_view) { page ->
            val entry = page.requireViewById<View>(R.id.brise_unlock_entry)
            Unlock.ask(page, true)
            assertEquals(View.INVISIBLE, entry.visibility)
            Unlock.ask(page, false)
            assertEquals(View.VISIBLE, entry.visibility)
        }

    @Test
    fun the_line_says_how_many_tries_are_left() =
        page(R.layout.keyguard_sim_puk_view) { page ->
            val resources = page.resources
            listOf(1, 2, 10).forEach { left ->
                listOf(
                        R.plurals.brise_unlock_sim_pin_wrong,
                        R.plurals.brise_unlock_sim_puk_ask,
                        R.plurals.brise_unlock_sim_puk_wrong,
                    )
                    .forEach { assertTrue("$left" in Unlock.tries(resources, it, left)) }
            }
        }

    @Test
    fun each_digit_is_a_block_as_in_the_pin_of_the_phone() =
        listOf(
                R.layout.keyguard_sim_pin_view to R.id.simPinEntry,
                R.layout.keyguard_sim_puk_view to R.id.pukEntry,
            )
            .forEach { (layout, field) ->
                page(layout) { page ->
                    val entry = page.requireViewById<ViewGroup>(field)
                    assertTrue(entry.getChildAt(0) is UnlockBlocks)
                }
            }
}
