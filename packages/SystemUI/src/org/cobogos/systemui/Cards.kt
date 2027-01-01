/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.android.internal.R as AndroidR
import com.android.internal.widget.CallLayout
import com.android.internal.widget.EmphasizedNotificationButton
import com.android.internal.widget.MessagingLayout
import com.android.internal.widget.MessagingTextMessage
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.row.ExpandableNotificationRow
import org.cobogos.brise.resources.R as BriseR

/**
 * The notifications of Android's templates, drawn as the cards of Brise. The views of a card are of
 * the app that sent it, so what is of Brise is read from the row, which is of SystemUI.
 */
object Cards {
    /** Under the heading of its app, a card does not repeat the name, nor say when it came. */
    private val saidByTheHeading =
        listOf(AndroidR.id.app_name_text, AndroidR.id.app_name_text_divider, AndroidR.id.time, AndroidR.id.time_divider)

    private val dividers =
        listOf(AndroidR.id.header_text_secondary_divider, AndroidR.id.header_text_divider, AndroidR.id.verification_divider)

    /** Says whether the heading of the app is above [row]. */
    fun setUnderHeading(row: ExpandableNotificationRow, isUnder: Boolean) {
        if (isUnderHeading(row) == isUnder) return
        row.setTag(R.id.brise_under_heading, isUnder)
        placeAll(row, isUnder)
    }

    /** Call it when Android has redone the first line of [row], as it does when a card leaves a group. */
    @JvmStatic
    fun placeAgain(row: ExpandableNotificationRow) {
        if (isUnderHeading(row)) placeAll(row, true)
    }

    private fun placeAll(row: ExpandableNotificationRow, isUnder: Boolean) {
        listOf(row.privateLayout, row.publicLayout).forEach { layout ->
            listOf(layout?.contractedChild, layout?.expandedChild).forEach { it?.let { card -> place(row, card, isUnder) } }
        }
    }

    private fun isUnderHeading(row: ExpandableNotificationRow) = row.getTag(R.id.brise_under_heading) == true

    /** Call it each time an app gives [card] its content, which also undoes what was done here. */
    @JvmStatic
    fun dress(row: ExpandableNotificationRow, card: View) {
        text(row, card, BriseR.style.Brise_Type_Title, AndroidR.color.materialColorOnSurface, AndroidR.id.title)
        text(row, card, BriseR.style.Brise_Type_Caption, AndroidR.color.materialColorOnSurfaceVariant, AndroidR.id.text, AndroidR.id.big_text)
        messages(row, card)
        card.findViewById<View>(AndroidR.id.expand_button_pill)?.background = null
        actions(row, card)
        // A notification at the top of the screen has no heading above it.
        val alone = card === row.privateLayout?.headsUpChild || card === row.publicLayout?.headsUpChild
        place(row, card, !alone && isUnderHeading(row))
        // The icon of a call is at its heading, and has no room over the name.
        if (card is CallLayout) card.findViewById<View>(AndroidR.id.conversation_icon_container)?.visibility = View.GONE
        if (!alone) return
        saidByTheHeading.forEach { id -> card.findViewById<View>(id)?.let { setAway(it, true) } }
        Band.dress(row, card)
    }

    private fun text(row: View, card: View, style: Int, color: Int, vararg ids: Int) =
        ids.forEach { id ->
            card.findViewById<View>(id).let { it as? TextView }?.apply {
                setTextAppearance(row.context, style)
                setTextColor(row.context.getColor(color))
            }
        }

    /** The lines of a conversation, which the template makes one by one. */
    private fun messages(row: View, card: View) {
        // The template leaves more above the title of a conversation than above any other.
        (card.findViewById<View>(AndroidR.id.notification_headerless_view_column)?.layoutParams as? ViewGroup.MarginLayoutParams)
            ?.takeIf { card is MessagingLayout }
            ?.topMargin = row.resources.getDimensionPixelSize(BriseR.dimen.brise_space_2)
        fun dressIn(view: View) {
            if (view is MessagingTextMessage) {
                view.setTextAppearance(row.context, BriseR.style.Brise_Type_Caption)
                view.setTextColor(row.context.getColor(AndroidR.color.materialColorOnSurfaceVariant))
            } else if (view is ViewGroup) {
                for (index in 0 until view.childCount) dressIn(view.getChildAt(index))
            }
        }
        if (card is MessagingLayout) dressIn(card)
    }

