/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.ContextThemeWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.android.systemui.keyguard.ui.view.DeviceEntryIconView
import com.android.systemui.res.R
import org.junit.Assert.assertNotSame
import org.junit.Test

/** The block of the fingerprint and of the face. */
class SensorBlockTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun the_block_takes_the_corner_style_chosen_while_the_phone_is_on() {
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_SystemUI)
            val block = DeviceEntryIconView(context, null)
            val before = block.bgView.drawable
            block.dispatchConfigurationChanged(context.resources.configuration)
            assertNotSame(before, block.bgView.drawable)
        }
    }
}
