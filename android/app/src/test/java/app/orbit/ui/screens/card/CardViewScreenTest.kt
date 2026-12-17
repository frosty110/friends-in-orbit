package app.orbit.ui.screens.card

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.orbit.R
import app.orbit.data.Contact
import app.orbit.ui.components.LocalPrivacyCurtain
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.util.UiText
import app.orbit.ui.util.formatDuration
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * What the rendered Card view owes the user, checked on the JVM against the
 * semantics tree (the ContactDetailCurtainTest / PreviewGalleryTest
 * convention): the face opens details and never dials (CARD-01), it shows
 * no eyebrow over the name and no answer chip (CARD-04), the list's name
 * is said once, by the app bar, and never on the face (CARD-06, rules.md
 * Design 9), in landscape on a phone the Call button is on screen without
 * scrolling (CARD-06), the Error deck offers Try again only when a retry can re-read
 * something (CARD-07), and every Error deck has a pane title for TalkBack to
 * announce. Drives the stateless [CardViewContent]; [CardViewScreen] takes a
 * Hilt ViewModel and cannot be composed here.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class CardViewScreenTest {

    @get:Rule val compose = createComposeRule()

    private val avery = Contact(
        id = "c-1",
        name = "Avery Quinn",
        phone = "+1 555 0100",
        lastCalledLabel = UiText.plural(R.plurals.time_ago_days, 11, 11),
        avgLengthLabel = formatDuration(14 * 60),
        pickupRateLabel = "",
        totalCalls = 12,
        listIds = listOf("1"),
        bestWindowLabel = null,
        heat = FloatArray(24),
        history = emptyList(),
        notes = emptyList(),
        patternNote = "",
    )

    private val ready = CardViewUiState.Ready(
        contactId = 1L,
        contact = avery,
        listContext = "Inner orbit",
        queueSize = 3,
        nowHour = 19,
    )

    private val paneTitle = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)

    private fun titled(title: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private fun setReady(
        onTapToCall: (Long, String) -> Unit = { _, _ -> },
        onOpenContact: (Long) -> Unit = {},
    ) = setState(ready, onTapToCall = onTapToCall, onOpenContact = onOpenContact)

    private fun setState(
        state: CardViewUiState,
        onTapToCall: (Long, String) -> Unit = { _, _ -> },
        onOpenContact: (Long) -> Unit = {},
        curtain: Boolean = false,
    ) {
        compose.setContent {
            OrbitTheme {
                CompositionLocalProvider(LocalPrivacyCurtain provides curtain) {
                    CardViewContent(
                        state = state,
                        listId = "1",
                        callLogDenied = false,
                        messages = MutableSharedFlow<CardMessage>().asSharedFlow(),
                        onBack = {},
                        onBrowse = { _, _ -> },
                        onEditList = {},
                        onAddContacts = {},
                        onTapToCall = onTapToCall,
                        onSwipeLeft = {},
                        onSwipeRight = {},
                        onUndo = {},
                        onRetry = {},
                        onOpenSettings = {},
                        onOpenContact = onOpenContact,
                    )
                }
            }
        }
    }

    @Test
    fun `CARD-01 - a tap on the card face opens details and never dials`() {
        val opened = mutableListOf<Long>()
        val dialed = mutableListOf<Long>()
        setReady(onTapToCall = { id, _ -> dialed += id }, onOpenContact = { opened += it })

        // The face is the clickable node whose merged text carries the name.
        compose.onNodeWithText("Avery Quinn").performClick()

        compose.runOnIdle {
            assertEquals(listOf(1L), opened, "the face opens the person's details")
            assertEquals(emptyList(), dialed, "the face never dials")
        }
    }

    @Test
    fun `CARD-01 - only the labelled Call button dials`() {
        val dialed = mutableListOf<Long>()
        setReady(onTapToCall = { id, _ -> dialed += id })

        compose.onNodeWithText("Call Avery").performClick()

        compose.runOnIdle { assertEquals(listOf(1L), dialed) }
    }

    // CARD-04 (owner, 2026-10-08): nothing over the name and no chip under
    // the pattern panel. Until then the face said "Up now" (or "Coming up"
    // for someone not yet up) over the name, and graded the current hour
    // under the strip: "Good time to call", "Sometimes answers now" or
    // "Rarely answers now". Each case below showed one of each.
    private val withPattern = avery.copy(
        bestWindowLabel = UiText.res(R.string.time_daypart_evenings),
        heat = FloatArray(24) { h -> if (h in 18..21) 1f else 0.1f },
    )

    private val removedWords = listOf(
        "Up now",
        "Coming up",
        "Good time to call",
        "Sometimes answers now",
        "Rarely answers now",
    )

    private fun assertNoEyebrowAndNoChip() {
        removedWords.forEach { compose.onAllNodesWithText(it, substring = true).assertCountEquals(0) }
        // The rest of the context block stays: its heading and when they
        // usually answer, over the strip.
        compose.onNodeWithText("Usually answers", substring = true).assertExists()
        compose.onNodeWithText("Evenings", substring = true).assertExists()
    }

    @Test
    fun `CARD-04 - someone up now has no eyebrow over the name and no answer chip`() {
        // 19:00 is in the strip's evening peak: the old chip said "Good time to call".
        setState(ready.copy(contact = withPattern, nowHour = 19, isAheadOfToday = false))
        assertNoEyebrowAndNoChip()
    }

    @Test
    fun `CARD-04 - someone not yet up has no eyebrow over the name and no answer chip`() {
        // 9:00 is outside the peak: the old chip said "Rarely answers now".
        setState(ready.copy(contact = withPattern, nowHour = 9, isAheadOfToday = true))
        assertNoEyebrowAndNoChip()
    }

    // CARD-06, amended 2026-10-08 (rules.md Design 9, no badges): until then
    // a Terracotta chip with the list's name sat at the top of the face,
    // under an app bar whose title already said it. The name is now said
    // once, by the app bar, which is also the pane title TalkBack announces.
    // Each test fails with the chip back: a second "Inner orbit" (or, under
    // the curtain, a second "List") is found on the face.
    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun `CARD-06 - the list's name is said once, by the app bar, and not on the card face`() {
        setReady()

        compose.onAllNodesWithText("Inner orbit", useUnmergedTree = true).assertCountEquals(1)
        compose.onNode(hasText("Inner orbit") and heading, useUnmergedTree = true).assertExists()
        compose.onNode(titled("Inner orbit"), useUnmergedTree = true).assertExists()
        // The face is still there, with the person on it.
        compose.onNodeWithText("Avery Quinn").assertIsDisplayed()
    }

    @Test
    fun `CARD-06 - under the curtain the list reads List once and its name never`() {
        setState(ready, curtain = true)

        compose.onAllNodesWithText("List", useUnmergedTree = true).assertCountEquals(1)
        compose.onNode(hasText("List") and heading, useUnmergedTree = true).assertExists()
        compose.onAllNodes(
            hasText("Inner orbit", substring = true) or hasContentDescription("Inner orbit", substring = true),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land")
    fun `CARD-06 - in landscape on a phone the face and the Call button are on screen`() {
        setReady()

        compose.onNodeWithText("Avery Quinn").assertIsDisplayed()
        compose.onNodeWithText("Call Avery").assertIsDisplayed()
    }

    // CARD-07: a failed read offers Try again (the accent) and Go home.
    @Test
    fun `CARD-07 - a failed read offers Try again and Go home`() {
        setState(CardViewUiState.Error(listName = "Inner orbit"))

        compose.onNodeWithText("Try again").assertIsDisplayed()
        compose.onNodeWithText("Go home").assertIsDisplayed()
    }

    // CARD-07: a list id that never parsed has nothing to re-read, so the deck
    // offers Go home alone. Until 2026-10-06 Try again was the accent here and
    // the tap did nothing (rules.md Code 3).
    @Test
    fun `CARD-07 - a list id that never parsed offers Go home and no Try again`() {
        setState(CardViewUiState.Error(canRetry = false))

        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onAllNodesWithText("Go home").assertCountEquals(1)
    }

    // The app bar names the pane while the list's name is known; with no name
    // (a malformed id, or the list itself could not be read) the Error deck is
    // announced by its own heading instead of not at all.
    @Test
    fun `an Error deck that knows its list is titled with the list's name`() {
        setState(CardViewUiState.Error(listName = "Inner orbit"))

        compose.onNode(titled("Inner orbit"), useUnmergedTree = true).assertExists()
        compose.onAllNodes(paneTitle, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `an Error deck with no list name is announced by its heading`() {
        setState(CardViewUiState.Error())

        compose.onNode(titled("Something's off here."), useUnmergedTree = true).assertExists()
        compose.onAllNodes(paneTitle, useUnmergedTree = true).assertCountEquals(1)
    }

    // CONTACT-02: one gate for the average on every screen. The card said
    // "6 min" for someone whose page said "Not enough calls yet".
    @Test
    fun `the card states no average below three measured calls`() {
        setState(ready.copy(contact = avery.copy(measuredCalls = 2)))

        compose.onAllNodesWithText("14 min", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Not enough calls yet", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the card states the average from three measured calls`() {
        setState(ready.copy(contact = avery.copy(measuredCalls = 3)))

        compose.onNodeWithText("14 min", useUnmergedTree = true).assertExists()
    }

    // CONTACT-02: Total calls is a count, "0" on the card as on the page.
    // The card said "Not enough calls yet" for someone never called.
    @Test
    fun `the card counts zero calls as 0, as the person's page does`() {
        setState(ready.copy(contact = avery.copy(totalCalls = 0, measuredCalls = 0)))

        compose.onNodeWithText("0", useUnmergedTree = true).assertExists()
        // The one "Not enough calls yet" left is the average's.
        compose.onAllNodesWithText("Not enough calls yet", useUnmergedTree = true).assertCountEquals(1)
    }
}
