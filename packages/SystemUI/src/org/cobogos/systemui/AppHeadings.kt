/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.UserHandle
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.plugins.statusbar.NotificationMenuRowPlugin
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.collection.GroupEntry
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.collection.PipelineEntry
import com.android.systemui.statusbar.notification.collection.render.NodeController
import com.android.systemui.statusbar.notification.row.ExpandableNotificationRow
import com.android.systemui.statusbar.notification.stack.SectionHeaderView
import com.android.systemui.statusbar.notification.stack.SwipeableView

/** An app and its notifications, in the order they are shown. */
data class AppNotifications<T>(val app: String, val notifications: List<T>)

/**
 * Puts together the notifications of each app. An app takes the place of its first notification, so
 * what Android ranks highest stays at the top.
 */
fun <T> byApp(notifications: List<T>, app: (T) -> String): List<AppNotifications<T>> =
    notifications.groupBy(app).map { (name, own) -> AppNotifications(name, own) }

/** The cards of the Action Center, each app under its heading, in place of Android's sections. */
class AppHeadings(private val context: Context) {
    private val headings = mutableMapOf<String, AppHeading>()

    /** Calls [heading] and [card] in the order in which they are on the screen. */
    fun build(entries: List<PipelineEntry>, heading: (NodeController) -> Unit, card: (PipelineEntry) -> Unit) {
        // Android gathers many notifications of an app in one card. Here each has its own.
        val cards =
            entries.flatMap { entry ->
                if (entry is GroupEntry && entry.children.isNotEmpty()) entry.children else listOf(entry)
            }
        val apps = byApp(cards, ::keyOf)
        headings.keys.retainAll(apps.map { it.app }.toSet())
        apps.forEach { (app, own) ->
            own.firstNotNullOfOrNull(::notificationOf)?.let { first ->
                heading(
                    headings
                        .getOrPut(app) { AppHeading(context, app) }
                        .also { it.show(first, own.mapNotNull(::notificationOf)) }
                )
            }
            own.forEach {
                notificationOf(it)?.row?.let { row -> Cards.setUnderHeading(row, true) }
                card(it)
            }
        }
    }

    /** The lock screen has no headings. */
    fun putAway(entries: List<PipelineEntry>) =
        entries
            .flatMap { if (it is GroupEntry) it.children + listOfNotNull(it.summary) else listOf(it) }
            .forEach { entry -> notificationOf(entry)?.row?.let { Cards.setUnderHeading(it, false) } }

    private fun keyOf(entry: PipelineEntry) =
        notificationOf(entry)?.let { "${it.sbn.packageName}|${it.sbn.normalizedUserId}" } ?: entry.key

    private fun notificationOf(entry: PipelineEntry): NotificationEntry? =
        when (entry) {
            is NotificationEntry -> entry
            is GroupEntry -> entry.summary
            else -> null
        }
}

/** The heading of one app: its icon and its name. */
private class AppHeading(private val context: Context, app: String) : NodeController {
    override val nodeLabel = "heading $app"

    override val view: AppHeadingView =
        (LayoutInflater.from(context).inflate(R.layout.brise_app_heading, FrameLayout(context), false) as AppHeadingView)
            .apply {
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
            }

    fun show(first: NotificationEntry, all: List<NotificationEntry>) {
        view.setApp(nameOf(first), first)
        view.cards = all.filter { it.isClearable }.mapNotNull { it.row }
        view.staysWhenDismissed = all.any { !it.isClearable }
    }

    private fun nameOf(entry: NotificationEntry): String {
        val packages = context.packageManager
        return runCatching {
                packages
                    .getApplicationInfoAsUser(entry.sbn.packageName, 0, UserHandle.of(entry.sbn.normalizedUserId))
                    .loadLabel(packages)
                    .toString()
            }
            .getOrDefault(entry.sbn.packageName)
    }

    override fun onViewAdded() {
        view.resetTranslation()
        view.setContentVisibleAnimated(true)
    }

    override fun offerToKeepInParentForAnimation() = false

    override fun removeFromParentIfKeptForAnimation() = false

    override fun resetKeepInParentForAnimation() {}
}

/** Swiping it sideways takes the cards of the app along, and dismisses them. */
class AppHeadingView(context: Context, attributes: AttributeSet?) :
    SectionHeaderView(context, attributes), SwipeableView {
    /** The cards that can be dismissed. */
    var cards: List<ExpandableNotificationRow> = emptyList()

    /** The app also has a card that cannot be dismissed, so the heading comes back. */
    var staysWhenDismissed = false

    val isDismissable
        get() = cards.isNotEmpty()

    /** Call it when the heading has been swiped out. */
    fun dismissCards() {
        val dismissed = cards
        if (staysWhenDismissed) {
            // Without the cards, which stay out of the screen until they are removed.
            cards = emptyList()
            resetTranslation()
        }
        dismissed.forEach { it.performDismiss(false) }
    }

    // The finger and the animation that follows it both come through here.
    override fun setTranslationX(translationX: Float) {
        if (translationX != getTranslationX()) cards.forEach { it.translation = translationX }
        super.setTranslationX(translationX)
    }

    override fun hasFinishedInitialization() = true

    override fun createMenu(): NotificationMenuRowPlugin? = null

    override fun isRemoved() = false

    override fun resetTranslation() {
        translationX = 0f
    }

    fun setApp(name: String, entry: NotificationEntry) {
        updateColors()
        requireViewById<TextView>(R.id.header_label).apply {
            text = name.uppercase(resources.configuration.locales[0])
            contentDescription = name
        }
        requireViewById<ImageView>(R.id.app_icon)
            .setImageDrawable(entry.sbn.notification.smallIcon?.loadDrawable(entry.sbn.getPackageContext(context)))
    }

    /** The theme or the Accent changed while the heading was there. */
    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        updateColors()
    }

    private fun updateColors() {
        val color = context.getColor(com.android.internal.R.color.materialColorOnSurfaceVariant)
        requireViewById<TextView>(R.id.header_label).setTextColor(color)
        requireViewById<ImageView>(R.id.app_icon).imageTintList = ColorStateList.valueOf(color)
    }

    override fun applyContentTransformation(contentAlpha: Float, translationY: Float) {
        super.applyContentTransformation(contentAlpha, translationY)
        requireViewById<View>(R.id.app_icon).apply {
            alpha = contentAlpha
            this.translationY = translationY
        }
    }
}
