package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.LiquidContainer
import pl.cuyer.rusthub.data.electricity.engine.entity.WaterPurifier
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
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

/** What element [id] stores: water in ml, charge in rW·s. */
fun Simulation.stored(id: String): Int? = snapshot().elements.getValue(id).stored

/** What element [id] makes (+) or uses (−) in water, in ml per game-second. */
fun Simulation.waterRate(id: String): Double = snapshot().elements.getValue(id).waterPerSecond

/** How full element [id] is, in percent. */
fun Simulation.levelOf(id: String): Int? = snapshot().elements.getValue(id).levelPercent

fun Simulation.container(id: String): LiquidContainer = entity(id) as LiquidContainer

/** The fresh water in the store of purifier [id], in ml. */
fun Simulation.freshIn(id: String): Int = (entity(id) as WaterPurifier).purifiedWaterStorage.amount

/** Settings for a container that starts at [percent] of [water]. */
fun level(percent: Int, water: WaterSource? = null) =
    ElementSettings(startLevelPercent = percent, waterSource = water)
