/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.Manifest.permission.READ_CALENDAR
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.provider.CalendarContract
import android.text.TextUtils
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.view.children
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryUdfpsInteractor
import com.android.systemui.keyguard.data.repository.BiometricSettingsRepository
import com.android.systemui.keyguard.domain.interactor.KeyguardBlueprintInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.shared.model.KeyguardSection
import com.android.systemui.keyguard.ui.view.DeviceEntryIconView
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.statusbar.notification.collection.NotifPipeline
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.collection.notifcollection.NotifCollectionListener
import com.android.systemui.statusbar.notification.interruption.KeyguardNotificationVisibilityProvider
import dagger.Lazy
import java.time.LocalDate
import java.time.ZoneId
import java.util.function.Consumer
import javax.inject.Inject
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import org.cobogos.brise.resources.R as BriseR

/** How many notifications an app has, with the [first] of them, whose icon it takes. */
data class AppCount<T>(val first: T, val count: Int)

/**
 * The counts of the lock screen, in the order of [notifications] and at most [limit] of them. The
 * summary Android keeps for a group is not one more notification, unless it is all the app has.
 */
fun <T> countsOf(
    notifications: List<T>,
    limit: Int,
    app: (T) -> String,
    isSummary: (T) -> Boolean,
): List<AppCount<T>> =
    byApp(notifications, app).take(limit).map { (_, own) ->
        val single = own.filterNot(isSummary).ifEmpty { own.take(1) }
        AppCount(single.first(), single.size)
    }

/** An event of the calendar, in milliseconds. */
data class CalendarEvent(val title: String, val begin: Long, val end: Long)

/** The event under way at [now], or the first to begin after it. */
fun nextEvent(events: List<CalendarEvent>, now: Long): CalendarEvent? =
    events.filter { it.end > now && it.title.isNotBlank() }.minByOrNull { it.begin }

/** The pattern of the time without its a.m. or p.m., which the status bar does not say either. */
fun withoutDayPeriod(pattern: String): String =
    pattern.filterNot { it == 'a' || it == 'b' || it == 'B' }.trim { it.isWhitespace() || it == '\u202f' || it == '\u00a0' }

/**
 * The lock screen: the wallpaper with a few lines of type at the bottom left. It takes the place of
 * the clock, the date, and the notifications of Android.
 */
