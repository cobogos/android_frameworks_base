/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.animation.Keyframe
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Context
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.text.format.DateUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import android.widget.TextView
import com.android.keyguard.PinShapeInput
import com.android.systemui.res.R
import java.util.Locale
import org.cobogos.brise.resources.R as BriseR

/** What the line under the title says of a wrong try, or nothing when Android's own words do. */
internal fun triesLeft(wrong: Int): Int? =
    when (Unlock.TRIES - wrong) {
        2 -> R.string.brise_unlock_two_tries
        1 -> R.string.brise_unlock_one_try
        else -> null
    }

/** Up to a minute it counts seconds. What is longer reads as a clock. */
internal fun timeLeft(seconds: Long, locale: Locale): String =
    if (seconds <= 60) String.format(locale, "%d", seconds) else DateUtils.formatElapsedTime(seconds)

/**
 * The look of what unlocks the phone: a PIN, a pattern, or a password. Android's own views
 * keep the work, which is to read what is typed and to check it. Here is only how they are drawn.
 */
object Unlock {
    /** Android makes one wait from this wrong try on. */
    const val TRIES = 5

    /** What darkens the picture behind it. The words are light in both themes. */
    @JvmField val SHADE = Color.argb(0.72f, 0f, 0f, 0f)

    /** A key, and a block of the wall that was not passed. */
    internal val KEY = Color.argb(0.45f, 0f, 0f, 0f)

    /** What the SIM card says of the tries it has left. */
    @JvmStatic
    fun tries(resources: Resources, message: Int, left: Int): String =
        resources.getQuantityString(message, left, left)

    /** Gives a key its block. */
    @JvmStatic
    fun dress(key: View) {
        key.background =
            GradientDrawable().apply {
                setColor(KEY)
                cornerRadius = key.resources.getDimension(BriseR.dimen.brise_radius_control)
            }
    }

    /** A key gives in under the finger, as a Tile does. */
    @JvmStatic
    fun press(key: View, event: MotionEvent) = press(key, event, BriseR.dimen.brise_motion_press_scale_tile)

    /** A button gives in less, as a control does. */
    @JvmStatic
    fun pressControl(button: View, event: MotionEvent) =
        press(button, event, BriseR.dimen.brise_motion_press_scale_control)

    private fun press(key: View, event: MotionEvent, pressed: Int) {
        val scale =
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> key.resources.getFloat(pressed)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> 1f
                else -> return
            }
        key.animate()
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(key.resources.getInteger(BriseR.integer.brise_motion_duration_tilt).toLong())
            .setInterpolator(AnimationUtils.loadInterpolator(key.context, BriseR.interpolator.brise_motion_easing_standard))
    }

    /** Wrong: it shakes once. */
    @JvmStatic
    fun shake(view: View) {
        val density = view.resources.displayMetrics.density
        val steps = floatArrayOf(0f, -10f, 8f, -4f, 0f)
        val frames = steps.mapIndexed { index, x -> Keyframe.ofFloat(index / (steps.size - 1f), x * density) }
        ObjectAnimator.ofPropertyValuesHolder(
                view,
                PropertyValuesHolder.ofKeyframe(View.TRANSLATION_X, *frames.toTypedArray()),
            )
            .setDuration(view.resources.getInteger(BriseR.integer.brise_motion_duration_flip).toLong())
            .start()
    }

    /** While the SIM card answers, which takes a few seconds, its line says so and there are no keys to touch. */
    @JvmStatic
    fun ask(page: View, asking: Boolean) {
        page.findViewById<View>(R.id.brise_unlock_entry)?.visibility = if (asking) View.INVISIBLE else View.VISIBLE
    }

    /** The PUK, the new PIN, and the same PIN again are three steps of one screen. */
    @JvmStatic
    fun title(page: View, text: Int) {
        page.findViewById<UnlockHeading>(R.id.brise_unlock_heading)?.ask(text)
    }

    /** While it waits, the [seconds] left are the only thing on the screen. With none left, the keys are back. */
    @JvmStatic
    fun wait(page: View, seconds: Long, wrong: Int) {
        val heading = page.findViewById<UnlockHeading>(R.id.brise_unlock_heading) ?: return
        val left = page.findViewById<TextView>(R.id.brise_unlock_wait) ?: return
        val entry = page.findViewById<View>(R.id.brise_unlock_entry) ?: return
        val waiting = seconds > 0
        heading.wait(waiting, wrong)
        page.findViewById<View>(R.id.bouncer_message_view)?.visibility = if (waiting) View.GONE else View.VISIBLE
        entry.visibility = if (waiting) View.INVISIBLE else View.VISIBLE
        left.visibility = if (waiting) View.VISIBLE else View.GONE
        if (waiting) left.text = timeLeft(seconds, page.resources.configuration.locales[0])
    }
}

