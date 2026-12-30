package app.orbit.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.orbit.domain.usecase.WidgetLaterUseCase
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * Single choke-point for all widget-update enqueues (RESEARCH §Pitfall 2).
 *
 * Kotlin `object` — no injected deps; [WorkManager.getInstance] takes `context`
 * at every call site (mirrors RESEARCH Example 4, lines 540-570).
 *
 * Debounce contract (WIDGET-05): [scheduleImmediate] waits [REFRESH_DELAY_MS]
 * after the last write, so rapid-fire mutation triggers (e.g., bulk-move 40
 * contacts) coalesce into a single widget refresh rather than flooding the
 * launcher with up to 40 immediate re-renders, and a single Later reaches the
 * home screen before the user does.
 *
 * Periodic sweep (WIDGET-06): [schedulePeriodic] enqueues a 1-hour sweep so
 * active-hours boundary transitions (which no mutation triggers) are reflected
 * within ~1 hour even if the user never opens the app.
 *
 * Pitfall 6 (data-wipe path): [cancelAll] is called from
 * [app.orbit.data.repository.ResetService.resetAll] BEFORE the wipe so
 * orphaned workers don't read a now-empty DB, paired with one [refreshNow]
 * AFTER the wipe so placed widgets re-render the empty state at once
 * instead of the wiped person's name (WIDGET-06).
 *
 * Enforcement: ONLY this file and [WidgetUpdateWorker] may update a widget
 * (`widget.update*()`, or [androidx.glance.appwidget.GlanceAppWidgetManager]
 * to find the widgets to update). Reading one widget's own id to read its
 * settings (`widgetSnapshot`) is not an update.
 * Any call outside these two files is Pitfall 2 — flag it in code review.
 */
object WidgetUpdateScheduler {

    /** Unique work name for the debounced one-time update request. */
    const val UNIQUE_WORK = "orbit_widget_update"

    /** Unique work name for the 1-hour periodic sweep. */
    const val PERIODIC_WORK = "orbit_widget_periodic"

    /** Unique work name for the redraw that takes a widget's Undo away. */
    const val UNDO_EXPIRY_WORK = "orbit_widget_undo_expiry"

    /** WIDGET-05: how long a refresh waits for the writes to stop. */
    const val REFRESH_DELAY_MS = 500L

