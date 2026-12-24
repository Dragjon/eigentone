package io.github.dragjon.eigentone.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeFocusTest {
    @Test fun theHighlightMovesWithTheSwipe() {
        assertEquals(listOf(0f, 1f, 0f), (0..2).map { focusAt(it, 1f) })
        assertEquals(listOf(0f, 0.75f, 0.25f), (0..2).map { focusAt(it, 1.25f) })
        assertEquals(0f, focusAt(-1, 0f))
    }

    @Test fun withoutASwipeTheChoiceShowsAtOnce() {
        val focus = SwipeFocus()
        assertEquals(1f, focus.of(3, 3))
        assertEquals(0f, focus.of(4, 3))
        assertEquals(0f, focus.of(4, null))
    }
}
