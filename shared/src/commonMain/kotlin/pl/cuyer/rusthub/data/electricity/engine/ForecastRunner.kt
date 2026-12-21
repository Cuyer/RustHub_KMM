package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.LimitForecast
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.OUT_OF_FUEL
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.OVEN_FULL
import pl.cuyer.rusthub.domain.model.electricity.OvenOut
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.LIMIT_REACHED
import pl.cuyer.rusthub.domain.model.electricity.StorageForecast

/**
 * Looks one day-night cycle ahead (docs/electricity-planner.md §4.4): runs a copy of the live
 * simulation on, with no further actions and the weather as it is. The live run is never
 * touched, and a forecast costs one cycle however long the live run has gone.
 */
object ForecastRunner {

    /** The forecast from [live], which stays untouched; see [forecastOn] for [checkpoint]. */
    fun forecast(live: Simulation, checkpoint: () -> Unit = {}): ForecastResult =
        forecastOn(live.copy(), checkpoint)

    /**
     * The forecast from [sim], which it runs on: for a copy no one else holds. [checkpoint] is
     * called about once a game minute; a forecast stops when it throws.
     */
    internal fun forecastOn(sim: Simulation, checkpoint: () -> Unit): ForecastResult {
        val now = sim.gameSeconds
        val levelsNow = sim.entities.mapNotNull { entity ->
            entity.levelPercent()?.let { entity.id to it }
        }
        sim.advanceSeconds(sim.clock.cycleSeconds, checkpoint)
        val samples = sim.takeSamples()
        val events = sim.takeEvents()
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
                wentOut = mine.firstOrNull { it.type == OUT_OF_FUEL || it.type == OVEN_FULL }
                    ?.let { OvenOut(it.gameSeconds, full = it.type == OVEN_FULL) },
            )
        }
        // The first time each filter's Max stops moves to each destination.
        val limits = events.filter { it.type == LIMIT_REACHED }
            .distinctBy { Triple(it.elementId, it.relatedId, it.filterIndex) }
            .mapNotNull { event ->
                val conveyor = event.elementId ?: return@mapNotNull null
                val destination = event.relatedId ?: return@mapNotNull null
                val filter = event.filterIndex ?: return@mapNotNull null
                LimitForecast(conveyor, destination, filter, event.gameSeconds)
            }
        return ForecastResult(samples, storages, limits)
    }
}
