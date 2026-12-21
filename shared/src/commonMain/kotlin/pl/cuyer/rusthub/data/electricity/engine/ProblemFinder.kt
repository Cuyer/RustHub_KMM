package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalCombiner
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalDFlipFlop
import pl.cuyer.rusthub.data.electricity.engine.entity.XORSwitch
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialConveyor

/**
 * What the planner marks on the board (docs/electricity-planner.md §3.11): the plan's build
 * problems, then each element's in plan order. A child's problems are its parent's (§3.10).
 */
object ProblemFinder {

    fun find(simulation: Simulation): List<PlanProblem> {
        val parents = simulation.entities
            .flatMap { parent -> parent.children.map { it to parent } }
            .toMap()
        return simulation.buildProblems + simulation.entities.flatMap { element ->
            (listOf(element) + element.children)
                .flatMap { problemsOf(it, parents) }
                .distinct()
                .map { PlanProblem(it, elementId = element.id) }
        }
    }

    private fun problemsOf(
        entity: IoEntity,
        parents: Map<IoEntity, IoEntity>,
    ): List<PlanProblemType> = buildList {
        val main = entity.mainPowerInput()
        // A container moves items without power (doc §11.2); an electric furnace needs its own.
        val consumer = entity.isConsumer &&
            (entity !is IndustrialStorageAdaptor || entity.needsPower)
        if (consumer && main != null && main.connectedTo == null) {
            add(PlanProblemType.INPUT_UNCONNECTED)
        }
        // Some power arrives, too little: one that gets none is off, maybe on purpose.
        val starved = !entity.hasPower && entity.currentEnergy > 0
        if (consumer && main?.connectedTo != null && starved) {
            add(PlanProblemType.UNDERPOWERED)
        }
        if (entity is ElectricalCombiner && entity.hasNonRootSource()) {
            add(PlanProblemType.NON_ROOT_SOURCE)
        }
        if (entity.needsWater && !reachedByWater(entity, parents)) {
            add(PlanProblemType.NO_FLUID_SOURCE)
        }
        if (isNotWorking(entity)) add(PlanProblemType.NOT_WORKING)
        if (entity is IndustrialConveyor) {
            if (!entity.hasSource()) add(PlanProblemType.CONVEYOR_NO_SOURCE)
            if (!entity.hasDestination()) add(PlanProblemType.CONVEYOR_NO_DESTINATION)
        }
    }

    /**
     * Whether [entity] holds water or has a water source upstream through its water inputs.
     * A child's parent is upstream of it.
     */
    private fun reachedByWater(entity: IoEntity, parents: Map<IoEntity, IoEntity>): Boolean {
        val seen = mutableSetOf<IoEntity>()
        val pending = ArrayDeque(listOf(entity))
        while (pending.isNotEmpty()) {
            val next = pending.removeFirst()
            if (!seen.add(next)) continue
            if (next.isWaterSource) return true
            next.inputs.filter { it.kind == IoKind.FLUID }.mapNotNullTo(pending) { it.connectedTo }
            parents[next]?.let { pending += it }
        }
        return false
    }

    /** A wire into a root input from an entity that is not a root (§7.8). */
    private fun ElectricalCombiner.hasNonRootSource(): Boolean =
        inputs.indices.any { inputs[it].connectedTo != null && !fedByRoot(it) }

    /** The states doc §7 lists as not working. */
    private fun isNotWorking(entity: IoEntity): Boolean = when (entity) {
        is ElectricalCombiner -> entity.loopDetected
        is XORSwitch -> entity.loopDetected
        is ElectricalDFlipFlop -> entity.shortCircuit
        else -> false
    }
}