class LockScreenSection
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    private val pipeline: Lazy<NotifPipeline>,
    private val visibility: Lazy<KeyguardNotificationVisibilityProvider>,
    private val keyguard: KeyguardInteractor,
    private val underGlass: DeviceEntryUdfpsInteractor,
    private val biometrics: BiometricSettingsRepository,
    private val blueprint: Lazy<KeyguardBlueprintInteractor>,
    private val user: UserTracker,
    private val privacy: Lazy<NotificationLockscreenUserManager>,
    @Background private val background: Handler,
) : KeyguardSection() {
    private var shade: View? = null
    private var words: LockScreenWords? = null
    private var binding: DisposableHandle? = null

    override fun addViews(constraintLayout: ConstraintLayout) {
        // Behind everything the lock screen has.
        shade = View(context).apply {
            id = R.id.brise_lock_shade
            background = shadeOf()
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }.also {
            // Under the status bar, which is under the root of the lock screen.
            val window = constraintLayout.parent as ViewGroup
            window.addView(
                it,
                window.indexOfChild(window.findViewById(R.id.notification_panel)),
                ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT),
            )
        }
        words = LockScreenWords(context).apply { id = R.id.brise_lock_words }.also(constraintLayout::addView)
    }

    override fun bindData(constraintLayout: ConstraintLayout) {
        val shade = shade ?: return
        val words = words ?: return
        binding?.dispose()
        val changes = Changes(words)
        pipeline.get().addCollectionListener(changes)
        visibility.get().addOnStateChangedListener(changes)
        changes.accept("bind")
        // With the screen off and the time on, there is no picture to darken, and nothing to count.
        val event = NextEvent(words)
        // It comes and goes with the lock screen, which is in another layer.
        var awake = 1f
        val together =
            ViewTreeObserver.OnPreDrawListener {
                shade.alpha = if (constraintLayout.isShown) constraintLayout.alpha * awake else 0f
                true
            }
        constraintLayout.viewTreeObserver.addOnPreDrawListener(together)
        val doze = words.repeatWhenAttached {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                launch("LockScreenSection#doze") {
                    keyguard.dozeAmount.collect { amount ->
                        awake = 1f - amount
                        words.counts.alpha = awake
                        constraintLayout.invalidate()
                    }
                }
                launch("LockScreenSection#finger") {
                    keyguard.keyguardTranslationY.collect { moved -> follow(constraintLayout, words, moved) }
                }
                // A face enrolled, or taken away, gives the block its place or takes it.
                launch("LockScreenSection#face") {
                    biometrics.isFaceAuthEnrolledAndEnabled.collect {
                        constraintLayout.findViewById<DeviceEntryIconView>(R.id.device_entry_icon_view)
                            ?.let { view -> SensorBlock.show(view, sensor()) }
                    }
                }
                launch("LockScreenSection#place") {
                    biometrics.isFaceAuthEnrolledAndEnabled.drop(1).collect { blueprint.get().refreshBlueprint() }
                }
                // Read when the screen turns on, and kept up to date only while it is.
                launch("LockScreenSection#event") {
                    keyguard.dozeAmount.map { it < 1f }.distinctUntilChanged().collect { event.follow(it) }
                }
            }
        }
        binding = DisposableHandle {
            doze.dispose()
            constraintLayout.viewTreeObserver.removeOnPreDrawListener(together)
            event.follow(false)
            pipeline.get().removeCollectionListener(changes)
            visibility.get().removeOnStateChangedListener(changes)
        }
    }

    /**
     * What is written goes with the finger. Android moves it [moved], a fraction of its own distance;
     * here the whole distance is the height of the screen.
     */
    private fun follow(root: ConstraintLayout, words: LockScreenWords, moved: Float) {
        val whole = context.resources.getDimensionPixelSize(R.dimen.keyguard_translate_distance_on_swipe_up)
        val finger = if (whole == 0) 0f else -root.height * moved / whole
        // The root already moved the words by what Android asks.
        words.children.forEach { it.translationY = finger - moved }
        root.findViewById<View>(R.id.keyguard_indication_area)?.translationY = finger
    }

    private fun sensor() = sensorOf(underGlass.isUdfpsSupported.value, biometrics.isFaceAuthEnrolledAndEnabled.value)

    override fun applyConstraints(constraintSet: ConstraintSet) {
        val side = context.resources.getDimensionPixelSize(BriseR.dimen.brise_space_6)
        val below = context.resources.getDimensionPixelSize(BriseR.dimen.brise_space_8)
        constraintSet.apply {
            constrainWidth(R.id.brise_lock_words, 0)
            constrainHeight(R.id.brise_lock_words, WRAP_CONTENT)
            connect(R.id.brise_lock_words, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, side)
            connect(R.id.brise_lock_words, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, side)
            val sensor = sensor()
            connect(
                R.id.brise_lock_words,
                ConstraintSet.BOTTOM,
                if (sensor != Sensor.NONE) R.id.device_entry_icon_view else R.id.keyguard_indication_area,
                ConstraintSet.TOP,
                below,
            )
            val block = R.id.device_entry_icon_view
            setVisibility(block, if (sensor == Sensor.NONE) View.GONE else View.VISIBLE)
            if (sensor == Sensor.FACE) {
                val size = context.resources.getDimensionPixelSize(R.dimen.brise_lock_sensor)
                val over = context.resources.getDimensionPixelSize(BriseR.dimen.brise_space_3)
                clear(block)
                constrainWidth(block, size)
                constrainHeight(block, size)
                connect(block, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                connect(block, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                connect(block, ConstraintSet.BOTTOM, R.id.keyguard_indication_area, ConstraintSet.TOP, over)
            }
        }
    }

    override fun removeViews(constraintLayout: ConstraintLayout) {
        binding?.dispose()
        binding = null
        shade?.let { (it.parent as? ViewGroup)?.removeView(it) }
        words?.let(constraintLayout::removeView)
        shade = null
        words = null
    }

    /** Darker at the bottom, where the words are, and a little at the top, behind the status bar. */
    private fun shadeOf() =
        GradientDrawable().apply {
            orientation = GradientDrawable.Orientation.TOP_BOTTOM
            setColors(
                intArrayOf(Color.argb(0.45f, 0f, 0f, 0f), Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(0.72f, 0f, 0f, 0f)),
                floatArrayOf(0f, 0.18f, 0.42f, 1f),
            )
        }

    /** Counts again when a notification comes, goes, or may no longer be shown, once for many at a time. */
    private inner class Changes(private val words: LockScreenWords) : NotifCollectionListener, Consumer<String> {
        private val count = Runnable { words.show(counts()) }

        override fun accept(reason: String) {
            words.removeCallbacks(count)
            words.post(count)
        }

        override fun onEntryAdded(entry: NotificationEntry) = accept("added")

        override fun onEntryUpdated(entry: NotificationEntry) = accept("updated")

        override fun onEntryRemoved(entry: NotificationEntry, reason: Int) = accept("removed")

        override fun onRankingApplied() = accept("ranking")
    }

    /** The next event of today. Read away from the main thread. */
    private inner class NextEvent(private val words: LockScreenWords) : ContentObserver(background) {
        private val read = Runnable {
            val now = System.currentTimeMillis()
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val next = if (isHidden()) null else nextEvent(eventsUntil(midnight, now), now)
            words.post { words.show(next) }
            again((next?.end ?: midnight) - now)
        }

        private var following = false

        /** Called on the main thread. */
        fun follow(on: Boolean) {
            if (on == following) return
            // Without the permission there is no event, and asking to be told of changes would throw.
            if (on && context.checkSelfPermission(READ_CALENDAR) != PERMISSION_GRANTED) return
            following = on
            background.removeCallbacks(read)
            if (on) {
                user.userContentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, this, user.userId)
                background.post(read)
            } else {
                user.userContentResolver.unregisterContentObserver(this)
            }
        }

        override fun onChange(selfChange: Boolean) = again(SETTLE)

        private fun again(delay: Long) {
            background.removeCallbacks(read)
            if (following) background.postDelayed(read, delay)
        }

        /** What is private does not show on a phone that asks for something to be unlocked. */
        private fun isHidden() =
            privacy.get().run { isLockscreenPublicMode(user.userId) && !userAllowsPrivateNotificationsInPublic(user.userId) }

        private fun eventsUntil(end: Long, now: Long): List<CalendarEvent> =
            runCatching {
                    val instances = CalendarContract.Instances.CONTENT_URI.buildUpon().appendPath("$now").appendPath("$end").build()
                    val columns =
                        arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END)
                    // An event of the whole day has no time to say, and would hide the ones that do.
                    val which = "${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.VISIBLE} = 1"
                    user.userContentResolver.query(instances, columns, which, null, null)?.use { rows ->
                        buildList {
                            while (rows.moveToNext()) add(CalendarEvent(rows.getString(0).orEmpty(), rows.getLong(1), rows.getLong(2)))
                        }
                    }
                }
                // Without a calendar there is no event.
                .getOrNull()
                .orEmpty()
    }

    private fun counts(): List<AppCount<NotificationEntry>> =
        countsOf(
            pipeline.get().allNotifs
                .filterNot(visibility.get()::shouldHideNotification)
                .sortedBy { it.ranking.rank },
            MOST_APPS,
            { "${it.sbn.packageName}|${it.sbn.normalizedUserId}" },
            { it.sbn.notification.isGroupSummary },
        )

    private companion object {
        /** What fits in one line of a narrow phone. */
        const val MOST_APPS = 5

        /** The calendar says it changed many times in a row, in milliseconds. */
        const val SETTLE = 500L
    }
}

