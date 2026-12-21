package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.INPUT
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.OUTPUT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardMarksTest {

    private fun reading(powered: Boolean, input: Int, on: Boolean = false) = ElementReading(
        input = input,
        output = 0,
        needed = 1,
        powered = powered,
        on = on,
        levelPercent = null,
        stored = null,
    )

    @Test
    fun `an industrial port is a hexagon role`() {
        assertEquals(
            PortRole.INDUSTRIAL,
            portRole(IoPort("Industrial In", INPUT, IoKind.INDUSTRIAL)),
        )
        assertEquals(
            PortRole.INDUSTRIAL,
            portRole(IoPort("Industrial Out", OUTPUT, IoKind.INDUSTRIAL)),
        )
    }

    @Test
    fun `a socket that commands its part is a trigger`() {
        assertEquals(PortRole.TRIGGER, portRole(IoPort("Switch On", INPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.TRIGGER, portRole(IoPort("Frame 3", INPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.TRIGGER, portRole(IoPort("Toggle", INPUT, IoKind.ELECTRIC)))
    }

    @Test
    fun `a socket that reports its part's state is a status`() {
        assertEquals(PortRole.STATUS, portRole(IoPort("Fully Charged", OUTPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.STATUS, portRole(IoPort("Has Target", OUTPUT, IoKind.ELECTRIC)))
    }

    @Test
    fun `a role name on the other side is power`() {
        assertEquals(PortRole.POWER, portRole(IoPort("Switch On", OUTPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.POWER, portRole(IoPort("Fully Charged", INPUT, IoKind.ELECTRIC)))
    }

    @Test
    fun `power sockets and unknown names are power`() {
        assertEquals(PortRole.POWER, portRole(IoPort("Power In", INPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.POWER, portRole(IoPort("Passthrough", OUTPUT, IoKind.ELECTRIC)))
        assertEquals(PortRole.POWER, portRole(IoPort("Input B", INPUT, IoKind.ELECTRIC)))
    }

    @Test
    fun `a fluid socket is water whatever its name`() {
        assertEquals(PortRole.WATER, portRole(IoPort("Toggle", INPUT, IoKind.FLUID)))
        assertEquals(PortRole.WATER, portRole(IoPort("Water In", INPUT, IoKind.FLUID)))
    }

    private val switch = PlacedElement("s", "electric.switch", 0f, 0f)

    @Test
    fun `a switch's light follows the reading`() {
        assertEquals(true, switchLight(switch, reading(powered = false, input = 0, on = true)))
        assertEquals(false, switchLight(switch, reading(powered = true, input = 10, on = false)))
    }

    @Test
    fun `before a reading the switch light shows the start setting`() {
        val on = switch.copy(settings = ElementSettings(switchedOn = true))

        assertEquals(true, switchLight(on, null))
        assertEquals(false, switchLight(switch, null))
    }

    @Test
    fun `the small generator has a switch light, a consumer none`() {
        val generator = PlacedElement("g", "electric.fuelgenerator.small", 0f, 0f)
        val lamp = PlacedElement("l", "ceilinglight", 0f, 0f)

        assertEquals(true, switchLight(generator, reading(powered = true, input = 0, on = true)))
        assertNull(switchLight(lamp, reading(powered = true, input = 2, on = true)))
    }

    @Test
    fun `a lamp with power glows warm and steady`() {
        assertEquals(
            LampGlow(GlowTint.WARM, blinks = false),
            lampGlow("ceilinglight", reading(powered = true, input = 2)),
        )
    }

    @Test
    fun `a lamp without power, or before a reading, does not glow`() {
        assertNull(lampGlow("ceilinglight", reading(powered = false, input = 1)))
        assertNull(lampGlow("ceilinglight", reading(powered = true, input = 0)))
        assertNull(lampGlow("ceilinglight", null))
    }

    @Test
    fun `coloured lamps glow in their colour and warning lamps blink`() {
        val lit = reading(powered = true, input = 1)

        assertEquals(LampGlow(GlowTint.RED, false), lampGlow("industrial.wall.light.red", lit))
        assertEquals(LampGlow(GlowTint.AMBER, true), lampGlow("electric.flasherlight", lit))
        assertEquals(LampGlow(GlowTint.RED, true), lampGlow("electric.sirenlight", lit))
        assertEquals(LampGlow(GlowTint.COOL, false), lampGlow("electric.fluorescentlight", lit))
    }

    @Test
    fun `a chandelier with power glows warm`() {
        assertEquals(
            LampGlow(GlowTint.WARM, blinks = false),
            lampGlow("electric.chandelier", reading(powered = true, input = 4)),
        )
    }

    @Test
    fun `a glow shows while any of it reaches the view, the node out of it`() {
        val view = Rect(0f, 0f, 400f, 800f)
        // 40 units below the view: the node is culled, its glow (54 units round) still shows.
        val below = Offset(200f, 840f)

        assertFalse(isVisible(PlacedElement("l", "ceilinglight", below.x, below.y), view))
        assertTrue(isGlowVisible(below, view))
        assertFalse(isGlowVisible(Offset(200f, 860f), view))
    }

    @Test
    fun `a powered part that is not a lamp does not glow`() {
        assertNull(lampGlow("electric.igniter", reading(powered = true, input = 2)))
        assertNull(lampGlow("electric.teslacoil", reading(powered = true, input = 25)))
    }

    @Test
    fun `a sprinkler sprays while the engine has it on`() {
        assertTrue(isSpraying("electric.sprinkler", reading(powered = true, input = 2, on = true)))
        assertFalse(isSpraying("electric.sprinkler", reading(powered = false, input = 1)))
        assertFalse(isSpraying("electric.sprinkler", null))
        assertFalse(isSpraying("ceilinglight", reading(powered = true, input = 2, on = true)))
    }

    @Test
    fun `spray drops leave the rim, reach no further than the spray and stay above the label`() {
        val nearest = NODE_RADIUS + BoardPalette.SPRAY_GAP
        val furthest = nearest + BoardPalette.SPRAY_REACH
        for (phase in 0 until BoardPalette.FLOW_PHASES) {
            for (drop in sprayFrames[phase]) {
                val distance = drop.offset.getDistance()
                assertTrue(distance >= nearest - 0.01f, "phase $phase: $drop")
                assertTrue(distance <= furthest + 0.01f, "phase $phase: $drop")
                assertTrue(drop.offset.y < NODE_RADIUS, "phase $phase: $drop")
            }
        }
    }

    @Test
    fun `a drop moves out and fades through a flow period`() {
        val drop = sprayFrames.map { it.first() }
        for (phase in 1 until BoardPalette.FLOW_PHASES) {
            val distance = drop[phase].offset.getDistance()
            assertTrue(distance > drop[phase - 1].offset.getDistance(), "phase $phase")
            assertTrue(drop[phase].alpha < drop[phase - 1].alpha, "phase $phase")
        }
    }
}
