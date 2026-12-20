package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/**
 * Starts simulation mode's live run of [ElectricityPlan] (doc §10.9). Building the run is
 * CPU-bound and free of I/O: the caller picks the dispatcher.
 */
class StartElectricitySimulationUseCase {
    operator fun invoke(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
        storage: StorageCatalog = StorageCatalog.Empty,
    ): ElectricitySimulationSession = ElectricitySimulationSession(plan, catalog, rules, storage)
}
