package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.paintabletargetReactive
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.targetReactive
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.29. */
class ReactiveTargetTest {

    /** Target "t" into consumer "c", levers on Reset and Lower, a Test Generator if [powered]. */
    private fun target(
        component: ElectricityComponent = targetReactive,
        powered: Boolean = true,
    ): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(component, "t")
            add(TestLever.component, "reset")
            add(TestLever.component, "lower")
            add(genericConsumer, "c")
            if (powered) wire("s", "Power Output 1", "t", "Power In")
            wire("reset", "Power Out", "t", "Reset")
            wire("lower", "Power Out", "t", "Lower")
            wire("t", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a knocked down target passes power until it stands up six seconds later`() {
        val sim = target()
        val upright = sim.inputOf("c")

        sim.act(PlayerAction.Press("t"))
        val down = sim.inputAfter(5.9, "c")
        val up = sim.inputAfter(0.2, "c")

        assertEquals(0, upright)
        assertEquals(99, down)
        assertEquals(0, up)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 8.0), sim.eventsOf("t"))
    }

    @Test
    fun `an unpowered knocked down target sends 1 rW for half a second`() {
        val sim = target(powered = false)

        sim.act(PlayerAction.Press("t"))

        assertEquals(1, sim.inputAfter(0.4, "c"))
        assertEquals(0, sim.inputAfter(0.2, "c"))
    }

    @Test
    fun `lower and reset inputs move a target`() {
        val sim = target()

        sim.pulse("lower")
        val lowered = sim.inputOf("c")
        sim.pulse("reset")

        assertEquals(99, lowered)
        assertEquals(0, sim.inputOf("c"))
        assertEquals(emptyList(), sim.eventsOf("t"))
    }

    @Test
    fun `a paintable target is a reactive target`() {
        val sim = target(component = paintabletargetReactive)

        sim.act(PlayerAction.Press("t"))

        assertEquals(99, sim.inputAfter(1.0, "c"))
    }
}
