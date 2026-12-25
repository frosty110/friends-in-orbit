package app.orbit.ui.screens.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [thresholdsContradictionLine] boundary. The "commonly called"
 * top band and "rarely called" bottom band overlap exactly when their sum
 * exceeds 100; at 100 they tile the called set with nothing left over, which
 * is consistent (no contact lands in both).
 *
 * The helper line is a string resource; it is resolved under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class PickerThresholdsValidationTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun consistent_bands_return_null() {
        assertNull(thresholdsContradictionLine(commonlyTopPct = 20, rarelyBottomPct = 20))
        assertNull(thresholdsContradictionLine(commonlyTopPct = 50, rarelyBottomPct = 50))
        assertNull(thresholdsContradictionLine(commonlyTopPct = 5, rarelyBottomPct = 90))
    }

    @Test
    fun sum_of_exactly_100_is_consistent() {
        assertNull(thresholdsContradictionLine(commonlyTopPct = 40, rarelyBottomPct = 60))
    }

    @Test
    fun overlapping_bands_return_the_helper_line() {
        val line = thresholdsContradictionLine(commonlyTopPct = 50, rarelyBottomPct = 51)
        assertNotNull(line)
        assertEquals("These two groups overlap: together they can't be more than 100%. Nothing is saved until they fit.", context.getString(line))
    }

    @Test
    fun max_stepper_values_overlap() {
        // Stepper maxima are 50 (top) and 90 (bottom) — reachable contradiction.
        assertNotNull(thresholdsContradictionLine(commonlyTopPct = 50, rarelyBottomPct = 90))
    }
}