    /**
     * Enqueues a one-time widget update [REFRESH_DELAY_MS] from now, replacing
     * the one before it ([ExistingWorkPolicy.REPLACE]): each write restarts the
     * wait, so a burst still ends in one run (T-11-08 mitigation).
     *
     * Until 2026-12-25 this was KEEP with a 30 second delay, and the widget
     * fell out of step with the app in two ways. A Later took half a minute
     * to show. And KEEP drops a request while the unique work is running, not
     * only while it waits, so a write that landed after the worker had read
     * the people, but before it finished, was never drawn until the hourly
     * sweep. REPLACE cannot lose the last write: stopping a run half way is
     * safe because its replacement redraws every widget from current data.
     */
    fun scheduleImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
            .setInitialDelay(REFRESH_DELAY_MS, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * WIDGET-18: redraws once the newest Undo has had its time, so the button
     * goes away by itself. Its own name: under [UNIQUE_WORK] any write in those
     * seconds would replace it. A late run only leaves the button up longer,
     * and WidgetLaterUseCase guards what a late tap may write.
     */
    fun scheduleUndoExpiry(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
            .setInitialDelay(WidgetLaterUseCase.UNDO_SHOWN_FOR.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNDO_EXPIRY_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * The one undebounced refresh: enqueues the same [WidgetUpdateWorker] on
     * [UNIQUE_WORK] with no initial delay and [ExistingWorkPolicy.REPLACE].
     *
     * Reset-only (WIDGET-06). Everywhere else the debounce in
     * [scheduleImmediate] is the contract (WIDGET-05). A reset is one event
     * with nothing to coalesce, and the wiped name must leave the home screen
     * now. Do not call it from a mutation path.
     */
    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * The worker's redraw of one placed widget (WIDGET-05): bumps the widget's
     * [RefreshGenerationKey], then [GlanceAppWidget.update]s it.
     *
     * update() alone is not enough. When the widget's Glance session is still
     * running (about 45 seconds after it starts), update() only reloads the
     * widget's Glance state and recomposes; provideGlance, where the people
     * are read, does not run again, and the widget would redraw the previous
     * people. The bump is the change in that state the running session
     * watches for ([rememberWidgetSnapshot]); with no session running,
     * provideGlance reads fresh anyway and the bump costs one small write.
     * Seen on the emulator 2026-11-10 (widgets README, Known gotchas).
     */
    suspend fun redraw(context: Context, widget: GlanceAppWidget, glanceId: GlanceId) {
        bumpRefreshGeneration(context, glanceId)
        widget.update(context, glanceId)
    }

    /** [redraw]'s first half, apart so a test can check it without Glance's session. */
    internal suspend fun bumpRefreshGeneration(context: Context, glanceId: GlanceId) {
        updateAppWidgetState(context, glanceId) { state ->
            state[RefreshGenerationKey] = (state[RefreshGenerationKey] ?: 0L) + 1
        }
    }

    /**
     * WIDGET-12: redraws one widget now, for its settings screen. The user is
     * looking at the home screen behind it, so this is not debounced; it
     * updates only [appWidgetId], so it cannot coalesce with (or cancel) the
     * debounced fan-out the way [refreshNow] would. If the redraw throws, the
     * debounced refresh picks it up moments later rather than never
     * (rules.md Code 3), and the caller hears about it.
     */
    suspend fun refreshOne(context: Context, appWidgetId: Int) {
        val widget = widgetFor(context, appWidgetId) ?: return
        try {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            widget.update(context, glanceId)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            scheduleImmediate(context)
            throw t
        }
    }

    /**
     * WIDGET-17: redraws one widget now, after a tap on it ([LaterAction], [UndoLaterAction]).
     * [redraw], not a bare update: the tap changed who the widget shows, and
     * the tap itself often lands in a running session. The other widgets
     * follow through the write's own debounced refresh (WIDGET-06). A redraw
     * that throws leaves it to that refresh too, and asks for one in case the
     * tap wrote nothing (rules.md Code 3).
     */
    suspend fun redrawTapped(context: Context, glanceId: GlanceId) {
        try {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val widget = widgetFor(context, appWidgetId) ?: return
            redraw(context, widget, glanceId)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.tag("widget").w(t, "widget_redraw_failed")
            scheduleImmediate(context)
        }
    }

    /**
     * The Orbit widget placed as [appWidgetId], or null when that id is not
     * one of ours (Widget settings is exported, so any app could start it with
     * any id) or no longer placed.
     */
    fun widgetFor(context: Context, appWidgetId: Int): GlanceAppWidget? {
        val provider = AppWidgetManager.getInstance(context)
            .getAppWidgetInfo(appWidgetId)
            ?.provider
            ?: return null
        if (provider.packageName != context.packageName) return null
        return when (provider.className) {
            OrbitWidget2x2Receiver::class.java.name -> OrbitWidget2x2()
            OrbitWidget4x2Receiver::class.java.name -> OrbitWidget4x2()
            else -> null
        }
    }

    /**
     * Enqueues (or re-anchors, idempotent) a 1-hour periodic widget sweep.
     *
     * [ExistingPeriodicWorkPolicy.KEEP] makes re-registration on every cold start
     * a no-op — the existing in-flight periodic work is never re-scheduled.
     * Called from [app.orbit.OrbitApp.onCreate] once per cold start so
     * active-hours boundary transitions are reflected within 1 hour.
     */
    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /**
     * Cancels the debounced one-time work, the Undo expiry and the 1-hour
     * periodic sweep.
     *
     * Called from [app.orbit.data.repository.ResetService.resetAll] (the
     * Settings "delete all data" path) so orphaned WorkManager records do not
     * fire after a full data reset (RESEARCH §Pitfall 6). ResetService pairs
     * this with one [refreshNow] after the wipe so placed widgets immediately
     * re-render the empty state, "All quiet for now." (WIDGET-06).
     */
    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(UNIQUE_WORK)
        wm.cancelUniqueWork(UNDO_EXPIRY_WORK)
        wm.cancelUniqueWork(PERIODIC_WORK)
    }
}
