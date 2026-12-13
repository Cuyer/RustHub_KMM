package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * [gate] fed by a Test Generator through a branch set to 30: Branch Out (30) into Input A when
 * [a], Power Out (70) into Input B when [b]. Returns what a consumer on the output gets and
 * whether the gate is lit, as "70 on".
 */
internal fun gateOutput(gate: ElectricityComponent, a: Boolean, b: Boolean): String {
    val plan = PlanBuilder().apply {
        add(electricGeneratorSmall, "s")
        add(electricalBranch, "b", ElementSettings(branchAmount = 30))
        add(gate, "g")
        add(genericConsumer, "c")
        wire("s", "Power Output 1", "b", "Power In")
        if (a) wire("b", "Branch Out", "g", "Input A")
        if (b) wire("b", "Power Out", "g", "Input B")
        wire("g", "Power Out", "c", "Power In")
    }.build()
    val sim = simOf(plan)
    sim.advanceSeconds(3.0)
    val elements = sim.snapshot().elements
    val lit = if (elements.getValue("g").on) "on" else "off"
    return "${elements.getValue("c").input} $lit"
}

/** [gateOutput] for A and B off, A only, B only, both. */
internal fun gateTable(gate: ElectricityComponent): List<String> =
    listOf(false to false, true to false, false to true, true to true)
        .map { (a, b) -> gateOutput(gate, a, b) }

/** A gate consumes nothing and reports no power events. */
internal fun assertPassive(gate: ElectricityComponent) {
    val entity = simOf(PlanBuilder().apply { add(gate, "g") }.build()).entity("g")!!

    assertEquals(0, entity.consumptionAmount())
    assertFalse(entity.logsPower)
}
