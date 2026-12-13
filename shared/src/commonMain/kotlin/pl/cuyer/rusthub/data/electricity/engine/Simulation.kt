package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationSnapshot
import pl.cuyer.rusthub.domain.model.electricity.WireReading
import kotlin.random.Random

/**
 * One run of a plan, frame by frame, the way a server runs it (docs/electricity-planner.md
 * §3). Single-threaded; a forecast builds its own.
 */
class Simulation private constructor(
    val plan: ElectricityPlan,
    override val rules: ElectricityRules,
) : IoHost {

    private val fps = rules.param(RuleKeys.FRAMES_PER_SECOND)
    private val byId = mutableMapOf<String, IoEntity>()
    private val queues: Map<IoKind, ArrayDeque<IoEntity>> = QUEUE_ORDER.associateWith { ArrayDeque() }
    private val scheduled = mutableListOf<ScheduledInvoke>()
    private var invokeSequence = 0L

    var buildProblems: List<PlanProblem> = emptyList()
        private set
    var entities: List<IoEntity> = emptyList()
        private set

    override var frame: Long = 0
        private set
    override val random: Random = Random(0)
    override val gameSeconds: Double get() = frame / fps
    override val hourOfDay: Double get() = plan.startHour
    override var raining: Boolean = false
        private set

    fun entity(elementId: String): IoEntity? = byId[elementId]

    /** One frame: due invokes in time and scheduling order, then the queues (§3.7). */
    fun stepFrame() {
        frame++
        runDueInvokes()
        processQueues()
    }

    fun snapshot(): SimulationSnapshot = SimulationSnapshot(
        gameSeconds = gameSeconds,
        hourOfDay = hourOfDay,
        raining = raining,
        elements = entities.associate { it.id to it.reading() },
        wires = entities.flatMap { entity ->
            entity.outputs.mapNotNull { slot -> slot.wireId?.let { it to WireReading(slot.lastSent) } }
        }.toMap(),
    )

    override fun enqueue(entity: IoEntity) {
        queues.getValue(entity.ioType).addLast(entity)
    }

    override fun invoke(entity: IoEntity, method: String, delaySeconds: Double) {
        schedule(entity, method, delaySeconds, repeatSeconds = null)
    }

    override fun invokeRepeating(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double,
    ) {
        schedule(entity, method, delaySeconds, repeatSeconds)
    }

    override fun cancelInvoke(entity: IoEntity, method: String) {
        scheduled.removeAll { it.entity === entity && it.method == method }
    }

    override fun isInvoking(entity: IoEntity, method: String): Boolean =
        scheduled.any { it.entity === entity && it.method == method }

    override fun emit(entity: IoEntity, type: SimulationEventType) {}

    private fun schedule(entity: IoEntity, method: String, delaySeconds: Double, repeatSeconds: Double?) {
        scheduled += ScheduledInvoke(
            entity = entity,
            method = method,
            dueAt = frame + delaySeconds * fps,
            repeatFrames = repeatSeconds?.let { it * fps },
            sequence = invokeSequence++,
        )
    }

    /** Invokes scheduled while these run wait for a later frame, as Unity's do. */
    private fun runDueInvokes() {
        val due = scheduled
            .filter { it.dueAt <= frame + EPSILON }
            .sortedWith(compareBy<ScheduledInvoke>({ it.dueAt }, { it.sequence }))
        for (invoke in due) {
            if (scheduled.none { it === invoke }) continue
            val repeat = invoke.repeatFrames
            if (repeat == null) scheduled.removeAll { it === invoke } else invoke.dueAt += repeat
            invoke.entity.onInvoke(invoke.method)
        }
    }

    /** `IOEntity.ProcessQueue`, without the frame budget (§3.4, §3.7). */
    private fun processQueues() {
        for (kind in QUEUE_ORDER) {
            val queue = queues.getValue(kind)
            while (queue.isNotEmpty() && !queue.first().hasBlockedUpdatedOutputsThisFrame) {
                queue.removeFirst().updateOutputs()
            }
        }
    }

    private class ScheduledInvoke(
        val entity: IoEntity,
        val method: String,
        var dueAt: Double,
        val repeatFrames: Double?,
        val sequence: Long,
    )

    companion object {
        /** `_processQueues` order: Electric (high, then low priority), Fluidic, Kinetic, Generic, Industrial. */
        private val QUEUE_ORDER = listOf(
            IoKind.ELECTRIC, IoKind.FLUID, IoKind.KINETIC, IoKind.GENERIC, IoKind.INDUSTRIAL,
        )
        private const val EPSILON = 1e-9

        /**
         * Builds the network (plan order), then runs every entity's `onStart` and `init`.
         * A plan that does not fit the catalog builds without the parts that do not fit and
         * lists them in [buildProblems]; it never throws.
         */
        fun create(
            plan: ElectricityPlan,
            catalog: Map<String, ElectricityComponent>,
            rules: ElectricityRules,
            factory: (EntitySpec) -> IoEntity? = IoEntityFactory::create,
        ): Simulation {
            val sim = Simulation(plan, rules)
            val problems = mutableListOf<PlanProblem>()
            val built = mutableListOf<IoEntity>()
            for (element in plan.elements) {
                val component = catalog[element.shortName]
                val entity = component?.let { factory(EntitySpec(element, it, rules)) }
                if (entity == null || element.id in sim.byId) {
                    problems += PlanProblem(PlanProblemType.UNKNOWN_ELEMENT, elementId = element.id)
                    continue
                }
                entity.host = sim
                sim.byId[element.id] = entity
                built += entity
            }
            val placedIds = plan.elements.map { it.id }.toSet()
            for (wire in plan.wires) {
                val from = sim.byId[wire.fromElementId]
                val to = sim.byId[wire.toElementId]
                if (from == null || to == null) {
                    // A wire on an element that was not built is covered by its UNKNOWN_ELEMENT.
                    if (wire.fromElementId !in placedIds || wire.toElementId !in placedIds) {
                        problems += PlanProblem(PlanProblemType.UNKNOWN_PORT, wireId = wire.id)
                    }
                    continue
                }
                val fromSlot = from.outputs.firstOrNull { it.name == wire.fromPort }
                val toSlot = to.inputs.firstOrNull { it.name == wire.toPort }
                val problem = when {
                    fromSlot == null && from.inputs.none { it.name == wire.fromPort } ->
                        PlanProblemType.UNKNOWN_PORT
                    toSlot == null && to.outputs.none { it.name == wire.toPort } ->
                        PlanProblemType.UNKNOWN_PORT
                    fromSlot == null || toSlot == null -> PlanProblemType.INVALID_WIRE
                    from === to -> PlanProblemType.INVALID_WIRE
                    fromSlot.kind != toSlot.kind -> PlanProblemType.INVALID_WIRE
                    fromSlot.connectedTo != null || toSlot.connectedTo != null ->
                        PlanProblemType.INVALID_WIRE
                    else -> null
                }
                if (problem != null || fromSlot == null || toSlot == null) {
                    problems += PlanProblem(problem ?: PlanProblemType.INVALID_WIRE, wireId = wire.id)
                    continue
                }
                fromSlot.connectedTo = to
                fromSlot.connectedToSlot = toSlot.index
                fromSlot.wireId = wire.id
                toSlot.connectedTo = from
                toSlot.connectedToSlot = fromSlot.index
                toSlot.wireId = wire.id
            }
            sim.entities = built
            sim.buildProblems = problems
            built.forEach { it.onStart() }
            built.forEach { it.init() }
            return sim
        }
    }
}