/** The lines themselves. They are light in both themes, whatever the picture. */
class LockScreenWords(context: Context) : LinearLayout(context) {
    private val locale = resources.configuration.locales[0]
    private var shown: List<Pair<String, Int>>? = null

    private lateinit var time: TextClock

    /** What it is, and when. */
    private val event = List(2) {
        TextView(context).apply {
            setTextAppearance(BriseR.style.Brise_Type_Caption)
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
    }

    val counts = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    init {
        orientation = VERTICAL
        addView(
            clock(BriseR.style.Brise_Type_Display).apply {
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize * TIME)
                includeFontPadding = false
                fontFeatureSettings = "tnum"
                format12Hour = withoutDayPeriod(DateFormat.getBestDateTimePattern(locale, "hm"))
                format24Hour = DateFormat.getBestDateTimePattern(locale, "Hm")
            }
                .also { time = it },
            // The line of Display is as tall as its type. What the typeface adds under it is taken back.
            LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                val added = time.paint.fontMetricsInt.run { descent - ascent } - time.textSize
                bottomMargin = -(added / 2).toInt()
            },
        )
        val gap = resources.getDimensionPixelSize(BriseR.dimen.brise_space_2)
        addView(
            clock(BriseR.style.Brise_Type_Title).apply {
                val date = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
                format12Hour = date
                format24Hour = date
            },
            LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = gap },
        )
        for (line in event) addView(line, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        (event[0].layoutParams as LayoutParams).topMargin = gap
        show(null as CalendarEvent?)
        addView(
            counts,
            LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = gap + resources.getDimensionPixelSize(BriseR.dimen.brise_space_4)
            },
        )
        counts.visibility = GONE
    }

    fun show(next: CalendarEvent?) {
        event.forEach { it.visibility = if (next == null) GONE else VISIBLE }
        if (next == null) return
        event[0].text = next.title
        event[1].text = DateUtils.formatDateRange(context, next.begin, next.end, DateUtils.FORMAT_SHOW_TIME)
    }

    fun show(apps: List<AppCount<NotificationEntry>>) {
        val now = apps.map { it.first.key to it.count }
        if (now == shown) return
        shown = now
        counts.removeAllViews()
        counts.visibility = if (apps.isEmpty()) GONE else VISIBLE
        apps.forEachIndexed { index, app ->
            counts.addView(
                countOf(app),
                LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    if (index > 0) marginStart = resources.getDimensionPixelSize(BriseR.dimen.brise_space_5)
                },
            )
        }
    }

    private fun countOf(app: AppCount<NotificationEntry>) =
        TextView(context).apply {
            setTextAppearance(BriseR.style.Brise_Type_Title)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            text = String.format(locale, "%d", app.count)
            val size = resources.getDimensionPixelSize(BriseR.dimen.brise_size_icon)
            val icon = app.first.sbn.notification.smallIcon?.loadDrawable(app.first.sbn.getPackageContext(context))
            icon?.setBounds(0, 0, size, size)
            setCompoundDrawablesRelative(icon, null, null, null)
            compoundDrawableTintList = ColorStateList.valueOf(Color.WHITE)
            compoundDrawablePadding = resources.getDimensionPixelSize(BriseR.dimen.brise_space_2)
        }

    private fun clock(style: Int) =
        TextClock(context).apply {
            setTextAppearance(style)
            setTextColor(Color.WHITE)
        }

    private companion object {
        /** The time is Display at one and a half times its size. */
        const val TIME = 1.5f
    }
}
