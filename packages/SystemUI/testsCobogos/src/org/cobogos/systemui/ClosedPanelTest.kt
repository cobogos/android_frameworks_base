/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.hardware.display.DisplayManager
import android.view.ContextThemeWrapper
import android.view.Display
import android.widget.FrameLayout
import androidx.test.annotation.UiThreadTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.systemui.res.R
import com.android.systemui.statusbar.NotificationShelf
import com.android.systemui.statusbar.StatusBarState
import com.android.systemui.statusbar.notification.RoundableState
import com.android.systemui.statusbar.notification.headsup.AvalancheController
import com.android.systemui.statusbar.notification.headsup.HeadsUpAnimator
import com.android.systemui.statusbar.notification.row.ExpandableNotificationRow
import com.android.systemui.statusbar.notification.stack.AmbientState
import com.android.systemui.statusbar.notification.stack.ExpandableViewState
import com.android.systemui.statusbar.notification.stack.StackScrollAlgorithm
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Once, every card was drawn over Home when one notification appeared. */
@SmallTest
@RunWith(AndroidJUnit4::class)
class ClosedPanelTest {
    private val context =
        InstrumentationRegistry.getInstrumentation().targetContext.let {
            // The height of the status bar is asked of a display.
            val display = it.getSystemService(DisplayManager::class.java)!!.getDisplay(Display.DEFAULT_DISPLAY)
            ContextThemeWrapper(it.createDisplayContext(display), R.style.Theme_SystemUI)
        }

    @Test
    @UiThreadTest
    fun onlyTheNotificationAtTheTopIsShown() {
        val row = mock<ExpandableNotificationRow>()
        doReturn(ExpandableViewState()).whenever(row).viewState
        doReturn("key").whenever(row).key
        doReturn(RoundableState(row, row, 0f)).whenever(row).roundableState
        val shelf = mock<NotificationShelf>()
        doReturn(ExpandableViewState()).whenever(shelf).viewState
        val avalanche = mock<AvalancheController>()
        doReturn("").whenever(avalanche).previousHunKey
        doReturn("key").whenever(avalanche).getShowingHunKey()
        val state =
            AmbientState(context, mock(), mock(), { false }, mock(), mock(), mock(), avalanche).apply {
                isSmallScreen = true
                setShelf(shelf)
                setStatusBarState(StatusBarState.SHADE)
                isShadeExpanded = false
            }
        val host = FrameLayout(context).apply { addView(row) }
        val algorithm = StackScrollAlgorithm(context, host, HeadsUpAnimator(context, null))

        algorithm.resetViewStates(state, 0)
        assertTrue(row.viewState.hidden)

        doReturn(true).whenever(row).isPinned
        doReturn(true).whenever(row).isHeadsUp
        algorithm.resetViewStates(state, 0)
        assertFalse(row.viewState.hidden)
    }
}