/** The title, which says what is asked for. */
class UnlockHeading(context: Context, attributes: AttributeSet?) : LinearLayout(context, attributes) {
    private var asked: String
    private val title = text(BriseR.style.Brise_Type_Display)
    private val line = text(BriseR.style.Brise_Type_Title)

    init {
        orientation = VERTICAL
        val values = context.obtainStyledAttributes(attributes, intArrayOf(android.R.attr.text))
        asked = values.getString(0).orEmpty().lowercase(resources.configuration.locales[0])
        values.recycle()
        title.text = asked
        title.includeFontPadding = false
        title.maxLines = 1
        title.isAccessibilityHeading = true
        // In a language that takes more letters the title shrinks, and stays in one line.
        val whole = title.textSize.toInt()
        title.setAutoSizeTextTypeUniformWithConfiguration(whole / 2, whole, 1, TypedValue.COMPLEX_UNIT_PX)
        addView(title, LayoutParams(LayoutParams.MATCH_PARENT, title.lineHeight + title.lineHeight / 4))
        line.visibility = GONE
        addView(line, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun ask(text: Int) {
        asked = context.getString(text).lowercase(resources.configuration.locales[0])
        title.text = asked
    }

    fun wait(waiting: Boolean, wrong: Int) {
        title.text =
            if (waiting) context.getString(R.string.brise_unlock_wait).lowercase(resources.configuration.locales[0]) else asked
        line.visibility = if (waiting) VISIBLE else GONE
        if (waiting) line.text = context.getString(R.string.brise_unlock_wait_line, wrong)
    }

    private fun text(style: Int) =
        TextView(context).apply {
            setTextAppearance(style)
            setTextColor(Color.WHITE)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }
}

/** Where the blocks are: how many are drawn, and how wide each one is. */
internal data class Blocks(val count: Int, val size: Float, val gap: Float) {
    val width = count * size + (count - 1).coerceAtLeast(0) * gap
}

/** As many blocks as the PIN has digits when that is known, or as were typed, made smaller to fit in [room]. */
internal fun blocksFor(typed: Int, known: Int, size: Float, gap: Float, room: Float): Blocks {
    val count = maxOf(typed, known)
    val whole = Blocks(count, size, gap)
    if (whole.width <= room) return whole
    val scale = room / whole.width
    return Blocks(count, size * scale, gap * scale)
}

/** A block for each digit. It becomes solid as the digit is typed. */
class UnlockBlocks(context: Context, private val known: Int) : View(context), PinShapeInput {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val size = resources.getDimension(BriseR.dimen.brise_size_icon)
    private val gap = resources.getDimension(BriseR.dimen.brise_space_3)
    private val radius = resources.getDimension(BriseR.dimen.brise_radius_inner)
    private var typed = 0

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val blocks = blocksFor(typed, known, size, gap, width.toFloat())
        val top = (height - blocks.size) / 2
        val corner = radius * blocks.size / size
        var start = (width - blocks.width) / 2
        for (index in 0 until blocks.count) {
            paint.color = if (index < typed) Color.WHITE else EMPTY
            canvas.drawRoundRect(start, top, start + blocks.size, top + blocks.size, corner, corner, paint)
            start += blocks.size + blocks.gap
        }
    }

    override fun append() = show(typed + 1)

    override fun delete() = show((typed - 1).coerceAtLeast(0))

    override fun reset() = show(0)

    /** They are light in both themes. */
    override fun setDrawColor(color: Int) {}

    override fun getView(): View = this

    private fun show(digits: Int) {
        typed = digits
        invalidate()
    }

    private companion object {
        val EMPTY = Color.argb(0.3f, 1f, 1f, 1f)
    }
}
