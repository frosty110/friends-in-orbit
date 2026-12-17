package app.orbit.ui.screens.settings

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.orbit.ui.theme.OrbitTheme
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * SET-15: the one Settings row. A row with somewhere to go is one tap
 * target; a row that only states something (the version, the privacy
 * promise) takes no press; a busy row says so by refusing the tap, with its
 * words still there (SET-05).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class SettingsNavRowTest {

    @get:Rule val compose = createComposeRule()

    private fun setRow(onClick: (() -> Unit)?, enabled: Boolean = true, subtitle: String? = "2 people") {
        compose.setContent {
            OrbitTheme {
                SettingsNavRow(
                    title = "Ignored",
                    subtitle = subtitle,
                    onClick = onClick,
                    enabled = enabled,
                )
            }
        }
    }

    @Test
    fun a_row_that_opens_something_is_one_tap_with_its_title_and_line() {
        var taps = 0
        setRow(onClick = { taps++ })
        compose.onNode(hasClickAction()).assertIsEnabled().performClick()
        compose.onNodeWithText("Ignored").assertExists()
        compose.onNodeWithText("2 people").assertExists()
        assertEquals(1, taps)
    }

    @Test
    fun a_row_that_only_states_something_takes_no_press() {
        setRow(onClick = null)
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
        compose.onNodeWithText("Ignored").assertExists()
    }

    @Test
    fun a_busy_row_refuses_the_tap_and_keeps_its_words() {
        var taps = 0
        setRow(onClick = { taps++ }, enabled = false)
        compose.onNode(hasClickAction()).assertIsNotEnabled()
        compose.onNodeWithText("Ignored").assertExists()
        compose.onNodeWithText("2 people").assertExists()
        assertEquals(0, taps)
    }

    @Test
    fun a_row_with_a_title_alone_is_still_48dp_tall() {
        setRow(onClick = {}, subtitle = null)
        compose.onNode(hasClickAction()).assertHeightIsAtLeast(48.dp)
    }
}
