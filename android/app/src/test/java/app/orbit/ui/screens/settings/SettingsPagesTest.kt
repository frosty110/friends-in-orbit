package app.orbit.ui.screens.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.orbit.R
import app.orbit.calllog.CallLogPermissionState
import app.orbit.data.PickerThresholds
import app.orbit.ui.screens.settings.update.UpdateActions
import app.orbit.ui.theme.OrbitTheme
import app.orbit.update.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * SET-17 and SET-18, read from the semantics tree under Robolectric.
 *
 * - SET-17: a permission that is fine is a statement (no press); one that is
 *   not is one tap on the whole row, which fires the right action.
 * - SET-18: the index opens pages, says when a permission needs the user, and
 *   Back from Groups returns to Contacts and calls. Groups saves as you go:
 *   once the wheels rest, or when the page is left sooner.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsPagesTest {

    // An activity rule, so the gesture Back can go through its dispatcher.
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun string(id: Int): String = context.getString(id)

    private fun setSettings(
        state: SettingsUiState.Ready = SettingsUiState.Ready.INITIAL,
        initialPage: SettingsPage? = null,
        onRequestContacts: () -> Unit = {},
        onCommitThresholds: (PickerThresholds) -> Unit = {},
        onBack: () -> Unit = {},
        updateState: UpdateState? = null,
        updateActions: UpdateActions = UpdateActions()
    ) {
        compose.setContent {
            OrbitTheme {
                SettingsContent(
                    state = state,
                    onBack = onBack,
                    onOpenIgnored = {},
                    onOpenCallHistory = {},
                    onOpenAndroidSettings = {},
                    onRequestContactsPermission = onRequestContacts,
                    onRequestCallLogPermission = {},
                    onRequestNotificationsPermission = {},
                    onManualResync = {},
                    onManualContactsResync = {},
                    onImportDaysChanged = {},
                    onCommitThresholds = onCommitThresholds,
                    onExport = {},
                    onImport = {},
                    onResetConfirmed = {},
                    onSourceCode = {},
                    onSelectTheme = {},
                    onSelectDarkMode = {},
                    onAccentHue = {},
                    updateState = updateState,
                    updateActions = updateActions,
                    initialPage = initialPage
                )
            }
        }
    }

    private val allAllowed = SettingsUiState.Ready.INITIAL.copy(
        callLogPermissionState = CallLogPermissionState.Granted,
        contactsPermissionState = PermissionStatus.Granted,
        notificationsPermissionState = PermissionStatus.Granted
    )

    @Test
    fun an_allowed_permission_takes_no_tap_and_a_missing_one_is_one_tap_on_its_row() {
        var asked = 0
        setSettings(
            state = allAllowed.copy(contactsPermissionState = PermissionStatus.Denied),
            initialPage = SettingsPage.Permissions,
            onRequestContacts = { asked++ }
        )

        compose.onNodeWithText(string(R.string.settings_perm_call_log)).assertHasNoClickAction()
        compose.onNode(hasClickAction() and hasText(string(R.string.settings_perm_contacts)))
            .assertHasClickAction()
            .performClick()
        assertEquals(1, asked)
    }

    @Test
    fun the_index_says_when_a_permission_needs_you_and_opens_that_page() {
        setSettings(state = allAllowed.copy(notificationsPermissionState = PermissionStatus.PermanentlyDenied))

        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_index_attention, 1, 1))
            .performClick()
        compose.onNodeWithText(string(R.string.settings_perm_notifications)).assertHasClickAction()
    }

    @Test
    fun with_everything_allowed_the_index_has_no_notice() {
        setSettings(state = allAllowed)

        compose.onNodeWithText(string(R.string.settings_index_permissions_all)).assertExists()
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_index_attention, 1, 1))
            .assertDoesNotExist()
    }

    @Test
    fun the_index_carries_the_update_button_only_in_a_build_that_can_update() {
        var updates = 0
        var state by mutableStateOf<UpdateState?>(null)
        compose.setContent {
            OrbitTheme {
                SettingsContent(
                    state = allAllowed,
                    onBack = {},
                    onOpenIgnored = {},
                    onOpenCallHistory = {},
                    onOpenAndroidSettings = {},
                    onRequestContactsPermission = {},
                    onRequestCallLogPermission = {},
                    onRequestNotificationsPermission = {},
                    onManualResync = {},
                    onManualContactsResync = {},
                    onImportDaysChanged = {},
                    onCommitThresholds = {},
                    onExport = {},
                    onImport = {},
                    onResetConfirmed = {},
                    onSourceCode = {},
                    onSelectTheme = {},
                    onSelectDarkMode = {},
                    onAccentHue = {},
                    updateState = state,
                    updateActions = UpdateActions(onUpdate = { updates++ })
                )
            }
        }
        val label = string(R.string.settings_update_action)
        compose.onNodeWithText(label).assertDoesNotExist()

        state = UpdateState.Idle
        compose.onNodeWithText(label).performScrollTo().performClick()
        assertEquals(1, updates)
    }

    @Test
    fun a_build_signed_with_another_key_says_so_and_opens_the_download_page() {
        var opened = 0
        setSettings(
            state = allAllowed,
            updateState = UpdateState.DifferentKey(33),
            updateActions = UpdateActions(onOpenReleases = { opened++ })
        )

        compose.onNodeWithText(context.getString(R.string.settings_update_different_key, 33)).assertExists()
        compose.onNodeWithText(string(R.string.settings_update_action_releases)).performScrollTo().performClick()
        assertEquals(1, opened)
    }

    @Test
    fun back_from_groups_returns_to_contacts_and_calls_then_the_index() {
        var left = false
        setSettings(state = allAllowed, onBack = { left = true })

        compose.onNodeWithText(string(R.string.settings_section_contacts_calls)).performClick()
        compose.onNodeWithText(string(R.string.settings_thresholds_title)).performScrollTo().performClick()
        compose.onNodeWithText(string(R.string.settings_thresholds_body)).assertExists()

        val back = string(R.string.components_action_back)
        compose.onNode(hasClickAction() and androidx.compose.ui.test.hasContentDescription(back)).performClick()
        compose.onNodeWithText(string(R.string.settings_import_range)).assertExists()
        compose.onNode(hasClickAction() and androidx.compose.ui.test.hasContentDescription(back)).performClick()
        compose.onNodeWithText(string(R.string.settings_index_data_sub)).assertExists()
        assertTrue("Back left Settings before reaching the index", !left)
    }

    @Test
    fun a_settled_wheel_is_saved() {
        val commits = mutableListOf<PickerThresholds>()
        setSettings(
            state = allAllowed,
            initialPage = SettingsPage.Groups,
            onCommitThresholds = { commits += it }
        )

        // TalkBack's adjust: the wheel moves there and settles, which commits.
        compose.onNode(hasContentDescription(string(R.string.settings_thresholds_rarely_name)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(60f) }
        // Frames for the wheel's scroll to its target, after which it commits.
        compose.mainClock.advanceTimeBy(1_000)

        assertEquals(listOf(PickerThresholds.DEFAULT.copy(rarelyBottomPct = 60)), commits)
    }

    @Test
    fun back_to_the_usual_groups_is_saved_and_then_rests_disabled() {
        val commits = mutableListOf<PickerThresholds>()
        setSettings(
            state = allAllowed.copy(pickerThresholds = PickerThresholds(30, 40, 60, 120)),
            initialPage = SettingsPage.Groups,
            onCommitThresholds = { commits += it }
        )

        compose.onNodeWithText(string(R.string.settings_thresholds_restore)).performScrollTo().performClick()
        assertEquals(listOf(PickerThresholds.DEFAULT), commits)
        compose.onNodeWithText(string(R.string.settings_thresholds_restore)).assertIsNotEnabled()
    }

    @Test
    fun the_contacts_and_calls_page_shows_the_notice_when_call_log_is_missing() {
        setSettings(
            state = allAllowed.copy(callLogPermissionState = CallLogPermissionState.Denied),
            initialPage = SettingsPage.ContactsAndCalls
        )

        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_index_attention, 1, 1))
            .performClick()
        compose.onNode(hasClickAction() and hasText(string(R.string.settings_perm_call_log))).assertExists()
    }

    @Test
    fun overlapping_groups_are_not_saved_and_say_so() {
        val commits = mutableListOf<PickerThresholds>()
        var shown by mutableStateOf(true)
        compose.setContent {
            OrbitTheme {
                if (shown) {
                    androidx.compose.foundation.layout.Column {
                        GroupsPage(saved = PickerThresholds.DEFAULT, onCommit = { commits += it })
                    }
                }
            }
        }

        // Rarely called to 90%: with Commonly called at 20% the two overlap.
        compose.onNode(hasContentDescription(string(R.string.settings_thresholds_rarely_name)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(90f) }
        compose.mainClock.advanceTimeBy(1_000)

        compose.onNodeWithText(string(R.string.settings_thresholds_overlap)).assertExists()
        assertEquals("written while overlapping", emptyList<PickerThresholds>(), commits)
        compose.runOnUiThread {
            shown = false
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        compose.waitForIdle()
        assertEquals("written on leaving while overlapping", emptyList<PickerThresholds>(), commits)
    }

    @Test
    fun the_gesture_back_walks_up_a_page_before_leaving() {
        var left = 0
        setSettings(state = allAllowed, initialPage = SettingsPage.Groups, onBack = { left++ })
        val back = { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() } }

        back()
        compose.onNodeWithText(string(R.string.settings_import_range)).assertExists()
        back()
        compose.onNodeWithText(string(R.string.settings_index_data_sub)).assertExists()
        assertEquals("left Settings before the index", 0, left)
    }

    @Test
    fun during_a_reset_the_gesture_back_stays_on_the_page() {
        // What the gesture reaches when nothing in Settings takes it: in the
        // app, SettingsScreen's reset guard; here, a stand-in that records it.
        var fellThrough = 0
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.addCallback(
                object : androidx.activity.OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        fellThrough++
                    }
                }
            )
        }
        setSettings(state = allAllowed.copy(isResetting = true), initialPage = SettingsPage.Data)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(string(R.string.settings_reset_in_progress)).assertExists()
        // SettingsContent let it pass to the screen's guard rather than
        // walking up a page mid-reset.
        assertEquals(1, fellThrough)
    }

    @Test
    fun a_wheel_still_turning_when_the_page_is_left_saves_what_it_shows() {
        val commits = mutableListOf<Int>()
        var shown by mutableStateOf(true)
        compose.setContent {
            OrbitTheme {
                if (shown) {
                    ThresholdWheelRow(
                        label = { "$it" },
                        name = "Wheel",
                        helper = "",
                        value = 30,
                        range = 1..3650,
                        onCommit = { commits += it }
                    )
                }
            }
        }
        compose.mainClock.autoAdvance = false

        compose.onNode(hasContentDescription("Wheel")).performTouchInput { swipeLeft() }
        compose.mainClock.advanceTimeBy(48)
        compose.runOnUiThread {
            shown = false
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeBy(32)

        assertEquals(1, commits.size)
        assertTrue("saved the opening value, not the one shown", commits.single() > 30)
    }

    @Test
    fun a_rotation_keeps_an_unsaved_overlapping_edit() {
        val restorer = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        val commits = mutableListOf<PickerThresholds>()
        restorer.setContent {
            OrbitTheme { GroupsPage(saved = PickerThresholds.DEFAULT, onCommit = { commits += it }) }
        }
        compose.onNode(hasContentDescription(string(R.string.settings_thresholds_rarely_name)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(90f) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText(string(R.string.settings_thresholds_overlap)).assertExists()

        restorer.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(string(R.string.settings_thresholds_overlap)).assertExists()
        assertTrue("nothing saved while they overlap", commits.isEmpty())
    }

    @Test
    fun a_write_that_lands_during_a_rotation_replaces_the_draft() {
        val restorer = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        // A plain value, read again only when the page is recreated: the store
        // moved on after the state was saved and before the page came back, as
        // when a wheel still turning saves as the page leaves for a rotation.
        var saved = PickerThresholds.DEFAULT
        val commits = mutableListOf<PickerThresholds>()
        restorer.setContent {
            OrbitTheme { GroupsPage(saved = saved, onCommit = { commits += it }) }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.settings_thresholds_commonly, 20)).assertExists()
        saved = PickerThresholds.DEFAULT.copy(commonlyTopPct = 33)
        restorer.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.settings_thresholds_commonly, 33)).assertExists()
        assertTrue("nothing written back", commits.isEmpty())
    }

    // The reset must be the last word however late in the coast it lands.
    // Pressed at every frame of a coast in turn. (The page's generation check,
    // for a wheel that settles in the very frame before the recomposition that
    // drops it, is a defence this test cannot provoke: under Robolectric the
    // drop always comes first. It stays because the order is not promised.)
    @Test
    fun back_to_the_usual_groups_stops_a_wheel_still_turning() {
        var round by mutableStateOf(0)
        val commits = mutableListOf<PickerThresholds>()
        compose.setContent {
            OrbitTheme {
                androidx.compose.runtime.key(round) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        GroupsPage(saved = PickerThresholds(30, 40, 60, 120), onCommit = { commits += it })
                    }
                }
            }
        }
        compose.mainClock.autoAdvance = false
        for (frames in 1..40) {
            commits.clear()
            compose.onNode(hasContentDescription(string(R.string.settings_thresholds_recently_added_name)))
                .performTouchInput { swipeLeft() }
            compose.mainClock.advanceTimeBy(16L * frames)
            compose.onNodeWithText(string(R.string.settings_thresholds_restore)).performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(3_000)
            assertEquals("pressed $frames frames into the coast", PickerThresholds.DEFAULT, commits.lastOrNull())
            compose.runOnUiThread {
                round++
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeBy(100)
        }
    }
}