    private fun actions(row: View, card: View) {
        val actions = card.findViewById<ViewGroup>(AndroidR.id.actions) ?: return
        val resources = row.resources
        val gap = resources.getDimensionPixelSize(BriseR.dimen.brise_space_2)
        val padding = resources.getDimensionPixelSize(BriseR.dimen.brise_space_3)
        for (index in 0 until actions.childCount) {
            val action = actions.getChildAt(index) as? TextView ?: continue
            // Android gives the actions of a call an icon and the colors of a traffic light.
            (action as? EmphasizedNotificationButton)?.glueIcon(null)
            action.setTextAppearance(row.context, BriseR.style.Brise_Type_Caption)
            action.setTextColor(row.context.getColor(AndroidR.color.materialColorOnSurface))
            action.background = row.context.getDrawable(R.drawable.brise_notification_action)
            action.setPaddingRelative(padding, 0, padding, 0)
            val margins = action.layoutParams as ViewGroup.MarginLayoutParams
            margins.marginStart = if (index == 0) 0 else gap
            // Android lines up the actions of other notifications with the text, and lets those of an alarm touch the edge.
            if (action is EmphasizedNotificationButton) {
                val edge = resources.getDimensionPixelSize(BriseR.dimen.brise_space_4)
                if (index == 0) margins.marginStart = edge
                // Android already keeps 12 dp at the other end, as much as space 3.
                if (index == actions.childCount - 1) margins.marginEnd = edge - padding
            }
        }
        (card.findViewById<View>(AndroidR.id.actions_container)?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin =
            padding
    }

    /** Puts away, or back, what the heading says, and closes the space it leaves. */
    private fun place(row: View, card: View, isUnder: Boolean) {
        val line = card.findViewById<ViewGroup>(AndroidR.id.notification_top_line) ?: return
        saidByTheHeading.forEach { id -> line.findViewById<View>(id)?.let { setAway(it, isUnder) } }
        // What is left must not begin with a dot.
        val first = (0 until line.childCount).map(line::getChildAt).firstOrNull { it.visibility != View.GONE }
        if (first != null && first.id in dividers) setAway(first, isUnder)

        // Open, the title is below that line, as low as Android worked out for the line's height.
        val arrow = row.resources.getDimensionPixelSize(BriseR.dimen.brise_size_touch_target)
        if (card.findViewById<View>(AndroidR.id.notification_header) == null) {
            // Closed, the arrow is beside the text too.
            val text = card.findViewById<View>(AndroidR.id.text)?.parent as? View
            (text?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd = arrow
            text?.requestLayout()
            return
        }
        val isEmpty = (0 until line.childCount).all { line.getChildAt(it).visibility == View.GONE }
        // A line with nothing in it measures itself as endless, and takes the arrow with it.
        line.visibility = if (isUnder && isEmpty) View.GONE else View.VISIBLE
        val column = card.findViewById<View>(AndroidR.id.notification_main_column) ?: return
        val margins = column.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val own = column.getTag(R.id.brise_own_margin) as? Int
        val closed = row.resources.getDimensionPixelSize(BriseR.dimen.brise_space_3)
        if (isUnder && isEmpty) {
            if (margins.topMargin != closed) column.setTag(R.id.brise_own_margin, margins.topMargin)
            margins.topMargin = closed
        } else if (own != null && margins.topMargin == closed) {
            margins.topMargin = own
        }
        // The arrow is beside the title now.
        (column.findViewById<View>(AndroidR.id.title)?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginEnd =
            if (isUnder && isEmpty) arrow else 0
        column.requestLayout()
    }

    private fun setAway(view: View, isAway: Boolean) {
        if (isAway && view.visibility != View.GONE) {
            view.visibility = View.GONE
            view.setTag(R.id.brise_put_away, true)
        } else if (!isAway && view.getTag(R.id.brise_put_away) == true) {
            view.visibility = View.VISIBLE
            view.setTag(R.id.brise_put_away, null)
        }
    }
}
