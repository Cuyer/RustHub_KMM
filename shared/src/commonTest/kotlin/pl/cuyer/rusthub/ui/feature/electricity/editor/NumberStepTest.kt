package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlin.test.Test
import kotlin.test.assertEquals

class NumberStepTest {

    @Test
    fun `a step starts from the typed number, not the saved one`() {
        assertEquals(31, stepNumber(text = "30", value = 10, range = 1..100, step = 1))
    }

    @Test
    fun `a typed number out of range is clamped before the step`() {
        assertEquals(99, stepNumber(text = "500", value = 10, range = 1..100, step = -1))
    }

    @Test
    fun `a blank field steps from the saved number`() {
        assertEquals(11, stepNumber(text = "", value = 10, range = 1..100, step = 1))
    }

    @Test
    fun `a step stops at the end of the range`() {
        assertEquals(100, stepNumber(text = "100", value = 10, range = 1..100, step = 1))
        assertEquals(1, stepNumber(text = "1", value = 10, range = 1..100, step = -1))
    }
}
