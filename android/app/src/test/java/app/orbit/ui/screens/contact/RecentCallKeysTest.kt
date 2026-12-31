package app.orbit.ui.screens.contact

import kotlin.test.assertEquals
import org.junit.Test

/** CONTACT-12 and LOG-03: which calls the page lists, and whether "All calls" follows. */
class RecentCallKeysTest {

    private val ids = (101L..112L).toList()

    @Test
    fun the_five_newest_then_all_calls() {
        assertEquals(ids.take(5) + ContactDetailItemKey.ALL_CALLS, recentCallKeys(ids, scrollTo = null))
    }

    @Test
    fun five_or_fewer_are_all_listed_with_no_row_to_the_rest() {
        assertEquals(ids.take(5), recentCallKeys(ids.take(5), scrollTo = null))
        assertEquals(ids.take(3), recentCallKeys(ids.take(3), scrollTo = null))
        assertEquals(emptyList(), recentCallKeys(emptyList(), scrollTo = null))
    }

    @Test
    fun a_deep_link_to_an_older_call_lists_every_call_down_to_it() {
        assertEquals(ids.take(9) + ContactDetailItemKey.ALL_CALLS, recentCallKeys(ids, scrollTo = 109L))
        assertEquals(ids, recentCallKeys(ids, scrollTo = 112L))
    }

    @Test
    fun a_deep_link_to_a_recent_or_unknown_call_keeps_the_five() {
        assertEquals(ids.take(5) + ContactDetailItemKey.ALL_CALLS, recentCallKeys(ids, scrollTo = 102L))
        assertEquals(ids.take(5) + ContactDetailItemKey.ALL_CALLS, recentCallKeys(ids, scrollTo = 999L))
    }
}
