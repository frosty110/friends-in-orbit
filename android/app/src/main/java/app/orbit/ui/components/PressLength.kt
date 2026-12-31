package app.orbit.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * How long the press in progress on a row has been held; 0 between presses.
 *
 * A row that moves on press and hold (Lists, LIST-34; Browse, BROWSE-08) has
 * a `clickable` that fires on release however long the press was, so a hold
 * let go without moving was also a tap. The row reads [heldMs] in its click
 * and refuses one held as long as a long press.
 */
internal class PressLength {
    var heldMs: Long = 0L

    /**
     * How far the finger has gone from where it came down, at most, in px,
     * for the last press (kept after it ends, until the next one). Browse
     * reads it when a drag ends: a hold that went past touch slop was a
     * move, even if it never swapped a row.
     */
    var travelledPx: Float = 0f

    /** True once the last press ended with the finger lifted, not cancelled by the system. */
    var released: Boolean = false

    /**
     * The row's place on screen, set by `onGloballyPositioned`, so travel is
     * measured in the root's space: a lifted row follows the finger, and in
     * its own space the finger hardly moves.
     */
    var coordinates: LayoutCoordinates? = null
}

/** Records into [press] how long the press in progress is held (0 once it ends), how far it went and whether it was let go, without consuming anything. */
internal suspend fun PointerInputScope.trackPressLength(press: PressLength) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        press.heldMs = 0L
        press.travelledPx = 0f
        press.released = false
        fun rootOf(at: Offset): Offset =
            press.coordinates?.takeIf { it.isAttached }?.localToRoot(at) ?: at
        val downAt = rootOf(down.position)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull {
                it.id == down.id
            } ?: break
            press.heldMs = change.uptimeMillis - down.uptimeMillis
            press.travelledPx = maxOf(press.travelledPx, (rootOf(change.position) - downAt).getDistance())
            if (!change.pressed) {
                // A cancel (the screen turned off, the window lost focus)
                // comes as a lift already consumed; a real lift is still
                // unconsumed here in the Initial pass.
                press.released = !change.isConsumed
                break
            }
        }
        // The release's own Final pass, after the row's and the menu's
        // clickables have read it in Main: forget the press, so a click that
        // comes with no touch (TalkBack, a keyboard, Voice Access) is never
        // judged by an earlier hold.
        awaitPointerEvent(PointerEventPass.Final)
        press.heldMs = 0L
    }
}
