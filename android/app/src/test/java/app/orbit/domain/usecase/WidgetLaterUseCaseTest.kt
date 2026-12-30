package app.orbit.domain.usecase

import app.orbit.data.WidgetSource
import app.orbit.data.db.TransactionRunner
import app.orbit.data.entity.ListMembershipEntity
import app.orbit.data.repository.ListRepository
import app.orbit.domain.FakeCallEventRepository
import app.orbit.domain.FakeContactRepository
import app.orbit.domain.FakeListRepository
import app.orbit.domain.FakeRuleTemplateRepository
import app.orbit.domain.JsonProvider
import app.orbit.domain.WidgetRefreshTrigger
import app.orbit.domain.clock.TestClock
import app.orbit.domain.contactFixture
import app.orbit.domain.listFixture
import app.orbit.domain.membershipFixture
import app.orbit.domain.ruleTemplateFixture
import app.orbit.domain.usecase.WidgetLaterUseCase.Result
import app.orbit.domain.usecase.WidgetLaterUseCase.UndoResult
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * WIDGET-17, WIDGET-18: Later from the widget and its Undo, over the real surface and skip use cases
 * on fakes. Lists here have at most ten people, so a Later is one day (CARD-02).
 */
class WidgetLaterUseCaseTest {

    private val T0: Instant = Instant.parse("2026-01-01T12:00:00Z")
    private val day: Duration = Duration.ofDays(1)

    private inner class Setup(
        memberships: List<ListMembershipEntity>,
        listIds: List<Long> = listOf(10L, 20L),
        skipWrites: (FakeListRepository) -> ListRepository = { it },
    ) {
        val listRepo = FakeListRepository(listIds.map { listFixture(id = it) }, memberships)
        var refreshes = 0
        private val contactRepo = FakeContactRepository((1L..3L).map { contactFixture(id = it) })
        private val calls = FakeCallEventRepository()
        private val templates = FakeRuleTemplateRepository(listOf(ruleTemplateFixture(id = 1L)))
        val clock = TestClock(T0)
        private val json = JsonProvider.json
        private val txRunner = object : TransactionRunner {
            override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
        }
        private val trigger = WidgetRefreshTrigger { refreshes++ }
        private val writes = skipWrites(listRepo)
        val later = WidgetLaterUseCase(
            surface = WidgetSurfaceUseCase(
                surfaceNext = SurfaceNextUseCase(contactRepo, listRepo, calls, templates, clock, json),
                surfaceQueue = SurfaceQueueUseCase(contactRepo, listRepo, calls, templates, clock, json),
                listRepo = listRepo,
                clock = clock,
                zoneId = ZoneOffset.UTC,
            ),
            skipContact = SkipContactUseCase(
                txRunner = txRunner,
                contactRepo = contactRepo,
                listRepo = writes,
                clock = clock,
                widgetRefreshTrigger = trigger,
            ),
            listRepo = writes,
            txRunner = txRunner,
            clock = clock,
            widgetRefreshTrigger = trigger,
        )

        suspend fun rowsOf(contactId: Long): List<ListMembershipEntity> =
            listRepo.observeMembershipsForContact(contactId).first()

        suspend fun dueOn(contactId: Long): Map<Long, Instant?> =
            listRepo.observeMembershipsForContact(contactId).first().associate { it.listId to it.nextDueAt }
    }

    private fun member(contactId: Long, listId: Long, due: Instant) =
        membershipFixture(contactId = contactId, listId = listId, nextDueAt = due)

    @Test
    fun oneList_movesTheLeadOnThatListAlone_andTheNextPersonLeads() = runTest {
        val s = Setup(
            listOf(
                member(1L, 10L, T0.minus(day)),
                member(2L, 10L, T0),
                member(1L, 20L, T0.minus(day)),
            ),
        )

        assertEquals(Result.MOVED, s.later(WIDGET, WidgetSource.OneList(10L), contactId = 1L))

        assertEquals(mapOf<Long, Instant?>(10L to T0.plus(day), 20L to T0.minus(day)), s.dueOn(1L))
        assertEquals(1, s.refreshes, "the other widgets follow (WIDGET-06)")
    }

