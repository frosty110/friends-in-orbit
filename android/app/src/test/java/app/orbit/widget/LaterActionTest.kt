package app.orbit.widget

import app.orbit.R
import app.orbit.domain.usecase.WidgetLaterUseCase.Result
import app.orbit.domain.usecase.WidgetLaterUseCase.UndoResult
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

/**
 * WIDGET-17, WIDGET-18: what a tap on the widget's Later or Undo says. Who moves is
 * WidgetLaterUseCaseTest's; that the tap reaches [LaterAction] and the widget
 * redraws is a device check, as Glance does not run under these tests.
 */
class LaterActionTest {

    /** Someone else's face is the answer; a toast on top would be noise. */
    @Test
    fun aTapThatChangesThePerson_saysNothing() {
        assertNull(laterMessage(Result.MOVED))
        assertNull(laterMessage(Result.STALE))
    }

    /** The same face would look like a tap that did nothing (rules.md Code 3). */
    @Test
    fun aTapThatLeavesThePerson_saysWhy() {
        assertEquals(R.string.widget_later_still_leads, laterMessage(Result.STILL_LEADS))
        assertEquals(R.string.card_later_failed_unnamed, laterMessage(Result.FAILED))
    }

    /** WIDGET-18: the person coming back is the answer; only an Undo that did nothing speaks. */
    @Test
    fun undo_speaksOnlyWhenItDidNothing() {
        assertNull(undoMessage(UndoResult.UNDONE))
        assertNull(undoMessage(UndoResult.ALREADY_UNDONE))
        assertEquals(R.string.widget_undo_too_late, undoMessage(UndoResult.TOO_LATE))
    }
}
