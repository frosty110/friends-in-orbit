package app.orbit.ui.screens.home

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

/**
 * HOME-15: how a day's row lays out its calls' segments ([rhythmSegments]),
 * on the JVM. Replaces RhythmBarsTest, which pinned the 48dp columns the rows
 * replaced; the same promises carry over: every call keeps a segment, the
 * track is never overrun, and a longer call is never drawn shorter than a
 * shorter one on the same day.
 */
class RhythmSegmentsTest {

    private val width = 240f
    private val gap = 3f
    private val least = 8f
    private val eps = 1e-3f

    private fun minutes(vararg m: Int): List<Int> = m.map { it * 60 }

    private fun placed(seconds: List<Int>, busiest: List<Int>): List<RhythmSegment> =
        rhythmSegments(seconds, busiest.sumOf { it.toLong() }, width, gap, least)

    private fun segments(seconds: List<Int>, busiest: List<Int>): List<Float> =
        placed(seconds, busiest).map { it.width }

    private fun used(widths: List<Float>): Float = widths.sum() + gap * (widths.size - 1).coerceAtLeast(0)

    /** Where the last segment ends, as the layout places it. */
    private fun end(day: List<RhythmSegment>): Float = day.last().let { it.start + it.width }

    @Test
    fun `the busiest day fills its row exactly`() {
        val busiest = minutes(40, 5)
        val day = segments(busiest, busiest)
        assertEquals(width, used(day), eps)
        assertTrue(day[0] > day[1], "the 40-minute call is longer than the 5-minute one: $day")
    }

    @Test
    fun `a day half as busy fills half its row`() {
        val day = segments(minutes(20), busiest = minutes(40))
        assertEquals(width / 2f, day.single(), eps)
    }

    @Test
    fun `a short call on a quiet scale keeps the least width`() {
        val day = segments(minutes(3), busiest = minutes(120))
        assertEquals(least, day.single(), eps)
    }

    @Test
    fun `floors on top of the busiest day are fitted, never overrun`() {
        val busiest = minutes(60, 3, 3, 3)
        val day = segments(busiest, busiest)
        assertTrue(used(day) <= width + eps, "the row is not overrun: $day")
        assertTrue(day.all { it > 0f }, "every call keeps a segment: $day")
        assertTrue(day[0] >= day[1], "a longer call is never shorter: $day")
    }

    @Test
    fun `a crowded day keeps a segment for every call`() {
        val day = segments(List(40) { 3 * 60 }, busiest = List(40) { 3 * 60 })
        assertEquals(40, day.size)
        assertTrue(day.all { it > 0f }, "no call loses its segment: $day")
        assertTrue(used(day) <= width + eps, "the row is not overrun: ${used(day)}")
    }

    // Found in review (2026-12-09): with 50 calls the helper narrowed the gap
    // to about 2.45 units but the layout stepped by the full 3, so the
    // segments ran to about 267 of 240 and the last five fell off the track.
    // The helper now returns each segment's start, and the layout uses it.
    @Test
    fun `a crowded day keeps its segments inside the track, gaps and all`() {
        val calls = List(50) { 3 * 60 }
        val day = placed(calls, calls)
        assertTrue(end(day) <= width + eps, "the last segment ends inside the track: ${end(day)}")
        day.zipWithNext { a, b ->
            assertTrue(b.start >= a.start + a.width - eps, "no segment overlaps the one before it")
        }
        assertTrue(day.all { it.width > 0f }, "every call keeps a segment")
    }

    @Test
    fun `the busiest day's last segment ends on the track's end`() {
        val busiest = minutes(40, 5, 10)
        assertEquals(width, end(placed(busiest, busiest)), eps)
    }

    @Test
    fun `the order of the day is kept`() {
        val day = segments(minutes(5, 30, 10), busiest = minutes(5, 30, 10))
        assertTrue(day[1] > day[2] && day[2] > day[0], "widths follow each call's length in order: $day")
    }

    @Test
    fun `a quiet day has no segments`() {
        assertEquals(emptyList(), segments(emptyList(), busiest = minutes(30)))
    }
}
