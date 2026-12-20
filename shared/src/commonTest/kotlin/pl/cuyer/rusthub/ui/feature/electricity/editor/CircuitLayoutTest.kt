package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitInsert
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuit
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuits
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every ready-made circuit reads clearly on the board (doc §10.12). */
class CircuitLayoutTest {

    private fun inserted(circuit: ElectricityCircuit): ElectricityPlan = CircuitInsert.insert(
        ElectricityPlan(id = "p", name = "p", createdAtMs = 0, updatedAtMs = 0),
        circuit,
        CatalogFixtures.all,
        ElectricityRules.Default,
    ).plan

    @Test
    fun `every wire of a ready circuit runs down the board`() {
        for (circuit in ElectricityCircuits.all) {
            val plan = inserted(circuit)
            for (wire in plan.wires) {
                val curve = wireCurve(plan, CatalogFixtures.all, wire)!!
                val drop = curve.end.y - curve.start.y
                val name = "${circuit.id}: ${wire.fromPort} → ${wire.toPort}"
                assertTrue(drop >= NODE_RADIUS, name)
            }
        }
    }

    @Test
    fun `ready circuit wires keep clear of the other parts`() {
        for (circuit in ElectricityCircuits.all) {
            val plan = inserted(circuit)
            for (wire in plan.wires) {
                val curve = wireCurve(plan, CatalogFixtures.all, wire)!!
                val others = plan.elements
                    .filter { it.id != wire.fromElementId && it.id != wire.toElementId }
                for (other in others) {
                    val centre = Offset(other.x, other.y)
                    val nearest = (0..100).minOf {
                        (curve.point(it / 100f) - centre).getDistance()
                    }
                    assertTrue(
                        nearest > NODE_RADIUS + 8f,
                        "${circuit.id}: ${wire.fromPort} → ${wire.toPort} crosses ${other.shortName}",
                    )
                }
            }
        }
    }

    @Test
    fun `ready circuit parts keep apart`() {
        for (circuit in ElectricityCircuits.all) {
            val parts = inserted(circuit).elements
            for ((i, a) in parts.withIndex()) for (b in parts.drop(i + 1)) {
                val gap = (Offset(a.x, a.y) - Offset(b.x, b.y)).getDistance()
                val name = "${circuit.id}: ${a.shortName} and ${b.shortName}"
                assertTrue(gap >= 4 * NODE_RADIUS, name)
            }
        }
    }
}
