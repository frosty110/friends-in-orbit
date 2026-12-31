package app.orbit.ui.screens.contact

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.orbit.R
import app.orbit.data.CallDirection
import app.orbit.data.CallEntry
import app.orbit.ui.components.LocalPrivacyCurtain
import app.orbit.ui.util.UiText
import app.orbit.ui.util.formatDuration
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Contact detail's semantics on the JVM (the ContactDetailCurtainTest
 * precedent): what is on screen and what TalkBack hears, over the stateless
 * content with no ViewModel.
 *
 * The deep-link test is the regression for contact-detail-1: arriving from
 * Call history scrolled one item too far for a person on one list, because
 * the index was hand-counted ("8 = max items before recent calls"), so the
 * target call and its "Add note to this call" field sat just above the fold.
 * The rows are now keyed by call-event id and the index comes from the same
 * key list that builds the LazyColumn. Robolectric's default window is
 * 320x470dp, so twenty calls are well past the fold.
 *
 * The pane-title tests cover every state: the person's name while there is
 * one, and the message's heading when there is not (NotFound, Error), so
 * TalkBack announces the screen either way. Until 2026-10-06 the two
 * person-less states set no pane title at all, and the app bar has no title
 * here to fall back on.
 *
 * The Recent calls tests (2026-10-08, rules.md Design 9) pin that a call row
 * says its kind in words and draws no icon for it: "Outgoing · 12 min",
 * "Incoming · 12 min", "Logged", "Attempted", the same under the curtain, and
 * no description carrying the direction a second time.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class ContactDetailScreenTest {

    @get:Rule val compose = createComposeRule()

    /** [count] calls, newest first, each "N days ago" so every row reads differently. */
    private fun calls(count: Int): Pair<List<CallEntry>, List<Long>> {
        val entries = (1..count).map { i ->
            CallEntry(
                direction = if (i % 2 == 0) CallDirection.Incoming else CallDirection.Outgoing,
                relativeWhen = UiText.plural(R.plurals.time_ago_days, i, i),
                lengthLabel = formatDuration(i * 60)
            )
        }
        return entries to (1..count).map { 100L + it }
    }

    private fun scrollTo(key: Any) {
        compose.onNode(hasScrollToKeyAction()).performScrollToKey(key)
    }

    @Test
    fun arriving_from_a_call_shows_that_row_and_add_note_to_this_call() {
        val (recentCalls, ids) = calls(20)
        // The fifteenth call: on a single list it was the one row that the
        // old arithmetic scrolled past.
        val target = ids[14]
        compose.setContent {
            ContactDetailPreviewHost(
                previewState.copy(
                    listsOn = listOf("Inner orbit"),
                    recentCalls = recentCalls,
                    recentCallEventIds = ids,
                    scrollToCallEventId = target,
                    retroNoteAffordanceFor = target
                )
            )
        }
        compose.onNodeWithText("15 days ago").assertIsDisplayed()
        compose.onNodeWithText("Add note to this call").assertIsDisplayed()
    }

    // Recent calls, amended 2026-10-08 at the owner's choice (rules.md
    // Design 9): no icon leads a row. A phone call's first line says its kind
    // and length in words, "Outgoing · 12 min" / "Incoming · 12 min", and a
    // logged connection and an attempt keep "Logged" and "Attempted". The
    // icon is decorative and has no node, but its semantics box gave TalkBack
    // "You called" / "Avery called" where no text said it; with the box back
    // the description checks fail, and with the icon alone back the first
    // line no longer reads "Outgoing · 12 min".

    private val everyKind: ContactDetailUiState.Ready = previewState.copy(
        recentCalls = listOf(
            CallEntry(
                direction = CallDirection.Outgoing,
                relativeWhen = UiText.plural(R.plurals.time_ago_days, 3, 3),
                lengthLabel = formatDuration(12 * 60)
            ),
            CallEntry(
                direction = CallDirection.Incoming,
                relativeWhen = UiText.plural(R.plurals.time_ago_days, 5, 5),
                lengthLabel = formatDuration(12 * 60)
            ),
            // Both writers give a logged connection and an attempt direction
            // OUTGOING and no length (formatDuration(0) reads "0 sec").
            CallEntry(
                direction = CallDirection.Outgoing,
                relativeWhen = UiText.plural(R.plurals.time_ago_days, 7, 7),
                lengthLabel = formatDuration(0)
            ),
            CallEntry(
                direction = CallDirection.Outgoing,
                relativeWhen = UiText.plural(R.plurals.time_ago_days, 9, 9),
                lengthLabel = formatDuration(0)
            )
        ),
        recentCallEventIds = listOf(101L, 102L, 103L, 104L),
        recentCallIsManual = listOf(false, false, true, false),
        recentCallIsAttempt = listOf(false, false, false, true)
    )

    /** Scrolls each call row into view in turn and checks it reads [lines], first line then second. */
    private fun assertCallRowsRead(vararg lines: Pair<String, String>) {
        everyKind.recentCallEventIds.zip(lines).forEach { (id, line) ->
            scrollTo(id)
            compose.onNodeWithText(line.first, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(line.second, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test
    fun a_call_row_says_its_kind_in_words_with_no_icon_for_it() {
        compose.setContent { ContactDetailPreviewHost(everyKind) }
        assertCallRowsRead(
            "Outgoing · 12 min" to "3 days ago",
            "Incoming · 12 min" to "5 days ago",
            "Logged" to "7 days ago",
            "Attempted" to "9 days ago"
        )
        // A logged connection and an attempt have no length to show.
        compose.onAllNodesWithText("0 sec", substring = true, useUnmergedTree = true).assertCountEquals(0)
        // The direction is said once, in the visible text: no description
        // carries it, and the old TalkBack-only words are gone.
        listOf("You called", "Avery called", "Outgoing", "Incoming", "Logged", "Attempted").forEach { words ->
            compose.onAllNodes(hasContentDescription(words, substring = true), useUnmergedTree = true)
                .assertCountEquals(0)
        }
        compose.onAllNodesWithText("You called", substring = true, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("Avery called", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun under_the_curtain_a_call_row_reads_the_same() {
        // No name is in a call row, so the curtain has nothing to change in it.
        compose.setContent {
            CompositionLocalProvider(LocalPrivacyCurtain provides true) {
                ContactDetailPreviewHost(everyKind)
            }
        }
        assertCallRowsRead(
            "Outgoing · 12 min" to "3 days ago",
            "Incoming · 12 min" to "5 days ago",
            "Logged" to "7 days ago",
            "Attempted" to "9 days ago"
        )
    }

    @Test
    fun the_pane_is_titled_with_the_name_and_the_name_is_a_heading() {
        compose.setContent { ContactDetailPreviewHost(previewState) }
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, CURTAIN_FIXTURE_NAME),
            useUnmergedTree = true
        ).assertExists()
        compose.onNodeWithText(CURTAIN_FIXTURE_NAME, useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun a_person_who_is_gone_is_announced_by_the_message_heading() {
        compose.setContent { ContactDetailPreviewHost(ContactDetailUiState.NotFound) }
        compose.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.PaneTitle,
                "This person isn't in Orbit anymore"
            ),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun a_failed_read_is_announced_by_the_message_heading() {
        compose.setContent { ContactDetailPreviewHost(ContactDetailUiState.Error) }
        compose.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.PaneTitle,
                "Couldn't load this person"
            ),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun without_call_log_access_nothing_claims_never_called() {
        compose.setContent {
            ContactDetailPreviewHost(
                ContactDetailUiState.Ready(
                    contact = previewContact.copy(
                        lastCalledLabel = null,
                        totalCalls = 0,
                        measuredCalls = 0,
                        avgLengthLabel = null,
                        bestWindowLabel = null
                    ),
                    notes = emptyList(),
                    listsOn = emptyList(),
                    recentCalls = emptyList(),
                    longestGapLabel = null,
                    callLogDenied = true
                )
            )
        }
        scrollTo(ContactDetailItemKey.STATS)
        compose.onNodeWithText("Orbit can't see your phone calls").assertIsDisplayed()
        compose.onNodeWithText("Open settings").assertIsDisplayed()
        compose.onNodeWithText("Total calls").assertIsDisplayed()
        compose.onNodeWithText("Never called").assertDoesNotExist()
        compose.onNodeWithText("Not enough calls yet").assertDoesNotExist()
        scrollTo(ContactDetailItemKey.RECENT_CALLS)
        compose.onNodeWithText("Recent calls").assertIsDisplayed()
        compose.onNodeWithText("No calls yet.").assertDoesNotExist()
    }

    @Test
    fun average_length_waits_for_three_measured_calls_not_three_calls() {
        // One carrier call and two logged connections: three calls, one length.
        // The fixture's longest gap and Usually have values, so the one
        // "Not enough calls yet" is Average length's.
        compose.setContent {
            ContactDetailPreviewHost(
                previewState.copy(
                    contact = previewContact.copy(totalCalls = 3, measuredCalls = 1)
                )
            )
        }
        scrollTo(ContactDetailItemKey.STATS)
        compose.onNodeWithText("Average length").assertIsDisplayed()
        compose.onAllNodesWithText("Not enough calls yet").assertCountEquals(1)
    }

    @Test
    fun average_length_shows_once_three_calls_were_measured() {
        compose.setContent {
            ContactDetailPreviewHost(
                previewState.copy(
                    contact = previewContact.copy(totalCalls = 3, measuredCalls = 3)
                )
            )
        }
        scrollTo(ContactDetailItemKey.STATS)
        compose.onNodeWithText("Average length").assertIsDisplayed()
        compose.onAllNodesWithText("Not enough calls yet").assertCountEquals(0)
    }

    @Test
    fun an_ignored_person_says_so_under_the_number() {
        compose.setContent { ContactDetailPreviewHost(previewState.copy(isIgnored = true)) }
        compose.onNodeWithText("Ignored").assertIsDisplayed()
    }

    @Test
    fun an_archived_person_says_so_under_the_number() {
        compose.setContent { ContactDetailPreviewHost(previewState.copy(isArchived = true)) }
        compose.onNodeWithText("Archived").assertIsDisplayed()
    }

    // CONTACT-01, amended 2026-10-08: "On these lists" is one line of words,
    // every list by name, where it was a row of Stone chips (rules.md
    // Design 9). A chip drew its list's name as a text node of its own, so no
    // node reading exactly a list's name means no chip is left.

    @Test
    fun the_lists_are_named_in_one_line_under_the_heading_and_draw_no_chip() {
        compose.setContent {
            ContactDetailPreviewHost(
                previewState.copy(listsOn = listOf("Inner orbit", "Late night", "Family", "Work"))
            )
        }
        scrollTo(ContactDetailItemKey.LISTS)
        compose.onNodeWithText("On these lists").assertIsDisplayed()
        // All of them, no "and 1 more" on the person's own page, no "On".
        compose.onNodeWithText("Inner orbit, Late night, Family, Work").assertIsDisplayed()
        compose.onAllNodesWithText("Inner orbit", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("Work", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("and 1 more", substring = true).assertCountEquals(0)
    }

    @Test
    fun under_the_curtain_the_lists_line_is_a_count() {
        compose.setContent {
            CompositionLocalProvider(LocalPrivacyCurtain provides true) {
                ContactDetailPreviewHost(previewState.copy(listsOn = listOf("Inner orbit", "Late night")))
            }
        }
        scrollTo(ContactDetailItemKey.LISTS)
        compose.onNodeWithText("2 lists").assertIsDisplayed()
        compose.onAllNodesWithText("Inner orbit", substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
        // The chips' curtain word, once per list, is gone with them.
        compose.onAllNodesWithText("List", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun under_the_curtain_one_list_is_one_list() {
        compose.setContent {
            CompositionLocalProvider(LocalPrivacyCurtain provides true) {
                ContactDetailPreviewHost(previewState.copy(listsOn = listOf("Inner orbit")))
            }
        }
        scrollTo(ContactDetailItemKey.LISTS)
        compose.onNodeWithText("1 list").assertIsDisplayed()
    }

    @Test
    fun a_person_on_no_list_says_so() {
        compose.setContent { ContactDetailPreviewHost(previewState.copy(listsOn = emptyList())) }
        scrollTo(ContactDetailItemKey.LISTS)
        compose.onNodeWithText("Not on any list yet").assertIsDisplayed()
    }

    @Test
    fun an_orphaned_person_keeps_their_notes_readable_but_not_editable() {
        compose.setContent {
            ContactDetailPreviewHost(
                ContactDetailUiState.Orphaned(
                    contact = previewContact,
                    listsOn = previewState.listsOn,
                    recentCalls = previewState.recentCalls,
                    longestGapLabel = previewState.longestGapLabel,
                    notes = previewState.notes,
                    recentCallEventIds = previewState.recentCallEventIds
                )
            )
        }
        scrollTo(ContactDetailItemKey.NOTES)
        compose.onNodeWithText(previewState.notes.single().body).assertIsDisplayed()
        compose.onNodeWithText("Add a note").assertDoesNotExist()
        compose.onNodeWithContentDescription("More actions for this note").assertDoesNotExist()
    }

    // CONTACT-11: the lists line is the way to change them, one tap that
    // opens Add to lists; until 2026-12-30 a full-width button sat under it.
    @Test
    fun the_lists_line_opens_add_to_lists() {
        var opened = 0
        compose.setContent { ContactDetailPreviewHost(everyKind, onAddToLists = { opened++ }) }
        scrollTo(ContactDetailItemKey.LISTS)

        compose.onNodeWithText("Change").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }

    // CONTACT-11: with no list, the row's word is "Add to lists", and it opens them.
    @Test
    fun on_no_list_the_lists_line_offers_add_to_lists() {
        var opened = 0
        compose.setContent { ContactDetailPreviewHost(previewState.copy(listsOn = emptyList()), onAddToLists = { opened++ }) }
        scrollTo(ContactDetailItemKey.LISTS)

        compose.onNodeWithText("Add to lists").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }

    // CONTACT-11: orphaned, the lists line only states the lists (the banner
    // says editing waits for the re-link).
    @Test
    fun an_orphaned_persons_lists_line_opens_nothing() {
        compose.setContent {
            ContactDetailPreviewHost(
                ContactDetailUiState.Orphaned(
                    contact = previewContact,
                    listsOn = previewState.listsOn,
                    recentCalls = previewState.recentCalls,
                    longestGapLabel = previewState.longestGapLabel,
                    notes = previewState.notes,
                    recentCallEventIds = previewState.recentCallEventIds
                )
            )
        }
        scrollTo(ContactDetailItemKey.LISTS)

        compose.onNodeWithText(previewState.listsOn.joinToString(", ")).assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Change").assertDoesNotExist()
        compose.onNodeWithText("Add to lists").assertDoesNotExist()
    }

    // CONTACT-12: the five newest calls, then a row to the rest.
    @Test
    fun five_calls_then_a_row_to_all_of_them() {
        val (recentCalls, ids) = calls(12)
        var allCalls = 0
        compose.setContent {
            ContactDetailPreviewHost(
                previewState.copy(recentCalls = recentCalls, recentCallEventIds = ids),
                onViewAllCalls = { allCalls++ }
            )
        }
        scrollTo(ContactDetailItemKey.ALL_CALLS)

        compose.onNodeWithText("5 days ago").assertExists()
        compose.onNodeWithText("6 days ago").assertDoesNotExist()
        compose.onNodeWithText("All calls").performClick()
        assertEquals(1, allCalls)
    }
}
