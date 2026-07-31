package pl.cuyer.rusthub.domain.usecase.farming

import pl.cuyer.rusthub.data.farming.CrossbreedSolver
import pl.cuyer.rusthub.data.farming.SolverProgress
import pl.cuyer.rusthub.domain.model.farming.BreedingPlan
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.GeneTarget

class SolveBreedingPlanUseCase(
    private val solver: CrossbreedSolver,
) {
    suspend operator fun invoke(
        pool: List<CloneEntry>,
        target: GeneTarget,
        maxGenerations: Int = CrossbreedSolver.DEFAULT_MAX_GENERATIONS,
        onProgress: ((SolverProgress) -> Unit)? = null,
    ): BreedingPlan? = solver.solve(
        pool = pool,
        target = target,
        maxGenerations = maxGenerations,
        onProgress = onProgress,
    )
}
