package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * Edit-mode readings: runs [ElectricityPlan] from its start time until one second after the
 * root sources start (2 game-seconds with the game's rules), settles it, and reports the
 * snapshot and the problems (doc §10.1). CPU-bound and free of I/O: the caller picks the
 * dispatcher. Like Farming's solver, it drives the data-layer engine directly.
 */
class ReadElectricityPlanUseCase {
    operator fun invoke(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
    ): PlanReadings {
        val simulation = Simulation.create(plan, catalog, rules)
        simulation.advanceSeconds(rules.param(RuleKeys.ROOT_START_DELAY_SECONDS) + 1.0)
        simulation.settle()
        return PlanReadings(simulation.snapshot(), ProblemFinder.find(simulation))
    }
}
