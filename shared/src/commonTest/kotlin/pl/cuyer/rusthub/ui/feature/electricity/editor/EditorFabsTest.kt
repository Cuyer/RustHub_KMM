package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlin.test.Test
import kotlin.test.assertEquals

class EditorFabsTest {

    @Test
    fun `a hidden sheet lifts nothing`() = assertEquals(0f, fabLift(600f, null))

    @Test
    fun `an open sheet lifts the buttons to its top`() = assertEquals(250f, fabLift(600f, 350f))

    @Test
    fun `a sheet past the board's bottom lifts nothing`() =
        assertEquals(0f, fabLift(600f, 700f))

    @Test
    fun `a sheet over the whole board lifts the buttons to the board's top`() =
        assertEquals(600f, fabLift(600f, -20f))
}
