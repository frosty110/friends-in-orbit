package app.orbit.domain.usecase

import app.orbit.data.WidgetSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * WIDGET-17: Later, tapped on a home-screen widget, for the person it leads
 * with. The move is [SkipContactUseCase]'s, the one the card's Later makes, so
 * the widget and the app keep one order between them; this adds only what a
 * widget needs around it.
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
 * One tap at a time, or two quick ones could both pass that check: hence the
 * [Mutex], and @Singleton so that there is one.
 */
@Singleton
class WidgetLaterUseCase @Inject constructor(
    private val surface: WidgetSurfaceUseCase,
    private val skipContact: SkipContactUseCase,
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

    private val oneTapAtATime = Mutex()

    suspend operator fun invoke(source: WidgetSource, contactId: Long): Result = oneTapAtATime.withLock {
        if (leader(source) != contactId) return@withLock Result.STALE
        val listId = (source as? WidgetSource.OneList)?.listId
        val moved = skipContact(contactId = contactId, listId = listId)
        when {
            // Asked first: over several lists, one that vanished mid-way makes
            // the whole result MembershipMissing, though the person did move.
            leader(source) != contactId -> Result.MOVED
            moved == MutationResult.MembershipMissing -> Result.FAILED
            else -> Result.STILL_LEADS
        }
    }

    private suspend fun leader(source: WidgetSource): Long? = surface(source, max = 1).primary?.id
}
