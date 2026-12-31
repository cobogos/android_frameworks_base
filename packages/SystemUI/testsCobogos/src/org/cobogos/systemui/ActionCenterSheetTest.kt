/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class ActionCenterSheetTest {
    private val sheet = ActionCenterSheet { emptyList() }

    private fun move(fraction: Float, possible: Boolean = true, fromNotification: Boolean = false) =
        sheet.moveTo(fraction, possible, fromNotification)

    @Test
    fun itsPartsAreOpenWhileItComesDown() {
        move(0.25f)
        assertEquals(1f, sheet.shownFraction())
        assertEquals(-1500f, sheet.offset(2000))
    }

    @Test
    fun itIsInItsPlaceWhenOpenAndWhenClosed() {
        move(1f)
        assertEquals(0f, sheet.offset(2000))
        move(0f)
        assertEquals(0f, sheet.offset(2000))
        assertEquals(0f, sheet.shownFraction())
    }

    @Test
    fun aNotificationDraggedOpenKeepsAndroidsWayUntilThePanelIsOpen() {
        move(0.3f, fromNotification = true)
        move(0.5f)
        assertFalse(sheet.isWhole)
        assertEquals(0.5f, sheet.shownFraction())
        move(1f)
        move(0.9f)
        assertTrue(sheet.isWhole)
    }

    @Test
    fun aNotificationThatArrivesDoesNotStopItHalfway() {
        move(0.3f)
        move(0.4f, fromNotification = true)
        assertTrue(sheet.isWhole)
    }

    @Test
    fun itDoesNotMoveOnTheLockScreen() {
        move(0.5f, possible = false)
        assertEquals(0f, sheet.offset(2000))
        assertEquals(0.5f, sheet.shownFraction())
    }
}