    /** Moved on one list only, the same name would come straight back from the other. */
    @Test
    fun everyList_movesTheLeadOnEachListTheyAreOn() = runTest {
        val s = Setup(
            listOf(
                member(1L, 10L, T0.minus(day)),
                member(1L, 20L, T0.minusSeconds(60)),
                member(2L, 20L, T0),
            ),
        )

        assertEquals(Result.MOVED, s.later(WIDGET, WidgetSource.EveryList, contactId = 1L))

        assertEquals(mapOf<Long, Instant?>(10L to T0.plus(day), 20L to T0.plus(day)), s.dueOn(1L))
    }

    /** Everyone else is further out than a Later goes: the move is real, the face is the same. */
    @Test
    fun aLeadWhoStillComesFirst_isReportedSo() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0), member(2L, 10L, T0.plus(Duration.ofDays(5)))))

        assertEquals(Result.STILL_LEADS, s.later(WIDGET, WidgetSource.EveryList, contactId = 1L))

        assertEquals(mapOf<Long, Instant?>(10L to T0.plus(day)), s.dueOn(1L))
    }

    @Test
    fun aTapOnSomeoneWhoNoLongerLeads_writesNothing() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.plus(day)), member(2L, 10L, T0)))

        assertEquals(Result.STALE, s.later(WIDGET, WidgetSource.EveryList, contactId = 1L))

        assertTrue(s.listRepo.incrementSkipCalls.isEmpty())
        assertEquals(0, s.refreshes)
    }

    @Test
    fun aDoubleTap_movesThePersonOnce() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)))

        val results = List(2) { async { s.later(WIDGET, WidgetSource.EveryList, contactId = 1L) } }.awaitAll()

        assertEquals(listOf(Result.MOVED, Result.STALE), results)
        assertEquals(1, s.listRepo.incrementSkipCalls.size)
    }

    /** The row went between the read and the write: nobody moved, and it says so (rules.md Code 3). */
    @Test
    fun aMoveThatFindsNoRow_isAFailure() = runTest {
        val s = Setup(
            memberships = listOf(member(1L, 10L, T0)),
            skipWrites = { inner ->
                object : ListRepository by inner {
                    override suspend fun incrementSkipCount(
                        contactId: Long,
                        listId: Long,
                        newNextDueAt: Instant,
                    ): MutationResult = MutationResult.MembershipMissing
                }
            },
        )

        assertEquals(Result.FAILED, s.later(WIDGET, WidgetSource.OneList(10L), contactId = 1L))
    }

    @Test
    fun aWidgetWhoseListIsGone_isStale() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0)), listIds = listOf(10L))

        assertEquals(Result.STALE, s.later(WIDGET, WidgetSource.OneList(99L), contactId = 1L))
    }

    // ─── Undo (WIDGET-18) ───────────────────────────────────────────────────

    @Test
    fun undo_putsBackEveryListTheLaterMoved() = runTest {
        val s = Setup(
            listOf(
                member(1L, 10L, T0.minus(day)),
                member(1L, 20L, T0.minusSeconds(60)),
                member(2L, 20L, T0),
            ),
        )
        val before = s.rowsOf(1L)
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        s.listRepo.recomputeDueCountCalls.clear()

        assertEquals(UndoResult.UNDONE, s.later.undo(WIDGET, assertNotNull(s.later.undoToken(WIDGET))))

        assertEquals(before, s.rowsOf(1L))
        assertEquals(setOf(10L, 20L), s.listRepo.recomputeDueCountCalls.map { it.listId }.toSet())
        assertEquals(2, s.refreshes, "the other widgets follow the Undo too (WIDGET-06)")
        assertNull(s.later.undoToken(WIDGET), "nothing left to take back")
    }

    @Test
    fun undo_isOfferedOnTheTappedWidgetOnly_andForTenSeconds() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)))
        assertNull(s.later.undoToken(WIDGET))

        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)

        assertNotNull(s.later.undoToken(WIDGET))
        assertNull(s.later.undoToken(WIDGET + 1))
        s.clock.advance(WidgetLaterUseCase.UNDO_SHOWN_FOR)
        assertNull(s.later.undoToken(WIDGET))
    }

    /** The move is just as real when the same person still leads. */
    @Test
    fun undo_isOfferedWhenTheSamePersonStillLeads_butNotForATapThatWroteNothing() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0)))

        assertEquals(Result.STALE, s.later(WIDGET, WidgetSource.EveryList, contactId = 2L))
        assertNull(s.later.undoToken(WIDGET))

        assertEquals(Result.STILL_LEADS, s.later(WIDGET, WidgetSource.EveryList, contactId = 1L))
        assertNotNull(s.later.undoToken(WIDGET))
    }

    /** Android redraws when it gets to it, so a button can outlive its ten seconds: it still works. */
    @Test
    fun undo_tappedLate_stillWorksWhileNothingChanged() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)))
        val before = s.rowsOf(1L)
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        val token = assertNotNull(s.later.undoToken(WIDGET))
        s.clock.advance(Duration.ofMinutes(1))

        assertEquals(UndoResult.UNDONE, s.later.undo(WIDGET, token))
        assertEquals(before, s.rowsOf(1L))
    }

    /** A call or a move in the app since the Later is newer, and stays. */
    @Test
    fun undo_neverOverwritesAChangeMadeSince() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)))
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        val token = assertNotNull(s.later.undoToken(WIDGET))
        s.listRepo.restoreMembershipSchedule(1L, 10L, nextDueAt = T0.plus(Duration.ofDays(30)), skipCount = 0)

        assertEquals(UndoResult.TOO_LATE, s.later.undo(WIDGET, token))

        assertEquals(mapOf<Long, Instant?>(10L to T0.plus(Duration.ofDays(30))), s.dueOn(1L))
        assertNull(s.later.undoToken(WIDGET))
    }

    /** Two people skipped in a row: the button is the second one's, and an old tap touches neither. */
    @Test
    fun undo_belongsToTheNewestLater() = runTest {
        val s = Setup((1L..3L).map { member(it, 10L, T0.minus(Duration.ofDays(4 - it))) })
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        val first = assertNotNull(s.later.undoToken(WIDGET))
        s.later(WIDGET, WidgetSource.EveryList, contactId = 2L)
        val second = assertNotNull(s.later.undoToken(WIDGET))

        assertEquals(UndoResult.TOO_LATE, s.later.undo(WIDGET, first))
        assertEquals(UndoResult.UNDONE, s.later.undo(WIDGET, second))

        assertEquals(mapOf<Long, Instant?>(10L to T0.plus(day)), s.dueOn(1L))
        assertEquals(mapOf<Long, Instant?>(10L to T0.minus(Duration.ofDays(2))), s.dueOn(2L))
    }

    @Test
    fun undo_doubleTap_undoesOnce() = runTest {
        val s = Setup(listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)))
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        val token = assertNotNull(s.later.undoToken(WIDGET))

        val results = List(2) { async { s.later.undo(WIDGET, token) } }.awaitAll()

        assertEquals(listOf(UndoResult.UNDONE, UndoResult.ALREADY_UNDONE), results)
    }

    /** "Try again" has to have something to try (rules.md Code 3). */
    @Test
    fun undo_whoseWriteThrows_keepsTheOffer() = runTest {
        var broken = true
        val s = Setup(
            memberships = listOf(member(1L, 10L, T0.minus(day)), member(2L, 10L, T0)),
            skipWrites = { inner ->
                object : ListRepository by inner {
                    override suspend fun restoreMembershipSchedule(
                        contactId: Long,
                        listId: Long,
                        nextDueAt: Instant?,
                        skipCount: Int,
                    ): MutationResult {
                        if (broken) error("disk full")
                        return inner.restoreMembershipSchedule(contactId, listId, nextDueAt, skipCount)
                    }
                }
            },
        )
        s.later(WIDGET, WidgetSource.EveryList, contactId = 1L)
        val token = assertNotNull(s.later.undoToken(WIDGET))

        assertFailsWith<IllegalStateException> { s.later.undo(WIDGET, token) }
        broken = false

        assertEquals(UndoResult.UNDONE, s.later.undo(WIDGET, token))
    }

    private companion object {
        const val WIDGET = 7
    }
}
