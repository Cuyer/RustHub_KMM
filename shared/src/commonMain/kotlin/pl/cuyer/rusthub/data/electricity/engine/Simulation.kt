package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.LevelSample
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationSnapshot
import pl.cuyer.rusthub.domain.model.electricity.TimedAction
import pl.cuyer.rusthub.domain.model.electricity.WireReading
import kotlin.math.ceil
import kotlin.math.floor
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
    override val clock = GameClock(rules, plan.startHour)
    private val byId = mutableMapOf<String, IoEntity>()
    private val queues: Map<IoKind, ArrayDeque<IoEntity>> =
        QUEUE_ORDER.associateWith { ArrayDeque() }
    private val scheduled = mutableListOf<ScheduledInvoke>()
    private var invokeSequence = 0L
    private val actionLog = mutableListOf<TimedAction>()
    private val eventLog = mutableListOf<SimulationEvent>()
    private val sampleLog = mutableListOf<LevelSample>()
    private var watches: List<Watch> = emptyList()
    private var frameCarry = 0.0
    private var nextSample = 0
    private var nextSampleFrame = 0L

    var buildProblems: List<PlanProblem> = emptyList()
        private set
    var entities: List<IoEntity> = emptyList()
        private set

    /** Every entity, each followed by the children it spawns (§3.10). */
    private var parts: List<IoEntity> = emptyList()

    override var frame: Long = 0
        private set

    /** Frames actually processed; idle frames are jumped over. */
    internal var framesStepped: Long = 0
        private set
    override val random: Random = Random(0)
    override val rf: RfRegistry = RfRegistry()
    override val gameSeconds: Double get() = frame / fps
    override val hourOfDay: Double get() = clock.hourOfDay(gameSeconds)
    override var raining: Boolean = false
        private set

    /** Every player action, at the frame it was taken; [replay] reproduces a run from it. */
    val actions: List<TimedAction> get() = actionLog

    /** In time order. */
    val events: List<SimulationEvent> get() = eventLog

    /** Storage levels from the start, every [SAMPLE_GAME_MINUTES] in-game minutes. */
    val samples: List<LevelSample> get() = sampleLog

    fun entity(elementId: String): IoEntity? = byId[elementId]

    /** One frame: due invokes in time and scheduling order, then the queues (§3.7). */
    fun stepFrame() {
        frame++
        framesStepped++
        runDueInvokes()
        processQueues()
        observe()
    }

    /** Runs [seconds] of game time; fractions of a frame carry over to the next call. */
    fun advanceSeconds(seconds: Double) {
        if (!(seconds > 0.0) || seconds.isInfinite()) return
        frameCarry += seconds * fps
        val whole = floor(frameCarry + CARRY_EPSILON)
        if (whole < 1.0) return
        frameCarry -= whole
        advanceFrames(whole.toLong())
    }

    /** Steps until nothing is queued, for at most one game second (a loop never settles). */
    fun settle() {
        repeat(ceil(fps).toInt()) {
            if (isQuiet()) return
            stepFrame()
        }
    }

    /** Takes [action] now and logs it; what it sets in motion runs from the next frame. */
    fun act(action: PlayerAction) {
        actionLog += TimedAction(frame, action)
        when (action) {
            is PlayerAction.Toggle -> byId[action.elementId]?.onPlayerAction(action)
            is PlayerAction.Press -> byId[action.elementId]?.onPlayerAction(action)
            is PlayerAction.SetRain -> if (raining != action.raining) {
                raining = action.raining
                val type = if (raining) {
                    SimulationEventType.RAIN_STARTED
                } else {
                    SimulationEventType.RAIN_STOPPED
                }
                log(null, type)
            }
        }
    }

    /** On a fresh simulation: runs to [untilFrame], taking each action at its frame. */
    fun replay(actions: List<TimedAction>, untilFrame: Long) {
        for (timed in actions.sortedBy { it.frame }) {
            if (timed.frame > frame) advanceFrames(timed.frame - frame)
            act(timed.action)
        }
        if (untilFrame > frame) advanceFrames(untilFrame - frame)
    }

    internal fun queuedCount(): Int = queues.values.sumOf { it.size }

    fun snapshot(): SimulationSnapshot = SimulationSnapshot(
        gameSeconds = gameSeconds,
        hourOfDay = hourOfDay,
        raining = raining,
        elements = entities.associate { it.id to it.reading() },
        wires = parts.flatMap { entity ->
            entity.outputs.mapNotNull { slot ->
                slot.wireId?.let { it to WireReading(slot.lastSent) }
            }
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

    override fun emit(entity: IoEntity, type: SimulationEventType) = log(entity.id, type)

    private fun log(elementId: String?, type: SimulationEventType) {
        eventLog += SimulationEvent(gameSeconds, elementId, type)
    }

    private fun isQuiet(): Boolean = queues.values.all { it.isEmpty() }

    /**
     * Steps [count] frames. A frame with nothing queued and no invoke due changes nothing, so
     * idle stretches are jumped, stopping only where a sample is due.
     */
    private fun advanceFrames(count: Long) {
        val target = frame + count
        while (frame < target) {
            if (isQuiet()) {
                val idleUntil = minOf(nextInvokeFrame() - 1, target)
                while (nextSampleFrame <= idleUntil) {
                    frame = nextSampleFrame
                    observe()
                }
                if (idleUntil > frame) frame = idleUntil
                if (frame >= target) break
            }
            stepFrame()
        }
    }

    private fun nextInvokeFrame(): Long =
        scheduled.minOfOrNull { ceil(it.dueAt - EPSILON).toLong() }?.coerceAtLeast(frame + 1)
            ?: Long.MAX_VALUE

    /** After a frame: power and level events, then the sample if one is due. */
    private fun observe() {
        watches.forEach { it.check() }
        if (frame < nextSampleFrame) return
        sampleLog += LevelSample(
            gameSeconds,
            entities.mapNotNull { entity ->
                entity.levelPercent()?.let { entity.id to it }
            }.toMap(),
        )
        do {
            nextSample++
            nextSampleFrame = sampleFrame(nextSample)
        } while (nextSampleFrame <= frame)
    }

    private fun sampleFrame(index: Int): Long {
        val seconds = clock.gameSecondsAfterHours(index * SAMPLE_GAME_MINUTES / 60.0)
        return ceil(seconds * fps - FRAME_EPSILON).toLong()
    }

    /**
     * What one entity last showed. Powering up for the first time is not an event; nor is a
     * start at 0 % or 100 %.
     */
    private inner class Watch(private val entity: IoEntity) {
        private var powered = entity.hasPower
        private var lostPower = false
        private var level = entity.levelPercent()

        fun check() {
            if (entity.logsPower) {
                val now = entity.hasPower
                if (powered && !now) {
                    log(entity.id, SimulationEventType.POWER_LOST)
                    lostPower = true
                } else if (!powered && now && lostPower) {
                    log(entity.id, SimulationEventType.POWER_RESTORED)
                }
                powered = now
            }
            val now = entity.levelPercent() ?: return
            val before = level
            if (before != null && now <= 0 && before > 0) {
                log(entity.id, SimulationEventType.EMPTY)
            } else if (before != null && now >= 100 && before < 100) {
                log(entity.id, SimulationEventType.FULL)
            }
            level = now
        }
    }

    /**
     * Facepunch's `InvokeHandlerBase.QueueAdd`: an invoke is keyed by entity and method, so a
     * second one replaces the pending call, and a repeating one restarts (§3.7).
     */
    private fun schedule(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double?,
    ) {
        cancelInvoke(entity, method)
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
        /**
         * `_processQueues` order: Electric (high, then low priority), Fluidic, Kinetic,
         * Generic, Industrial.
         */
        private val QUEUE_ORDER = listOf(
            IoKind.ELECTRIC, IoKind.FLUID, IoKind.KINETIC, IoKind.GENERIC, IoKind.INDUSTRIAL,
        )
        const val SAMPLE_GAME_MINUTES = 10
        private const val EPSILON = 1e-9

        /** A frame counts once the carry is this close to whole, so float residue loses none. */
        private const val CARRY_EPSILON = 1e-9
        private const val FRAME_EPSILON = 1e-6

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
                entity.children.forEach { it.host = sim }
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
                // A wire joins the part of each element that owns its port (§3.10).
                val fromParts = partsOf(from)
                val toParts = partsOf(to)
                val fromPart = fromParts.firstOrNull { it.outputs.hasPort(wire.fromPort) }
                val toPart = toParts.firstOrNull { it.inputs.hasPort(wire.toPort) }
                val fromSlot = fromPart?.outputs?.first { it.name == wire.fromPort }
                val toSlot = toPart?.inputs?.first { it.name == wire.toPort }
                val problem = when {
                    fromSlot == null && fromParts.none { it.inputs.hasPort(wire.fromPort) } ->
                        PlanProblemType.UNKNOWN_PORT
                    toSlot == null && toParts.none { it.outputs.hasPort(wire.toPort) } ->
                        PlanProblemType.UNKNOWN_PORT
                    fromSlot == null || toSlot == null -> PlanProblemType.INVALID_WIRE
                    from === to -> PlanProblemType.INVALID_WIRE
                    fromSlot.kind != toSlot.kind -> PlanProblemType.INVALID_WIRE
                    fromSlot.connectedTo != null || toSlot.connectedTo != null ->
                        PlanProblemType.INVALID_WIRE
                    else -> null
                }
                if (problem != null || fromSlot == null || toSlot == null ||
                    fromPart == null || toPart == null
                ) {
                    val type = problem ?: PlanProblemType.INVALID_WIRE
                    problems += PlanProblem(type, wireId = wire.id)
                    continue
                }
                fromSlot.connectedTo = toPart
                fromSlot.connectedToSlot = toSlot.index
                fromSlot.wireId = wire.id
                toSlot.connectedTo = fromPart
                toSlot.connectedToSlot = fromSlot.index
                toSlot.wireId = wire.id
            }
            val parts = built.flatMap(::partsOf)
            sim.entities = built
            sim.parts = parts
            sim.buildProblems = problems
            parts.forEach { it.onStart() }
            parts.forEach { it.init() }
            sim.watches = built.map { sim.Watch(it) }
            sim.observe()
            return sim
        }

        /** [entity] and the children it spawns, in start order (§3.10). */
        private fun partsOf(entity: IoEntity): List<IoEntity> = listOf(entity) + entity.children

        private fun List<IoSlot>.hasPort(name: String): Boolean = any { it.name == name }
    }
}
