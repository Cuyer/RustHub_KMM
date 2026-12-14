package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.StorageForecast
import pl.cuyer.rusthub.domain.model.electricity.TimedAction

/**
 * Looks one day-night cycle ahead (docs/electricity-planner.md §4.4): replays a run's actions
 * into a fresh simulation up to now, then runs on with no further actions and the weather as it
 * is. The live simulation is never touched.
 */
class ForecastRunner(
    private val rules: ElectricityRules,
    private val catalog: Map<String, ElectricityComponent>,
) {

    fun forecast(
        plan: ElectricityPlan,
        actions: List<TimedAction>,
        nowFrame: Long,
    ): ForecastResult {
        val sim = Simulation.create(plan, catalog, rules)
        sim.replay(actions.filter { it.frame <= nowFrame }, nowFrame)
        val now = sim.gameSeconds
        val samplesSoFar = sim.samples.size
        val eventsSoFar = sim.events.size
        val levelsNow = sim.entities.mapNotNull { entity ->
            entity.levelPercent()?.let { entity.id to it }
        }
        sim.advanceSeconds(sim.clock.cycleSeconds)
        val samples = sim.samples.drop(samplesSoFar)
        val events = sim.events.drop(eventsSoFar)
        val storages = levelsNow.map { (id, level) ->
            val mine = events.filter { it.elementId == id }
            val empties = mine.filter { it.type == EMPTY }.map { it.gameSeconds }
            val levels = samples.mapNotNull { sample ->
                sample.levels[id]?.let { sample.gameSeconds to it }
            }
            // The lowest level from now on, at the first time it is reached.
            val lowest = (listOf(now to level) + levels + empties.map { it to 0 })
                .minWith(compareBy({ it.second }, { it.first }))
            StorageForecast(
                elementId = id,
                minPercent = lowest.second,
                minAtSeconds = lowest.first,
                emptyAtSeconds = empties.firstOrNull(),
                fullAtSeconds = mine.firstOrNull { it.type == FULL }?.gameSeconds,
            )
        }
        return ForecastResult(samples, storages)
    }
}
