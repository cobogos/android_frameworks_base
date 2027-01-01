/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.app.Notification
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.android.internal.R as AndroidR
import com.android.internal.widget.EmphasizedNotificationButton
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.row.ExpandableNotificationRow
import org.cobogos.brise.resources.R as BriseR

/**
 * What arrives while the phone is in use: one band in the Accent, from edge to edge and over the
 * status bar, in place of a card that floats. Android places it, moves it, and takes its touches.
 */
object Band {
    /** What is darker than the Accent on the band, as on the screen of a call: this much black over it. */
    private const val QUIET = 0.18f

    private fun accent(context: Context) = context.getColor(AndroidR.color.system_primary_container_dark)

    private fun onAccent(context: Context) = context.getColor(AndroidR.color.system_on_primary_container_dark)

    /** Paints the band behind a card that is [height] tall, past its sides and past the top of the screen. */
    @JvmStatic
    fun paint(canvas: Canvas, card: View, height: Int) {
        val context = card.context
        val resources = card.resources
        val screen = resources.displayMetrics
        val side = (screen.widthPixels - card.width) / 2f
        val radius = resources.getDimension(R.dimen.notification_corner_radius)
        val gap = resources.getDimension(BriseR.dimen.brise_space_1)
        val above = -screen.heightPixels.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // The gap Tiles have between them, so that it is told apart from the ones it covers.
        paint.color = context.getColor(AndroidR.color.materialColorSurface)
        canvas.drawRoundRect(-side, above, card.width + side, height + gap, radius, radius, paint)
        paint.color = accent(context)
        canvas.drawRoundRect(-side, above, card.width + side, height.toFloat(), radius, radius, paint)
    }

    /** Draws what [card] says in the colors of the band, with the icon of its app at its start. */
    fun dress(row: ExpandableNotificationRow, card: View) {
        val color = onAccent(row.context)
        val resources = row.resources
        write(card, color)
        icon(row, card, color)
        // Pulling it down opens it. Android shows the arrow again by itself, but not what holds it.
        (card.findViewById<View>(AndroidR.id.expand_button)?.parent as? FrameLayout)?.visibility = View.GONE
        val actions = card.findViewById<ViewGroup>(AndroidR.id.actions) ?: return
        // The place of snoozing, which Android keeps after the actions, and which the band does not have.
        (card.findViewById<View>(AndroidR.id.snooze_button)?.parent as? View)?.visibility = View.GONE
        val answer = answer(row, actions)
        // On the screen of a call too, Answer comes first.
        if (answer != null && actions.indexOfChild(answer) > 0) {
            actions.removeView(answer)
            actions.addView(answer, 0)
        }
        for (index in 0 until actions.childCount) {
            val action = actions.getChildAt(index) as? TextView ?: continue
            val isAnswer = action === answer
            val margins = action.layoutParams as ViewGroup.MarginLayoutParams
            // From the same point as the icon. Android leaves room before the actions, except those of a call.
            val before = if (action is EmphasizedNotificationButton) 0 else resources.getDimensionPixelSize(BriseR.dimen.brise_space_4)
            margins.marginStart = if (index == 0) start(row) - before else resources.getDimensionPixelSize(BriseR.dimen.brise_space_2)
            if (index == actions.childCount - 1) margins.marginEnd = start(row)
            action.setTextAppearance(row.context, BriseR.style.Brise_Type_BodyStrong)
            action.setTextColor(if (isAnswer) accent(row.context) else color)
            action.background = GradientDrawable().apply {
                cornerRadius = row.resources.getDimension(R.dimen.notification_2025_smart_reply_button_corner_radius)
                setColor(if (isAnswer) color else Color.argb(QUIET, 0f, 0f, 0f))
            }
        }
    }

    /** The button that answers, when the notification is of a call that arrives. Android puts it last. */
    private fun answer(row: ExpandableNotificationRow, actions: ViewGroup): View? {
        val extras = row.entryAdapter?.sbn?.notification?.extras ?: return null
        val type = extras.getInt(Notification.EXTRA_CALL_TYPE, Notification.CallStyle.CALL_TYPE_UNKNOWN)
        if (type != Notification.CallStyle.CALL_TYPE_INCOMING) return null
        return (0 until actions.childCount).map(actions::getChildAt)
            .filterIsInstance<EmphasizedNotificationButton>()
            .maxByOrNull { it.getTag(AndroidR.id.notification_action_index_tag) as? Int ?: 0 }
    }

    /** Where the content begins inside the card, which is narrower than the band: [brise_space_5] from the side of the screen. */
    private fun start(row: View) =
        row.resources.getDimensionPixelSize(BriseR.dimen.brise_space_5) - row.resources.getDimensionPixelSize(R.dimen.notification_side_paddings_single)

    private fun write(view: View, color: Int) {
        if (view.id == AndroidR.id.actions) return
        if (view is TextView) view.setTextColor(color)
        if (view is ViewGroup) for (index in 0 until view.childCount) write(view.getChildAt(index), color)
    }

    private fun icon(row: ExpandableNotificationRow, card: View, color: Int) {
        val resources = row.resources
        val size = resources.getDimensionPixelSize(BriseR.dimen.brise_size_icon)
        val start = start(row)
        val gap = resources.getDimensionPixelSize(BriseR.dimen.brise_space_4)
        val small = card.findViewById<View>(AndroidR.id.icon) ?: return
        // The card has the icon of the app in its own colors. The one of the status bar is in one color.
        val from = row.entryAdapter?.sbn ?: return
        val drawing = from.notification.smallIcon?.loadDrawable(from.getPackageContext(row.context))?.mutate() ?: return
        (card.findViewById<View>(AndroidR.id.conversation_icon_container) ?: small).visibility = View.GONE
        drawing.setTint(color)
        card.foreground = LayerDrawable(arrayOf(drawing)).apply {
            setLayerSize(0, size, size)
            setLayerGravity(0, Gravity.TOP or Gravity.START)
            setLayerInsetStart(0, start)
            // Beside its two lines, in the middle of them.
            setLayerInsetTop(0, resources.getDimensionPixelSize(BriseR.dimen.brise_space_6))
        }
        val words = card.findViewById<View>(AndroidR.id.notification_headerless_view_column)?.parent as? View
            ?: card.findViewById<View>(AndroidR.id.notification_main_column)
        (words?.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.marginStart = start + size + gap
            words.requestLayout()
        }
    }
}
