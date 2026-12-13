package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import kotlin.math.round

/** What element [id] receives. */
fun Simulation.inputOf(id: String): Int = snapshot().elements.getValue(id).input

/** Advances [seconds], then returns what element [id] receives. */
fun Simulation.inputAfter(seconds: Double, id: String): Int {
    advanceSeconds(seconds)
    return inputOf(id)
}

/** [elementId]'s events as type and game time, to a tenth of a second. */
fun Simulation.eventsOf(elementId: String): List<Pair<SimulationEventType, Double>> =
    events.filter { it.elementId == elementId }.map { it.type to round(it.gameSeconds * 10) / 10 }
