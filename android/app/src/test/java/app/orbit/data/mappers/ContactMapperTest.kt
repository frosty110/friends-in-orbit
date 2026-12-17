package app.orbit.data.mappers

import app.orbit.R
import app.orbit.data.entity.CallSource
import app.orbit.domain.callEventFixture
import app.orbit.domain.contactFixture
import app.orbit.ui.util.UiText
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import org.junit.Test

/**
 * [withCallStats] average must
 * exclude zero-duration events. MANUAL marks carry `durationSeconds == 0`
 * (unverified connections, not measured calls); averaging them in dragged a
 * 22-minute average down to 19 after a single logged connection. They still
 * count toward `totalCalls` and drive `lastCalledLabel`.
 *
 * The labels are [UiText] (strings_time.xml), so the assertions compare what
 * the mapper means to say: "22 min" is the minutes plural with 22, "today"
 * is time_ago_today.
 */
class ContactMapperTest {

    private val now: Instant = Instant.parse("2026-06-09T12:00:00Z")

    @Test
    fun `avg length excludes zero-duration manual marks`() {
        val base = contactFixture(id = 1L).toUiContact()
        val events = listOf(
            // Two measured 22-minute calls…
            callEventFixture(
                id = 1L, contactId = 1L,
                occurredAt = now.minusSeconds(7_200L), durationSeconds = 1_320,
            ),
            callEventFixture(
                id = 2L, contactId = 1L,
                occurredAt = now.minusSeconds(3_600L), durationSeconds = 1_320,
            ),
            // …and one manual mark. Averaged in, this read "19 min".
            callEventFixture(
                id = 3L, contactId = 1L,
                occurredAt = now, durationSeconds = 0,
                source = CallSource.MANUAL,
            ),
        )
        val hydrated = base.withCallStats(events, now)
        assertEquals(minutes(22), hydrated.avgLengthLabel)
        // The mark still counts as a call and still moves "last called".
        assertEquals(3, hydrated.totalCalls)
        assertEquals(TODAY, hydrated.lastCalledLabel)
    }

    @Test
    fun `manual-only history yields no average`() {
        val base = contactFixture(id = 1L).toUiContact()
        val events = listOf(
            callEventFixture(
                id = 1L, contactId = 1L,
                occurredAt = now, durationSeconds = 0,
                source = CallSource.MANUAL,
            ),
            callEventFixture(
                id = 2L, contactId = 1L,
                occurredAt = now.minusSeconds(60L), durationSeconds = 0,
                source = CallSource.MANUAL,
            ),
        )
        val hydrated = base.withCallStats(events, now)
        // No measured call, so no average (it used to be an em dash; each
        // screen now words the gap itself).
        assertNull(hydrated.avgLengthLabel)
        assertEquals(2, hydrated.totalCalls)
    }

    @Test
    fun `attempt does not count as a connection in the stats`() {
        val base = contactFixture(id = 1L).toUiContact()
        val events = listOf(
            // One real 10-minute connection today …
            callEventFixture(
                id = 1L, contactId = 1L,
                occurredAt = now, durationSeconds = 600,
                source = CallSource.CALL_LOG,
            ),
            // … and an attempt (voicemail) today: must not move stats.
            callEventFixture(
                id = 2L, contactId = 1L,
                occurredAt = now, durationSeconds = 0,
                source = CallSource.ATTEMPT,
            ),
        )
        val hydrated = base.withCallStats(events, now)
        assertEquals(minutes(10), hydrated.avgLengthLabel)
        // The attempt is excluded — one connection only.
        assertEquals(1, hydrated.totalCalls)
        assertEquals(TODAY, hydrated.lastCalledLabel)
    }

    @Test
    fun `attempt-only history reads as never connected`() {
        val base = contactFixture(id = 1L).toUiContact()
        val events = listOf(
            callEventFixture(
                id = 1L, contactId = 1L,
                occurredAt = now, durationSeconds = 0,
                source = CallSource.ATTEMPT,
            ),
        )
        val hydrated = base.withCallStats(events, now)
        // No connection ever → no "last contacted" (screen renders
        // "Never called"), zero call count, no average.
        assertNull(hydrated.lastCalledLabel)
        assertEquals(0, hydrated.totalCalls)
        assertNull(hydrated.avgLengthLabel)
    }

    @Test
    fun `empty event list leaves the contact untouched`() {
        // assertSame, not assertEquals — Contact.equals compares id only.
        val base = contactFixture(id = 1L).toUiContact()
        assertSame(base, base.withCallStats(emptyList(), now))
    }

    @Test
    fun `an average is stated from three measured calls, on every screen alike`() {
        // Two calls, of 11 minutes and 1 minute. The card said
        // "6 min" while his page said "Not enough calls yet" (CONTACT-02).
        val base = contactFixture(id = 1L).toUiContact()
        val two = listOf(
            callEventFixture(id = 1L, contactId = 1L, occurredAt = now.minusSeconds(7_200L), durationSeconds = 660),
            callEventFixture(id = 2L, contactId = 1L, occurredAt = now.minusSeconds(3_600L), durationSeconds = 60),
        )
        assertNull(base.withCallStats(two, now).statedAvgLength)

        val three = two + callEventFixture(id = 3L, contactId = 1L, occurredAt = now, durationSeconds = 360)
        assertEquals(minutes(6), base.withCallStats(three, now).statedAvgLength)
    }

    private fun minutes(n: Int): UiText = UiText.plural(R.plurals.time_duration_minutes, n, n)

    private companion object {
        val TODAY: UiText = UiText.res(R.string.time_ago_today)
    }
}
