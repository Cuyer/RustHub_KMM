package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.WireColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BoardPaletteTest {

    @Test
    fun `a default wire carrying nothing keeps the mockup's grey`() {
        assertEquals(BoardPalette.Muted, BoardPalette.offWire(null))
        assertEquals(BoardPalette.Muted, BoardPalette.offWire(WireColor.GRAY))
    }

    @Test
    fun `a coloured wire carrying nothing still shows its colour`() {
        val coloured = WireColor.entries - WireColor.GRAY
        coloured.forEach { colour ->
            assertNotEquals(BoardPalette.Muted, BoardPalette.offWire(colour), "$colour")
        }
        assertEquals(coloured.size, coloured.map(BoardPalette::offWire).toSet().size)
    }

    @Test
    fun `a wire carrying nothing is dimmer than the same wire carrying power`() {
        WireColor.entries.forEach { colour ->
            assertNotEquals(BoardPalette.wire(colour), BoardPalette.offWire(colour), "$colour")
        }
    }
}
