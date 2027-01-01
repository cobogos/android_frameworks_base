/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan

/** The clock of the status bar: the hour strong, and the rest light. */
object ClockText {
    private const val STRONG = 600
    private const val LIGHT = 300

    /** The family of the clock itself has the strong weight only, so both are taken from the whole one. */
    private val FAMILY = Typeface.create("source-sans-3", Typeface.NORMAL)

    /** Where the hour is: the first run of digits, in every order a language writes the time. */
    @JvmStatic
    fun hour(time: CharSequence): IntRange? {
        val start = time.indexOfFirst(Char::isDigit)
        if (start < 0) return null
        val end = (start until time.length).firstOrNull { !time[it].isDigit() } ?: time.length
        return start until end
    }

    @JvmStatic
    fun style(time: CharSequence): CharSequence {
        val hour = hour(time) ?: return time
        fun weight(value: Int) = TypefaceSpan(Typeface.create(FAMILY, value, false))
        return SpannableString(time).apply {
            setSpan(weight(LIGHT), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(weight(STRONG), hour.first, hour.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
