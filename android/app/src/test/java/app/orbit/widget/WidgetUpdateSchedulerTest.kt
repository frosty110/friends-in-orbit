package app.orbit.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [WidgetUpdateScheduler] enqueue / cancel assertions — WIDGET-05, WIDGET-06.
 *
 * Test pattern mirrors [app.orbit.notify.ListPromptWorkerTest]: Robolectric +
 * WorkManagerTestInitHelper initialises an isolated WorkManager so enqueue/cancel
 * state is inspectable without actually running workers.
 *
 * @Config(sdk = [33]) targets Android 13, the minimum WorkManager-periodic SDK
 * where REQUIRE_DEVICE_IDLE is available.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class WidgetUpdateSchedulerTest {

    private lateinit var context: Application
    private lateinit var wm: WorkManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Application>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        wm = WorkManager.getInstance(context)
    }

    // ─── WidgetUpdateScheduler enqueue / cancel ─────────────────────────────

    /** A refresh waits out the debounce as one unique work item. */
    @Test
    fun scheduleImmediate_enqueuesOneUniqueWork() {
        WidgetUpdateScheduler.scheduleImmediate(context)

        val infos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get()
        assertNotNull(infos, "work infos must not be null")
        assertEquals(1, infos.size, "exactly one work item must be enqueued")
        assertEquals(
            WorkInfo.State.ENQUEUED,
            infos.single().state,
            "work state must be ENQUEUED",
        )
    }

    /** Rapid successive calls coalesce into a single pending work item. */
    @Test
    fun scheduleImmediate_rapidCallsCoalesceToOneWorker() {
        repeat(10) { WidgetUpdateScheduler.scheduleImmediate(context) }

        val infos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get()
        assertNotNull(infos, "work infos must not be null")
        assertEquals(
            1,
            infos.size,
            "10 rapid calls must coalesce to exactly 1 enqueued item",
        )
    }

    /**
     * WIDGET-05: a write replaces the refresh before it instead of being
     * dropped in its favour. Under KEEP, until 2026-12-25, a write that landed
     * while the worker ran asked for nothing, and the widget kept the old
     * person until the hourly sweep.
     */
    @Test
    fun scheduleImmediate_theLastWriteOwnsTheRefresh() {
        WidgetUpdateScheduler.scheduleImmediate(context)
        val first = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get().single()

        WidgetUpdateScheduler.scheduleImmediate(context)

        val second = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get().single()
        assertNotEquals(first.id, second.id, "the later write must get its own refresh")
        assertEquals(WorkInfo.State.ENQUEUED, second.state)
    }

    /**
     * The domain's one door to a widget refresh (WIDGET-06):
     * [WorkManagerWidgetRefreshTrigger], the production binding every use case
     * gets, enqueues the same unique immediate update. Use-case tests inject a
     * no-op trigger, so until 2026-10-07 nothing showed the real one reaches
     * WorkManager at all.
     */
    @Test
    fun refreshTrigger_enqueuesTheImmediateUpdate() {
        WorkManagerWidgetRefreshTrigger(context).scheduleRefresh()

        val infos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get()
        assertEquals(1, infos.size, "one immediate update is enqueued")
        assertEquals(WorkInfo.State.ENQUEUED, infos.single().state)
    }

    /** Scheduling a periodic update enqueues a unique periodic work item. */
    @Test
    fun schedulePeriodic_enqueuesUniquePeriodicWork() {
        WidgetUpdateScheduler.schedulePeriodic(context)

        val infos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.PERIODIC_WORK).get()
        assertNotNull(infos, "work infos must not be null")
        assertEquals(1, infos.size, "exactly one periodic work item must be enqueued")
        // The WorkManager test initializer may run the periodic work immediately,
        // so accept ENQUEUED or RUNNING — both confirm the periodic work was registered.
        val state = infos.single().state
        val registered = state == WorkInfo.State.ENQUEUED || state == WorkInfo.State.RUNNING
        assertEquals(true, registered, "periodic work state must be ENQUEUED or RUNNING (got $state)")
    }

    /**
     * refreshNow() (WIDGET-06, the reset path) replaces a pending debounced
     * refresh with an undelayed one on the same unique name, so the wiped
     * name leaves the home screen at once. The new
     * request has no delay, so the test executor may already have started
     * it: it is a different request, and it is never CANCELLED.
     */
    @Test
    fun refreshNow_replacesThePendingDebouncedRefreshWithAnUndelayedOne() {
        WidgetUpdateScheduler.scheduleImmediate(context)
        val debounced = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get().single()
        assertEquals(WorkInfo.State.ENQUEUED, debounced.state, "the debounced refresh waits on its delay")
        assertEquals(500L, debounced.initialDelayMillis, "WIDGET-05: the debounce is half a second")

        WidgetUpdateScheduler.refreshNow(context)

        val infos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get()
        assertEquals(1, infos.size, "REPLACE leaves exactly one record on the unique name")
        assertNotEquals(debounced.id, infos.single().id, "the pending debounced refresh must be replaced")
        assertNotEquals(WorkInfo.State.CANCELLED, infos.single().state, "the undelayed refresh must be live")
        assertEquals(0L, infos.single().initialDelayMillis, "refreshNow must not wait out the debounce")
    }

    /**
     * WIDGET-18: Undo leaves by a redraw of its own, which the refresh every
     * write asks for must not replace, and which a reset cancels.
     */
    @Test
    fun undoExpiry_waitsOutTheOffer_besideTheDebouncedRefresh() {
        WidgetUpdateScheduler.scheduleUndoExpiry(context)
        WidgetUpdateScheduler.scheduleImmediate(context)

        val expiry = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNDO_EXPIRY_WORK).get().single()
        assertEquals(WorkInfo.State.ENQUEUED, expiry.state)
        assertEquals(10_000L, expiry.initialDelayMillis)

        WidgetUpdateScheduler.cancelAll(context)

        val after = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNDO_EXPIRY_WORK).get()
        assertEquals(true, after.all { it.state == WorkInfo.State.CANCELLED })
    }

    /** cancelAll() cancels both the one-time and periodic work names. */
    @Test
    fun cancelAll_cancelsBothWorkNames() {
        WidgetUpdateScheduler.scheduleImmediate(context)
        WidgetUpdateScheduler.schedulePeriodic(context)

        WidgetUpdateScheduler.cancelAll(context)

        val immediateInfos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.UNIQUE_WORK).get()
        val periodicInfos = wm.getWorkInfosForUniqueWork(WidgetUpdateScheduler.PERIODIC_WORK).get()

        // WorkManager test harness may return empty list or CANCELLED state after cancelUniqueWork.
        val immediateAllCancelled = immediateInfos.isEmpty() ||
            immediateInfos.all { it.state == WorkInfo.State.CANCELLED }
        val periodicAllCancelled = periodicInfos.isEmpty() ||
            periodicInfos.all { it.state == WorkInfo.State.CANCELLED }

        assertEquals(true, immediateAllCancelled, "immediate work must be CANCELLED after cancelAll")
        assertEquals(true, periodicAllCancelled, "periodic work must be CANCELLED after cancelAll")
    }

    // ─── widgetFor: Widget settings' guard (WIDGET-12) ──────────────────────

    /**
     * Widget settings is exported, so any app can start it with any id. An id
     * that names no placed widget, or no id at all, gets no settings screen
     * and no refresh. (That a placed Orbit widget resolves to its class is a
     * device check: placing one under Robolectric runs Glance's update, which
     * needs the Hilt graph these tests do not build.)
     */
    @Test
    fun widgetFor_refusesAnIdThatNamesNoPlacedWidget() {
        assertNull(WidgetUpdateScheduler.widgetFor(context, AppWidgetManager.INVALID_APPWIDGET_ID))
        assertNull(WidgetUpdateScheduler.widgetFor(context, 4_242))
    }

    /**
     * WIDGET-05: a running Glance session only reloads the widget's Glance
     * state on update(), so the worker's redraw must change that state every
     * time, or the session redraws the previous people (seen on the emulator
     * 2026-11-10). Each redraw moves this widget's generation and no other's.
     * That the session re-reads on the change is a device check: Glance does
     * not compose under these tests.
     */
    @Test
    fun redraw_movesThisWidgetsRefreshGenerationEveryTime() = runTest {
        val widget = AppWidgetId(4_301)
        val other = AppWidgetId(4_302)
        suspend fun generation(id: AppWidgetId) =
            getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[RefreshGenerationKey]

        assertNull(generation(widget), "a widget never redrawn has no generation")

        WidgetUpdateScheduler.bumpRefreshGeneration(context, widget)
        val first = generation(widget)
        WidgetUpdateScheduler.bumpRefreshGeneration(context, widget)
        val second = generation(widget)

        assertNotNull(first)
        assertNotNull(second)
        assertNotEquals(first, second, "every redraw must change what the session watches")
        assertNull(generation(other), "one widget's redraw leaves another's state alone")
    }
}
