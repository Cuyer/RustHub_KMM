package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import pl.cuyer.rusthub.domain.model.electricity.WireColor
import pl.cuyer.rusthub.ui.theme.ContrastCase
import pl.cuyer.rusthub.ui.theme.GRAPHIC_FLOOR
import pl.cuyer.rusthub.ui.theme.TEXT_FLOOR
import pl.cuyer.rusthub.ui.theme.assertContrast
import pl.cuyer.rusthub.ui.theme.contrast
import pl.cuyer.rusthub.ui.theme.darkScheme
import pl.cuyer.rusthub.ui.theme.lightScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BoardColorsTest {

    private val light = BoardColors(lightScheme)
    private val dark = BoardColors(darkScheme)

    private fun assertOnBothBoards(cases: BoardColors.() -> List<ContrastCase>) {
        assertContrast(
            listOf("light" to light, "dark" to dark).flatMap { (theme, board) ->
                board.cases().map { it.copy(name = "$theme ${it.name}") }
            },
        )
    }

    /**
     * What sets a cased or rimmed shape off its ground: the nearer of its own colour and its
     * edge, so a yellow wire may lean on its casing.
     */
    private fun edge(color: Color, rim: Color, ground: Color): Color =
        listOf(color, rim).maxBy { contrast(it, ground) }

    @Test
    fun `the board lies on the app's own surface in either theme`() {
        assertEquals(lightScheme.surface, light.ground)
        assertEquals(darkScheme.surface, dark.ground)
    }

    @Test
    fun `every text on the board reads`() {
        assertOnBothBoards {
            val dimmed = label.copy(alpha = BoardPalette.DIMMED_TEXT_ALPHA).compositeOver(ground)
            listOf(
                ContrastCase("label", label, ground, TEXT_FLOOR),
                ContrastCase("label of a part without power", dimmed, ground, TEXT_FLOOR),
                ContrastCase("power pill", pillText, pillFill, TEXT_FLOOR),
                ContrastCase("pill of an off wire", muted, pillFill, TEXT_FLOOR),
                ContrastCase("pill of a broken wire", error, pillFill, TEXT_FLOOR),
                ContrastCase("water pill", waterPillText, waterPillFill, TEXT_FLOOR),
                ContrastCase("problem badge", onError, error, TEXT_FLOOR),
            )
        }
    }

    @Test
    fun `every mark drawn on the ground shows`() {
        assertOnBothBoards {
            listOf(
                ContrastCase("unknown part", muted, nodeFill, GRAPHIC_FLOOR),
                ContrastCase("problem ring", error, ground, GRAPHIC_FLOOR),
                ContrastCase("selection", accent, ground, GRAPHIC_FLOOR),
                ContrastCase("charge on its track", charge, ringTrack, GRAPHIC_FLOOR),
                ContrastCase("water on its track", waterPillText, ringTrack, GRAPHIC_FLOOR),
                ContrastCase("spray", spray, ground, GRAPHIC_FLOOR),
                ContrastCase("the chart's water", waterLine, ground, GRAPHIC_FLOOR),
                ContrastCase("the chart's battery", pillText, ground, GRAPHIC_FLOOR),
                ContrastCase("the chart's now", muted, ground, GRAPHIC_FLOOR),
            )
        }
    }

    @Test
    fun `wires and pipes of every colour show on the ground and keep their colour`() {
        assertOnBothBoards {
            val cores = WireColor.entries.map { "$it wire" to BoardPalette.wire(it) } +
                ("pipe" to BoardPalette.Pipe) +
                ("industrial pipe" to BoardPalette.IndustrialPipe)
            cores.flatMap { (name, core) ->
                listOf(
                    ContrastCase(name, edge(core, casing, ground), ground, GRAPHIC_FLOOR),
                    ContrastCase("$name in its casing", core, casing, COLOUR_FLOOR),
                )
            } + ContrastCase("a wire being drawn", accent, casing, COLOUR_FLOOR)
        }
    }

    @Test
    fun `ports and switches show on the ground and on their node`() {
        assertOnBothBoards {
            listOf(
                "power port" to BoardPalette.PowerPort,
                "water port" to BoardPalette.WaterPort,
                "signal port" to BoardPalette.SignalPort,
                "industrial port" to BoardPalette.IndustrialPort,
                "switch that is on" to switchOn,
            ).flatMap { (name, color) ->
                listOf("ground" to ground, "node" to nodeFill).map { (place, under) ->
                    ContrastCase(
                        name = "$name on the $place",
                        color = edge(color, portRim, under),
                        ground = under,
                        floor = GRAPHIC_FLOOR,
                    )
                }
            } + ContrastCase(
                name = "a switch's on beside its off",
                color = switchOn,
                ground = BoardPalette.SwitchOff,
                floor = COLOUR_FLOOR,
            )
        }
    }

    @Test
    fun `a lit lamp and a selected wire tint the ground`() {
        assertOnBothBoards {
            val glows = GlowTint.entries.map { tint ->
                "$tint lamp past its node" to glow(tint).copy(alpha = glowEdgeAlpha)
            }
            (glows + ("band under a selected wire" to wireSelection)).map { (name, tint) ->
                ContrastCase(name, tint.compositeOver(ground), ground, TINT_FLOOR)
            }
        }
    }

    @Test
    fun `a wire carrying nothing shows on the ground`() {
        assertOnBothBoards {
            WireColor.entries.map {
                ContrastCase("$it wire that is off", offWire(it), ground, GRAPHIC_FLOOR)
            }
        }
    }

    @Test
    fun `a default wire carrying nothing is grey`() {
        listOf(light, dark).forEach { board ->
            assertEquals(board.muted, board.offWire(null))
            assertEquals(board.muted, board.offWire(WireColor.GRAY))
        }
    }

    @Test
    fun `a coloured wire carrying nothing still shows its colour`() {
        val coloured = WireColor.entries - WireColor.GRAY
        listOf(light, dark).forEach { board ->
            coloured.forEach { colour ->
                assertNotEquals(board.muted, board.offWire(colour), "$colour")
            }
            assertEquals(coloured.size, coloured.map(board::offWire).toSet().size)
        }
    }

    @Test
    fun `a wire carrying nothing is dimmer than the same wire carrying power`() {
        listOf(light, dark).forEach { board ->
            WireColor.entries.forEach { colour ->
                assertNotEquals(BoardPalette.wire(colour), board.offWire(colour), "$colour")
            }
        }
    }

    private companion object {
        /** Enough to tell a colour inside an edge that already has its contrast. */
        const val COLOUR_FLOOR = 2f

        /** A soft light, not a shape: enough to see that it is there. */
        const val TINT_FLOOR = 1.3f
    }
}
