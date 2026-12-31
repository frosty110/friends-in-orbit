package app.orbit.ui.screens.lists

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlin.test.assertEquals
import org.junit.Test

/** LIST-34: the corners each active row takes in Lists' one card. */
class ListRowShapeTest {

    private val card = RoundedCornerShape(16.dp)
    private val none = CornerSize(0)

    @Test
    fun a_lone_row_and_a_lifted_row_are_rounded_all_round() {
        assertEquals(card, listRowShape(0, 1, isDragging = false, card = card))
        assertEquals(card, listRowShape(1, 3, isDragging = true, card = card))
    }

    @Test
    fun the_first_rounds_the_top_the_last_the_bottom_the_rest_none() {
        assertEquals(card.copy(bottomStart = none, bottomEnd = none), listRowShape(0, 3, isDragging = false, card = card))
        assertEquals(card.copy(topStart = none, topEnd = none), listRowShape(2, 3, isDragging = false, card = card))
        assertEquals(RoundedCornerShape(0), listRowShape(1, 3, isDragging = false, card = card))
    }
}
