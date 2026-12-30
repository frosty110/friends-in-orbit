package app.orbit.domain.usecase

import app.orbit.data.WidgetSource
import app.orbit.data.db.TransactionRunner
import app.orbit.data.entity.ListMembershipEntity
import app.orbit.data.repository.ListRepository
import app.orbit.domain.WidgetRefreshTrigger
import app.orbit.domain.clock.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * WIDGET-17: Later, tapped on a home-screen widget, for the person it leads
 * with. The move is [SkipContactUseCase]'s, the one the card's Later makes, so
 * the widget and the app keep one order between them; this adds only what a
 * widget needs around it. WIDGET-18: and the Undo that widget then offers.
 *
 * **Which list.** A widget on one list moves the person on that list, as that
 * list's card does. A widget on every list moves them on every list they are
 * on, each by its own list's amount (CARD-02): the user asked not to see this
 * person now, and a move on one list alone could bring the same name straight
 * back from another.
 *
 * **A stale tap.** A widget is a picture of a moment ago. If the person it
 * shows no longer leads (moved in the app, called, or moved by the first of
 * two quick taps), the tap writes nothing and the caller redraws. Without the
 * check a double tap would push the person out twice.
 *
 * **Undo.** Each widget holds the newest Later made on it, as the app's
 * UndoStack holds one, in memory: a process that dies takes the offer with it,
 * and the redraw that follows no longer shows it. A widget's Undo can be tapped
 * after its time (Android redraws when it gets to it), so what guards the write
 * is not the clock but the rows: it restores them only while they still say
 * what the Later wrote, and never over a call or a move made since.
 *
 * One tap at a time, or two quick ones could both pass these checks: hence the
 * [Mutex], and @Singleton so that there is one.
 */
@Singleton
class WidgetLaterUseCase @Inject constructor(
    private val surface: WidgetSurfaceUseCase,
    private val skipContact: SkipContactUseCase,
    private val listRepo: ListRepository,
    private val txRunner: TransactionRunner,
    private val clock: Clock,
    private val widgetRefreshTrigger: WidgetRefreshTrigger = WidgetRefreshTrigger { },
) {

    enum class Result {
        /** Someone else leads the widget now, or nobody does. */
        MOVED,

        /** They moved, and still come before everyone else on this widget. */
        STILL_LEADS,

        /** They were not leading any more; nothing was written. */
        STALE,

        /** Nobody moved: the person or their lists went meanwhile. */
        FAILED,
    }

    enum class UndoResult {
        /** The rows are back as they were. */
        UNDONE,

        /** The second of two quick taps: this Later is already undone. */
        ALREADY_UNDONE,

        /** The person was moved or called since, or the offer is gone; nothing was written. */
        TOO_LATE,
    }

    /** One Later a widget can take back: the rows [before] it and as it [wrote] them. */
    private class Offer(
        val token: Long,
        val contactId: Long,
        val before: List<ListMembershipEntity>,
        val wrote: List<ListMembershipEntity>,
        val shownUntil: Instant,
    )

    private val oneTapAtATime = Mutex()

    // By appWidgetId. Written under the mutex, read by renders without it.
    private val offers = ConcurrentHashMap<Int, Offer>()
    private var lastToken = 0L
    private var lastUndone: Long? = null

    suspend operator fun invoke(appWidgetId: Int, source: WidgetSource, contactId: Long): Result =
        oneTapAtATime.withLock {
            if (leader(source) != contactId) return@withLock Result.STALE
            val listId = (source as? WidgetSource.OneList)?.listId
            val before = rows(contactId, listId)
            val moved = skipContact(contactId = contactId, listId = listId)
            val wrote = rows(contactId, listId).filter { it !in before }
            if (wrote.isNotEmpty()) offerUndo(appWidgetId, contactId, before, wrote)
            when {
                // Asked first: over several lists, one that vanished mid-way makes
                // the whole result MembershipMissing, though the person did move.
                leader(source) != contactId -> Result.MOVED
                moved == MutationResult.MembershipMissing -> Result.FAILED
                else -> Result.STILL_LEADS
            }
        }

    /** The Undo [appWidgetId] should draw now, as the token its tap hands to [undo], or null. */
    fun undoToken(appWidgetId: Int): Long? =
        offers[appWidgetId]?.takeIf { clock.now().isBefore(it.shownUntil) }?.token

    /** WIDGET-18. [token] ties the tap to the Later it was drawn for, never to a newer one. */
    suspend fun undo(appWidgetId: Int, token: Long): UndoResult = oneTapAtATime.withLock {
        if (token == lastUndone) return@withLock UndoResult.ALREADY_UNDONE
        val offer = offers[appWidgetId]?.takeIf { it.token == token }
            ?: return@withLock UndoResult.TOO_LATE
        val now = rows(offer.contactId, listId = null)
        if (!now.containsAll(offer.wrote)) {
            offers.remove(appWidgetId)
            return@withLock UndoResult.TOO_LATE
        }
        val movedLists = offer.wrote.map { it.listId }.toSet()
        txRunner.withTransaction {
            offer.before.filter { it.listId in movedLists }.forEach { row ->
                listRepo.restoreMembershipSchedule(
                    contactId = row.contactId,
                    listId = row.listId,
                    nextDueAt = row.nextDueAt,
                    skipCount = row.skipCount,
                )
                listRepo.recomputeDueCountForList(row.listId, clock.now())
            }
        }
        // Only now: a write that threw keeps the offer, so "Try again" can.
        offers.remove(appWidgetId)
        lastUndone = token
        widgetRefreshTrigger.scheduleRefresh()
        UndoResult.UNDONE
    }

    private fun offerUndo(
        appWidgetId: Int,
        contactId: Long,
        before: List<ListMembershipEntity>,
        wrote: List<ListMembershipEntity>,
    ) {
        val now = clock.now()
        // From the clock, not from 1: a widget drawn by an earlier process may
        // still show that process's token, which must not match one of ours.
        lastToken = maxOf(lastToken + 1, now.toEpochMilli())
        offers[appWidgetId] = Offer(lastToken, contactId, before, wrote, now.plus(UNDO_SHOWN_FOR))
    }

    private suspend fun rows(contactId: Long, listId: Long?): List<ListMembershipEntity> =
        listRepo.observeMembershipsForContact(contactId).first().filter { listId == null || it.listId == listId }

    private suspend fun leader(source: WidgetSource): Long? = surface(source, max = 1).primary?.id

    companion object {
        /** How long a widget shows Undo: Material's longest snackbar. */
        val UNDO_SHOWN_FOR: Duration = Duration.ofSeconds(10)
    }
}
