/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import com.android.systemui.res.R
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockTest {
    @Test
    fun says_how_many_tries_are_left_from_two_on() {
        assertEquals(listOf(null, null), listOf(1, 2).map(::triesLeft))
        assertEquals(R.string.brise_unlock_two_tries, triesLeft(3))
        assertEquals(R.string.brise_unlock_one_try, triesLeft(4))
        assertNull(triesLeft(5))
    }

    @Test
    fun counts_seconds_up_to_a_minute_and_reads_as_a_clock_past_it() {
        assertEquals(listOf("1", "60", "05:00"), listOf(1L, 60L, 300L).map { timeLeft(it, Locale.US) })
    }

    @Test
    fun draws_every_block_of_a_known_pin_and_only_what_was_typed_of_another() {
        assertEquals(6, blocksFor(typed = 2, known = 6, size = 24f, gap = 12f, room = 400f).count)
        assertEquals(2, blocksFor(typed = 2, known = 0, size = 24f, gap = 12f, room = 400f).count)
        assertEquals(0f, blocksFor(typed = 0, known = 0, size = 24f, gap = 12f, room = 400f).width)
    }

    @Test
    fun makes_the_blocks_of_a_long_pin_smaller_so_that_they_fit() {
        val blocks = blocksFor(typed = 16, known = 0, size = 24f, gap = 12f, room = 300f)
        assertEquals(300f, blocks.width, 0.01f)
        assertTrue(blocks.size < 24f)
    }

    @Test
    fun fills_the_width_with_the_blocks_of_the_wall_and_the_gaps_between_them() {
        val wall = Wall(room = 316f, count = 3, gap = 8f)
        assertEquals(100f, wall.side)
        assertEquals(listOf(0f, 108f, 216f), (0..2).map(wall::start))
        assertEquals(listOf(50f, 158f, 266f), (0..2).map(wall::middle))
    }
}
