/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class LockScreenTest {
    private fun counts(vararg notifications: String, limit: Int = 5) =
        countsOf(notifications.toList(), limit, { it.substringBefore(' ') }, { it.endsWith("summary") })
            .map { it.first to it.count }

    @Test
    fun eachAppIsCountedInTheOrderOfItsFirstNotification() {
        assertEquals(listOf("mail 1" to 2, "chat 1" to 1), counts("mail 1", "chat 1", "mail 2"))
    }

    @Test
    fun theSummaryOfAGroupIsNotOneMore() {
        assertEquals(listOf("mail 1" to 2), counts("mail summary", "mail 1", "mail 2"))
    }

    @Test
    fun aSummaryAloneIsOneNotification() {
        assertEquals(listOf("mail summary" to 1), counts("mail summary"))
    }

    @Test
    fun onlyTheFirstAppsAreShown() {
        assertEquals(listOf("a 1" to 2, "b 1" to 1), counts("a 1", "b 1", "c 1", "a 2", limit = 2))
    }

    @Test
    fun theNextEventIsTheOneUnderWayOrTheFirstToBegin() {
        val past = CalendarEvent("past", 0, 10)
        val now = CalendarEvent("now", 5, 30)
        val later = CalendarEvent("later", 40, 50)
        val unnamed = CalendarEvent(" ", 1, 60)
        assertEquals(listOf(now, later, null), listOf(20L, 30L, 50L).map { nextEvent(listOf(later, unnamed.copy(end = 9), past, now), it) })
        assertEquals(later, nextEvent(listOf(unnamed, later), 20))
    }

    @Test
    fun theTimeHasNoDayPeriod() {
        assertEquals(listOf("h:mm", "h:mm", "h:mm"), listOf("h:mm a", "h:mm\u202fa", "a h:mm").map(::withoutDayPeriod))
    }

    @Test
    fun gives_a_block_only_to_a_sensor_under_the_glass_or_to_a_face() {
        assertEquals(Sensor.NONE, sensorOf(underGlass = false, face = false))
        assertEquals(Sensor.FACE, sensorOf(underGlass = false, face = true))
        assertEquals(Sensor.UNDER_GLASS, sensorOf(underGlass = true, face = true))
    }
}
