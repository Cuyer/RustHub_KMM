package pl.cuyer.rusthub.ui.designsystem

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSnackbarTest {

    @Test
    fun `a message that fits on one line keeps its action beside it`() {
        assertFalse(snackbarStacksAction(messageWidth = 200, actionWidth = 80, rowWidth = 300))
    }

    @Test
    fun `a message that fills the line to the last pixel still keeps its action beside it`() {
        assertFalse(snackbarStacksAction(messageWidth = 220, actionWidth = 80, rowWidth = 300))
    }

    @Test
    fun `a message too long for one line beside its action puts the action under it`() {
        assertTrue(snackbarStacksAction(messageWidth = 221, actionWidth = 80, rowWidth = 300))
    }

    @Test
    fun `a longer action label moves the same message above it`() {
        assertFalse(snackbarStacksAction(messageWidth = 200, actionWidth = 100, rowWidth = 300))
        assertTrue(snackbarStacksAction(messageWidth = 200, actionWidth = 140, rowWidth = 300))
    }
}
