package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.SolarPanel
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/**
 * Edit-mode readings: runs [ElectricityPlan] from its start time until one second after the
 * root sources start (2 game-seconds with the game's rules), settles it, and reports the
 * snapshot and the problems (doc §10.1). A plan with a solar panel runs until one second
 * after the panel first reads the sun (10 game-seconds), or it would always read dark.
 * CPU-bound and free of I/O: the caller picks the dispatcher. Like Farming's solver, it
 * drives the data-layer engine directly.
 */
class ReadElectricityPlanUseCase {
    operator fun invoke(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
        storage: StorageCatalog = StorageCatalog.Empty,
    ): PlanReadings {
        val simulation = Simulation.create(plan, catalog, rules, storage = storage)
        simulation.advanceSeconds(runSeconds(plan, simulation, rules))
        simulation.settle()
        return PlanReadings(simulation.snapshot(), ProblemFinder.find(simulation))
    }

    private fun runSeconds(
        plan: ElectricityPlan,
        simulation: Simulation,
        rules: ElectricityRules,
    ): Double {
        val rootsStarted = rules.param(RuleKeys.ROOT_START_DELAY_SECONDS) + 1.0
        val hasSolar = plan.elements.any { simulation.entity(it.id) is SolarPanel }
        if (!hasSolar) return rootsStarted
        return max(rootsStarted, rules.param(RuleKeys.SOLAR_FIRST_SUN_UPDATE_SECONDS) + 1.0)
    }
}
