package app.orbit.ui.screens.browse

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.orbit.R
import app.orbit.data.Contact
import app.orbit.ui.components.LocalPrivacyCurtain
import app.orbit.ui.screens.picker.SnackbarEvent
import app.orbit.ui.util.UiText
import app.orbit.ui.util.formatSpan
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/**
 * What Browse's sequence owes a reader, from the semantics tree on the JVM
 * (the BrowseErrorShellTest convention), through the gallery's host:
 * BROWSE-07's when labels and groups, BROWSE-08's press and hold (a hold let
 * go where it is opens the quick actions, never the person; no handle since
 * 2026-12-31) and TalkBack's "Move up" / "Move down" with what each one asks
 * for, none of it on paused or ignored rows or while selecting, a drag from
 * the row and a failed drop put back, a newer
 * drop's snackbar replacing the one on screen with an Undo bound to its own
 * drop (MOVE-07), and BROWSE-09's "On your card", scrolled into view. Since
 * 2026-10-08 (rules.md Design 9) also what is no longer there: no word beside
 * a paused or ignored name, no due dot, and no "On your card" chip.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class, qualifiers = "w411dp-h891dp")
class BrowseSequenceContentTest {

    @get:Rule val compose = createComposeRule()

    private fun person(id: Long, name: String) = Contact(
        id = "c-$id",
        name = name,
        phone = "+1 555 0100",
        lastCalledLabel = null,
        avgLengthLabel = null,
        pickupRateLabel = "",
        totalCalls = 0,
        listIds = emptyList(),
        bestWindowLabel = null,
        heat = FloatArray(24) { 0f },
        history = emptyList(),
        notes = emptyList(),
        patternNote = ""
    )

    private val sequence = BrowseUiState.Ready(
        contacts = listOf(
            person(1, "Avery Quinn"),
            person(2, "Sam Patel"),
            person(3, "Jordan Lee"),
            person(4, "Priya Anand"),
            person(5, "Kai Moreno")
        ),
        searchQuery = "",
        activeFilters = emptySet(),
        callLogPermissionDenied = false,
        rowStatus = mapOf("c-4" to BrowseRowStatus.Paused, "c-5" to BrowseRowStatus.Ignored),
        queuePositions = mapOf("c-1" to 1, "c-2" to 2, "c-3" to 3),
        whenLabels = mapOf(
            "c-1" to UiText.res(R.string.browse_when_up_now),
            "c-2" to UiText.res(R.string.browse_when_tomorrow),
            "c-3" to UiText.res(R.string.browse_when_in_span, formatSpan(14))
        ),
        untilLabels = mapOf("c-4" to UiText.res(R.string.browse_row_until_unpause))
    )

    private val reorders = mutableListOf<Triple<Long, Long?, String>>()
    private val opened = mutableListOf<String>()

    private fun show(
        state: BrowseUiState.Ready,
        curtain: Boolean = false,
        snackbarEvents: SharedFlow<SnackbarEvent> = MutableSharedFlow(),
        onUndo: (Long) -> Unit = {}
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalPrivacyCurtain provides curtain) {
                BrowsePreviewHost(
                    state,
                    onReorder = { id, after, name -> reorders += Triple(id, after, name) },
                    snackbarEvents = snackbarEvents,
                    onUndo = onUndo,
                    onOpenContact = { opened += it }
                )
            }
        }
    }

    private fun frames(n: Int) = repeat(n) { compose.mainClock.advanceTimeByFrame() }

    /** The TalkBack actions on the row TalkBack focuses for [name], in order. */
    private fun actionsOn(name: String): List<String> =
        compose.onNodeWithText(name).fetchSemanticsNode()
            .config.getOrElseNullable(SemanticsActions.CustomActions) { null }
            .orEmpty().map { it.label }

    private fun perform(name: String, label: String) {
        compose.onNodeWithText(name).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].single { it.label == label }.action()
        compose.waitForIdle()
    }

    @Test
    fun the_sequence_reads_when_and_the_groups_follow_it() {
        show(sequence)

        compose.onNodeWithText("Next up").assertIsDisplayed()
        compose.onNodeWithText("Up now · Never called").assertIsDisplayed()
        compose.onNodeWithText("Tomorrow · Never called").assertIsDisplayed()
        compose.onNodeWithText("In 2 weeks · Never called").assertIsDisplayed()
        compose.onNodeWithText(
            "Press and hold someone to move them or open quick actions. A call, Later or Sooner moves people again."
        )
            .assertIsDisplayed()
        // The headings, and only the headings: since 2026-10-08 no word sits
        // beside a paused or ignored name (rules.md Design 9). The heading
        // says which group a row is in, and a paused row's second line says
        // until when.
        compose.onNode(hasText("Paused") and isHeading()).assertIsDisplayed()
        compose.onAllNodesWithText("Paused", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("Until you unpause · Never called").assertIsDisplayed()
        compose.onNode(hasText("Ignored") and isHeading()).assertIsDisplayed()
        compose.onAllNodesWithText("Ignored", useUnmergedTree = true).assertCountEquals(1)
        // And no dot: "Up now" on the second line says who is ready.
        compose.onAllNodesWithContentDescription("Worth a call now", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun no_row_draws_a_handle_and_paused_and_ignored_rows_have_no_moves() {
        show(sequence)

        compose.onAllNodes(hasContentDescription("Reorder", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
        assertEquals(listOf("Call Priya"), actionsOn("Priya Anand"))
        assertEquals(listOf("Call Kai"), actionsOn("Kai Moreno"))
    }

    // BROWSE-08 with BROWSE-04: press and hold lifts a row; let go where it
    // is, and it is the quick actions a long press always opened, never a tap
    // that opens the person (a hold on Lists did that, LIST-34).
    @Test
    fun a_hold_let_go_where_it_is_opens_the_quick_actions_not_the_person() {
        show(sequence)

        compose.onNodeWithText("Sam Patel").performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText("Select").assertIsDisplayed()
        assertEquals(emptyList(), opened)
        assertEquals(emptyList(), reorders, "a hold is not a move")
    }

    // A hold that moved is a drag, even if it swapped no one: dragged a
    // little and brought back, or the first row pushed up where nothing is.
    @Test
    fun a_hold_that_moved_but_swapped_no_one_opens_nothing() {
        show(sequence)

        compose.onNodeWithText("Sam Patel").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(4) { moveBy(Offset(0f, height / 10f)) }
            repeat(4) { moveBy(Offset(0f, -height / 10f)) }
            up()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Avery Quinn").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(6) { moveBy(Offset(0f, -height / 6f)) }
            up()
        }
        compose.waitForIdle()

        compose.onNodeWithText("Select").assertDoesNotExist()
        assertEquals(emptyList(), opened)
        assertEquals(emptyList(), reorders)
    }

    // The drag covers the dial button too: a hold on it lifts the row and
    // opens the quick actions, and must not also call.
    @Test
    fun a_hold_on_the_dial_button_does_not_call() {
        show(sequence)

        compose.onNodeWithContentDescription("Call Sam", useUnmergedTree = true).performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText("Select").assertIsDisplayed()
        assertEquals(0, ShadowToast.shownToastCount(), "no dialer resolves here, so a call shows its toast")
        assertEquals(null, shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity)
    }

    // A hold the system cancels (the screen turning off) was never let go:
    // no quick actions open behind the user's back.
    @Test
    fun a_cancelled_hold_opens_nothing() {
        show(sequence)

        compose.onNodeWithText("Sam Patel").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            cancel()
        }
        compose.waitForIdle()

        compose.onNodeWithText("Select").assertDoesNotExist()
        assertEquals(emptyList(), opened)
    }

    // PRIV-03: under the curtain no row carries a name, in text or to TalkBack.
    @Test
    fun under_the_curtain_no_row_is_named() {
        show(sequence, curtain = true)

        compose.onAllNodes(hasText("Avery", substring = true), useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(hasContentDescription("Avery", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun a_tap_still_opens_the_person_and_talkbacks_long_press_the_quick_actions() {
        show(sequence)

        compose.onNodeWithText("Sam Patel").performClick()
        assertEquals(listOf("c-2"), opened)

        compose.onNodeWithText("Jordan Lee").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        compose.onNodeWithText("Select").assertIsDisplayed()
    }

    @Test
    fun a_paused_rows_long_press_still_opens_its_quick_actions() {
        show(sequence)

        compose.onNodeWithText("Priya Anand").performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText("Unpause").assertIsDisplayed()
        assertEquals(emptyList(), opened)
    }

    @Test
    fun talkback_moves_a_row_up_or_down_where_there_is_somewhere_to_go() {
        show(sequence)

        // After "Call", which they must not replace: set on the row's outer
        // node, the moves dropped "Call {name}" from the merged row.
        assertEquals(listOf("Call Avery", "Move down"), actionsOn("Avery Quinn"))
        assertEquals(listOf("Call Sam", "Move up", "Move down"), actionsOn("Sam Patel"))
        assertEquals(listOf("Call Jordan", "Move up"), actionsOn("Jordan Lee"))

        // Up from second: first, so it follows no one. Up from third: after
        // the first. Down from first: after the second.
        perform("Sam Patel", "Move up")
        perform("Jordan Lee", "Move up")
        perform("Avery Quinn", "Move down")
        assertEquals(
            listOf(
                Triple(2L, null, "Sam Patel"),
                Triple(3L, 1L, "Jordan Lee"),
                Triple(1L, 2L, "Avery Quinn")
            ),
            reorders
        )
    }

    @Test
    fun a_drag_to_the_top_asks_for_it_and_a_failed_drop_puts_the_row_back() {
        val answers = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 1)
        show(sequence, snackbarEvents = answers)
        fun top(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.top

        // Press and hold Jordan (third), then move in small steps past Avery.
        compose.onNodeWithText("Jordan Lee").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(30) { moveBy(Offset(0f, -height / 6f)) }
            up()
        }
        compose.waitForIdle()

        assertEquals(listOf(Triple(3L, null as Long?, "Jordan Lee")), reorders, "to the top: follows no one")
        // This host's state never changes, as when a failed write shows and
        // withdraws the ViewModel's overlay inside one frame: the dropped
        // order holds until the drop is answered...
        assertTrue(top("Jordan Lee") < top("Avery Quinn"))
        // ...and the answer, "Couldn't save your change", puts the row back.
        answers.tryEmit(SnackbarEvent(UiText.res(R.string.components_snackbar_save_failed)))
        compose.waitForIdle()
        assertTrue(top("Avery Quinn") < top("Jordan Lee"))
    }

    @Test
    fun a_newer_drop_replaces_the_snackbar_on_screen_and_its_undo_hands_back_its_own_token() {
        // Regression (browse-1): a plain collect kept "Moved Jordan earlier"
        // up for its whole duration with "Moved Avery later" queued behind
        // it, while the ViewModel held only Avery's inverse, so the Undo on
        // screen ran Avery's. The newest snackbar now replaces the one on
        // screen, and its Undo hands back its own drop's token.
        val answers = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 2)
        val undone = mutableListOf<Long>()
        show(sequence, snackbarEvents = answers, onUndo = { undone += it })
        compose.waitForIdle()
        // Hold the clock, so a snackbar is still up when read.
        compose.mainClock.autoAdvance = false

        answers.tryEmit(
            SnackbarEvent.undoable(UiText.res(R.string.browse_snackbar_moved_earlier, "Jordan"))
                .copy(actionPayload = 1L)
        )
        frames(30)
        compose.onNodeWithText("Moved Jordan earlier").assertExists()

        answers.tryEmit(
            SnackbarEvent.undoable(UiText.res(R.string.browse_snackbar_moved_later, "Avery"))
                .copy(actionPayload = 2L)
        )
        frames(30)
        compose.onNodeWithText("Moved Jordan earlier").assertDoesNotExist()
        compose.onNodeWithText("Moved Avery later").assertExists()

        compose.onNodeWithText("Undo").performClick()
        frames(30)
        assertEquals(listOf(2L), undone, "the Undo on screen is the newer drop's, once")
        compose.onNodeWithText("Moved Avery later").assertDoesNotExist()
    }

    @Test
    fun while_selecting_no_row_moves() {
        show(sequence.copy(isMultiSelect = true))

        assertEquals(
            emptyList(),
            actionsOn("Sam Patel"),
            "a selecting row is a checkbox, with no dial and no moves"
        )
        compose.onNodeWithText(
            "Press and hold someone to move them or open quick actions. A call, Later or Sooner moves people again."
        )
            .assertDoesNotExist()
    }

    /**
     * Thirty people; the card shows the twenty-fifth (the deck moved between
     * the card's read and this one), far below the first screen. Its when
     * word is "On your card", as the ViewModel hands it (BROWSE-09).
     */
    private fun cardPersonFar(callLogDenied: Boolean = false): BrowseUiState.Ready {
        val people = (1L..30L).map { person(it, "Person $it") }
        val tomorrow = UiText.res(R.string.browse_when_tomorrow)
        return sequence.copy(
            contacts = people,
            callLogPermissionDenied = callLogDenied,
            rowStatus = emptyMap(),
            queuePositions = people.withIndex().associate { (i, c) -> c.id to i + 1 },
            whenLabels = people.associate { it.id to tomorrow } +
                ("c-25" to UiText.res(R.string.browse_row_on_your_card)),
            untilLabels = emptyMap(),
            onYourCardId = "c-25"
        )
    }

    @Test
    fun the_cards_person_says_on_your_card_on_its_second_line_and_is_scrolled_into_view() {
        show(cardPersonFar())

        compose.onNodeWithText("Person 25").assertIsDisplayed()
        // Words on the row's second line, in place of when, and in the row's
        // merged node, so TalkBack reads them with the name.
        compose.onNodeWithText("On your card · Never called").assertIsDisplayed()
        compose.onNode(hasText("Person 25") and hasText("On your card · Never called")).assertIsDisplayed()
        // No separate "On your card" node: the Stone chip over the name went
        // on 2026-10-08 (rules.md Design 9).
        compose.onAllNodesWithText("On your card", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun with_call_times_hidden_the_cards_person_says_on_your_card_alone() {
        show(cardPersonFar(callLogDenied = true))

        compose.onNode(hasText("Person 25") and hasText("On your card")).assertIsDisplayed()
        compose.onAllNodesWithText("On your card · Never called", useUnmergedTree = true).assertCountEquals(0)
    }
}
