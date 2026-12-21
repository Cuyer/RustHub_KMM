package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricBattery
import pl.cuyer.rusthub.data.electricity.engine.entity.LiquidContainer
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.LevelSample
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationSnapshot
import pl.cuyer.rusthub.domain.model.electricity.TimedAction
import pl.cuyer.rusthub.domain.model.electricity.WireReading
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sign
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts

/**
 * One run of a plan, frame by frame, the way a server runs it (docs/electricity-planner.md
 * §3). Single-threaded; a forecast runs a [copy].
 */
class Simulation private constructor(
    val plan: ElectricityPlan,
    override val rules: ElectricityRules,
    private val catalog: Map<String, ElectricityComponent>,
    private val factory: (EntitySpec) -> IoEntity?,
    private val storage: StorageCatalog,
) : IoHost {

    private val fps = rules.param(RuleKeys.FRAMES_PER_SECOND)
    override val clock = GameClock(rules, plan.startHour)
    private val byId = mutableMapOf<String, IoEntity>()
    /** One queue per [IoKind], by ordinal: run every frame, so no map lookups. */
    private val queues: Array<ArrayDeque<IoEntity>> = Array(IoKind.entries.size) { ArrayDeque() }
    /** Pending calls in due order; a cancelled one is dropped once it reaches the front. */
    private val scheduled = ArrayList<ScheduledInvoke>()

    /** The pending call of each entity and method (§3.7), for lookups without a scan. */
    private val pending = HashMap<IoEntity, HashMap<String, ScheduledInvoke>>()

    /** `IndustrialEntity.Queue`: jobs for this frame's industrial step (doc §11.6). */
    private val industrialQueue = ArrayDeque<IoEntity>()

    private var rootWalks = 0L

    /** Entries in [queues], so a quiet frame is seen without looking at each queue. */
    private var queuedTotal = 0
    private var invokeSequence = 0L
    private val actionLog = mutableListOf<TimedAction>()
    private val eventLog = mutableListOf<SimulationEvent>()
    private val sampleLog = mutableListOf<LevelSample>()
    private val transferLog = mutableListOf<ItemTransfer>()
    /** The watch of each element that logs power or has a level. */
    private var watchOf: Map<IoEntity, Watch> = emptyMap()

    /** Watches whose power flag or level changed since the last frame ended. */
    private val changedWatches = ArrayList<Watch>()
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
    override var random: CopyableRandom = CopyableRandom(0)
        private set
    override var rf: RfRegistry = RfRegistry()
        private set
    override val gameSeconds: Double get() = frame / fps
    override val hourOfDay: Double get() = clock.hourOfDay(gameSeconds)
    override var raining: Boolean = false
        private set

    /** Every player action, at the frame it was taken; [replay] reproduces a run from it. */
    val actions: List<TimedAction> get() = actionLog

    /** In time order, since the start or the last [takeEvents]. */
    val events: List<SimulationEvent> get() = eventLog

    /**
     * Storage levels every [SAMPLE_GAME_MINUTES] in-game minutes, since the start or the last
     * [takeSamples].
     */
    val samples: List<LevelSample> get() = sampleLog

    /** Conveyor moves in time order, since the start or the last [takeTransfers] (doc §11.4). */
    val transfers: List<ItemTransfer> get() = transferLog

    /** The events logged since the last call, which this run then forgets. */
    fun takeEvents(): List<SimulationEvent> = eventLog.toList().also { eventLog.clear() }

    /** The transfers logged since the last call, which this run then forgets. */
    fun takeTransfers(): List<ItemTransfer> = transferLog.toList().also { transferLog.clear() }

    /** The samples taken since the last call, which this run then forgets. */
    fun takeSamples(): List<LevelSample> = sampleLog.toList().also { sampleLog.clear() }

    /** What a tap does on each placed part that takes a player action (doc §10.9). */
    fun actionKinds(): Map<String, PlayerActionKind> =
        entities.mapNotNull { entity -> entity.playerAction?.let { entity.id to it } }.toMap()

    fun entity(elementId: String): IoEntity? = byId[elementId]

    /**
     * One frame: due invokes in time and scheduling order, the IO queues (§3.7), then the
     * industrial jobs (§11.6).
     */
    fun stepFrame() {
        frame++
        framesStepped++
        runDueInvokes()
        processQueues()
        processIndustrialQueue()
        observe()
    }

    /**
     * Runs [seconds] of game time; fractions of a frame carry over to the next call. Calls
     * [checkpoint] every [CHECKPOINT_FRAMES] frames, so a caller can stop a long run there.
     */
    fun advanceSeconds(seconds: Double, checkpoint: (() -> Unit)? = null) {
        if (!(seconds > 0.0) || seconds.isInfinite()) return
        frameCarry += seconds * fps
        val whole = floor(frameCarry + CARRY_EPSILON)
        if (whole < 1.0) return
        frameCarry -= whole
        advanceFrames(whole.toLong(), checkpoint)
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

    internal fun queuedCount(): Int = queuedTotal

    /** `ServerInit` and `Init` for every part, then the first look at the watched ones. */
    private fun start() {
        parts.forEach { it.onStart() }
        parts.forEach { it.init() }
        watchOf = entities
            .filter { it.logsPower || it.levelPercent() != null }
            .mapIndexed { order, entity -> entity to Watch(entity, order) }
            .toMap()
        observe()
    }

    /**
     * A twin of this run as it is now, which runs on exactly as this one would (doc §8.11):
     * the same frame, state, queues, invokes, watches, weather and random draws. Its event,
     * sample and action logs start empty. Running either leaves the other untouched.
     */
    fun copy(): Simulation {
        val twin = build(plan, catalog, rules, factory, storage)
        val partMap = PartMap(parts.zip(twin.parts).toMap())
        // The twin's watches are made last, so copying a part's state logs no change.
        parts.forEachIndexed { index, part -> twin.parts[index].copyStateFrom(part, partMap) }
        twin.frame = frame
        twin.framesStepped = framesStepped
        twin.frameCarry = frameCarry
        twin.nextSample = nextSample
        twin.nextSampleFrame = nextSampleFrame
        twin.raining = raining
        twin.rootWalks = rootWalks
        twin.queuedTotal = queuedTotal
        twin.invokeSequence = invokeSequence
        twin.random = random.copy()
        twin.rf = rf.copy { partMap[it as IoEntity] as RfObject }
        queues.forEachIndexed { kind, queue -> queue.mapTo(twin.queues[kind]) { partMap[it] } }
        industrialQueue.mapTo(twin.industrialQueue) { partMap[it] }
        val invokes = HashMap<ScheduledInvoke, ScheduledInvoke>()
        fun twinOf(invoke: ScheduledInvoke) = invokes.getOrPut(invoke) {
            ScheduledInvoke(
                entity = partMap[invoke.entity],
                method = invoke.method,
                dueAt = invoke.dueAt,
                repeatFrames = invoke.repeatFrames,
                randomFrames = invoke.randomFrames,
                sequence = invoke.sequence,
            ).also { it.cancelled = invoke.cancelled }
        }
        scheduled.mapTo(twin.scheduled, ::twinOf)
        pending.forEach { (entity, byMethod) ->
            twin.pending[partMap[entity]] = byMethod.mapValuesTo(HashMap()) { twinOf(it.value) }
        }
        val watches = HashMap<Watch, Watch>()
        twin.watchOf = watchOf.entries.associate { (entity, watch) ->
            val copied = partMap[entity]
            copied to twin.Watch(copied, watch.order).also {
                it.copyFrom(watch)
                watches[watch] = it
            }
        }
        changedWatches.mapTo(twin.changedWatches) { watches.getValue(it) }
        return twin
    }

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
        totals = totals(),
    )

    /** [PlanTotals] for the editor's summary strip (doc §10.1). */
    private fun totals(): PlanTotals {
        var generated = 0
        var used = 0
        var waterIn = 0.0
        var waterOut = 0.0
        var batteryFlow = 0
        for (entity in entities) {
            // Sources only: a battery passes on stored power, a splitter or a combiner is a root
            // that passes on what it gets, and a water root sends water.
            if (entity.maximalPowerOutput() > 0 && entity !is ElectricBattery) {
                generated += entity.outputs.sumOf {
                    if (it.kind == IoKind.ELECTRIC) it.lastSent else 0
                }
            }
            // Power drawn at an electric main input: industrial parts too, whose ioType is not.
            if (entity.isConsumer && entity.mainPowerInput()?.kind == IoKind.ELECTRIC &&
                entity.currentEnergy > 0
            ) {
                used += entity.consumptionAmount()
            }
            val water = entity.waterPerSecond()
            if (water > 0) waterIn += water else waterOut -= water
            if (entity is ElectricBattery) {
                val reading = entity.reading()
                batteryFlow += reading.input - reading.output
            }
        }
        return PlanTotals(
            generatedRw = generated,
            usedRw = used,
            waterInPerSecond = waterIn,
            waterOutPerSecond = waterOut,
            batteryPercent = batteryPercent(),
            batteryTrend = batteryFlow.sign,
        )
    }

    /** All batteries' charge over their capacity, floored; null without one. */
    private fun batteryPercent(): Int? {
        var charge = 0.0
        var capacity = 0.0
        var batteries = 0
        for (entity in entities) {
            if (entity !is ElectricBattery) continue
            batteries++
            charge += entity.chargeWattSeconds
            capacity += entity.capacityWattSeconds
        }
        return percentOf(charge, capacity, batteries)
    }

    /** All water containers' content over their capacity, floored; null without one. */
    private fun waterPercent(): Int? {
        var amount = 0.0
        var capacity = 0.0
        var containers = 0
        for (entity in entities) {
            if (entity !is LiquidContainer) continue
            containers++
            amount += entity.amount
            capacity += entity.maxStackSize
        }
        return percentOf(amount, capacity, containers)
    }

    private fun percentOf(part: Double, whole: Double, count: Int): Int? =
        if (count == 0 || whole <= 0.0) null else floor(part / whole * 100).toInt()

    override fun enqueue(entity: IoEntity) {
        queues[entity.ioType.ordinal].addLast(entity)
        queuedTotal++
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

    override fun invokeRandomized(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double,
        randomSeconds: Double,
    ) {
        schedule(entity, method, delaySeconds, repeatSeconds, randomSeconds)
    }

    override fun cancelInvoke(entity: IoEntity, method: String) {
        val invoke = pending[entity]?.remove(method) ?: return
        invoke.cancelled = true
    }

    override fun isInvoking(entity: IoEntity, method: String): Boolean =
        pending[entity]?.containsKey(method) == true

    override fun nextRootWalk(): Long = ++rootWalks

    override fun onWatchedChange(entity: IoEntity) {
        val watch = watchOf[entity] ?: return
        if (watch.changed) return
        watch.changed = true
        changedWatches += watch
    }

    override fun emit(
        entity: IoEntity,
        type: SimulationEventType,
        relatedId: String?,
        filterIndex: Int?,
    ) = log(entity.id, type, relatedId, filterIndex)

    override fun enqueueIndustrial(entity: IoEntity) {
        industrialQueue.addLast(entity)
    }

    override fun recordTransfer(transfer: ItemTransfer) {
        transferLog += transfer
    }

    private fun log(
        elementId: String?,
        type: SimulationEventType,
        relatedId: String? = null,
        filterIndex: Int? = null,
    ) {
        eventLog += SimulationEvent(gameSeconds, elementId, type, relatedId, filterIndex)
    }

    private fun isQuiet(): Boolean = queuedTotal == 0 && industrialQueue.isEmpty()

    /**
     * Steps [count] frames. A frame with nothing queued and no invoke due changes nothing, so
     * idle stretches are jumped, stopping only where a sample is due.
     */
    internal fun advanceFrames(count: Long, checkpoint: (() -> Unit)? = null) {
        val target = frame + count
        var nextCheck = if (checkpoint == null) Long.MAX_VALUE else frame + CHECKPOINT_FRAMES
        while (frame < target) {
            if (frame >= nextCheck) {
                checkpoint?.invoke()
                nextCheck = frame + CHECKPOINT_FRAMES
            }
            if (isQuiet()) {
                val idleUntil = minOf(nextInvokeFrame() - 1, target)
                // A jump stops at a checkpoint and goes on from there, stepping nothing extra.
                val jumpTo = minOf(idleUntil, nextCheck)
                while (nextSampleFrame <= jumpTo) {
                    frame = nextSampleFrame
                    observe()
                }
                if (jumpTo > frame) frame = jumpTo
                if (frame >= target) break
                if (jumpTo < idleUntil) continue
            }
            stepFrame()
        }
    }

    private fun nextInvokeFrame(): Long {
        dropCancelledHead()
        val next = scheduled.firstOrNull() ?: return Long.MAX_VALUE
        return ceil(next.dueAt - EPSILON).toLong().coerceAtLeast(frame + 1)
    }

    private fun dropCancelledHead() {
        while (scheduled.isNotEmpty() && scheduled[0].cancelled) scheduled.removeAt(0)
    }

    private fun insertInDueOrder(invoke: ScheduledInvoke) {
        val found = scheduled.binarySearch(invoke, DUE_ORDER)
        scheduled.add(if (found < 0) -(found + 1) else found, invoke)
    }

    /** After a frame: power and level events, then the sample if one is due. */
    private fun observe() {
        // Only a changed power flag or level can log an event; checked in plan order.
        if (changedWatches.isNotEmpty()) {
            changedWatches.sortBy { it.order }
            for (watch in changedWatches) {
                watch.changed = false
                watch.check()
            }
            changedWatches.clear()
        }
        if (frame < nextSampleFrame) return
        sampleLog += LevelSample(
            gameSeconds = gameSeconds,
            levels = entities.mapNotNull { entity ->
                entity.levelPercent()?.let { entity.id to it }
            }.toMap(),
            batteryPercent = batteryPercent(),
            waterPercent = waterPercent(),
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
    private inner class Watch(private val entity: IoEntity, val order: Int) {
        var changed = false

        // Whether an entity logs power and has a level is fixed by its class: read once.
        private val logsPower = entity.logsPower
        private val hasLevel = entity.levelPercent() != null
        private var powered = entity.hasPower
        private var lostPower = false
        private var level = entity.levelPercent()

        /** Takes what [source], this watch's twin in the run being copied, last showed. */
        fun copyFrom(source: Watch) {
            changed = source.changed
            powered = source.powered
            lostPower = source.lostPower
            level = source.level
        }

        fun check() {
            if (logsPower) {
                val now = entity.hasPower
                if (powered && !now) {
                    log(entity.id, SimulationEventType.POWER_LOST)
                    lostPower = true
                } else if (!powered && now && lostPower) {
                    log(entity.id, SimulationEventType.POWER_RESTORED)
                }
                powered = now
            }
            if (!hasLevel) return
            val now = entity.levelPercent() ?: return
            val before = level
            if (before != null && now <= 0 && before > 0) {
                log(entity.id, SimulationEventType.EMPTY)
            } else if (before != null && now >= 100 && before < 100 && entity.logsFull) {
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
        randomSeconds: Double = 0.0,
    ) {
        cancelInvoke(entity, method)
        val invoke = ScheduledInvoke(
            entity = entity,
            method = method,
            dueAt = frame + delaySeconds * fps,
            repeatFrames = repeatSeconds?.let { it * fps },
            randomFrames = randomSeconds * fps,
            sequence = invokeSequence++,
        )
        insertInDueOrder(invoke)
        pending.getOrPut(entity) { HashMap() }[method] = invoke
    }

    /**
     * Invokes scheduled while these run wait for a later frame, as Unity's do. A repeat's next
     * call is due one repeat after this one, moved by its random spread, drawn before the call
     * as `InvokeHandlerBase.DoTick` draws it (§11.4).
     */
    private fun runDueInvokes() {
        dropCancelledHead()
        if (scheduled.isEmpty() || scheduled[0].dueAt > frame + EPSILON) return
        val due = ArrayList<ScheduledInvoke>()
        while (scheduled.isNotEmpty() && scheduled[0].dueAt <= frame + EPSILON) {
            due += scheduled.removeAt(0)
        }
        for (invoke in due) {
            // One that an earlier call this frame cancelled does not run.
            if (invoke.cancelled) continue
            val repeat = invoke.repeatFrames
            if (repeat == null) {
                cancelInvoke(invoke.entity, invoke.method)
            } else {
                invoke.dueAt += repeat
                val spread = invoke.randomFrames
                if (spread > 0.0) invoke.dueAt += random.nextDouble(-spread, spread)
                insertInDueOrder(invoke)
            }
            invoke.entity.onInvoke(invoke.method)
        }
    }

    /** `IOEntity.ProcessQueue`, without the frame budget (§3.4, §3.7). */
    private fun processQueues() {
        for (kind in QUEUE_ORDER) {
            val queue = queues[kind.ordinal]
            while (queue.isNotEmpty() && !queue.first().hasBlockedUpdatedOutputsThisFrame) {
                queuedTotal--
                queue.removeFirst().updateOutputs()
            }
        }
    }

    /**
     * `IndustrialEntity.Queue.RunQueue`, without the frame budget: every job queued before this
     * step runs now, and a transfer never waits for a later frame (§11.6).
     */
    private fun processIndustrialQueue() {
        repeat(industrialQueue.size) { industrialQueue.removeFirst().runIndustrialJob() }
    }

    private class ScheduledInvoke(
        val entity: IoEntity,
        val method: String,
        var dueAt: Double,
        val repeatFrames: Double?,
        /** `InvokeAction.random` in frames: 0 for an exact repeat. */
        val randomFrames: Double,
        val sequence: Long,
    ) {
        var cancelled = false
    }

    companion object {
        /**
         * `_processQueues` order: Electric (high, then low priority), Fluidic, Kinetic,
         * Generic, Industrial.
         */
        private val QUEUE_ORDER = arrayOf(
            IoKind.ELECTRIC, IoKind.FLUID, IoKind.KINETIC, IoKind.GENERIC, IoKind.INDUSTRIAL,
        )
        private val DUE_ORDER = Comparator<ScheduledInvoke> { a, b ->
            val byDue = a.dueAt.compareTo(b.dueAt)
            if (byDue != 0) byDue else a.sequence.compareTo(b.sequence)
        }
        const val SAMPLE_GAME_MINUTES = 10
        private const val EPSILON = 1e-9

        /** A frame counts once the carry is this close to whole, so float residue loses none. */
        private const val CARRY_EPSILON = 1e-9

        /** One game minute at 60 frames a second: a forecast checks in about 60 times. */
        const val CHECKPOINT_FRAMES = 3_600L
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
            storage: StorageCatalog = StorageCatalog.Empty,
        ): Simulation = build(plan, catalog, rules, factory, storage).also { it.start() }

        /** The parts and wires of [plan], not yet started. */
        private fun build(
            plan: ElectricityPlan,
            catalog: Map<String, ElectricityComponent>,
            rules: ElectricityRules,
            factory: (EntitySpec) -> IoEntity?,
            storage: StorageCatalog,
        ): Simulation {
            val sim = Simulation(plan, rules, catalog, factory, storage)
            val problems = mutableListOf<PlanProblem>()
            val built = mutableListOf<IoEntity>()
            for (element in plan.elements) {
                val component = catalog[element.shortName]
                val entity = component?.let { factory(EntitySpec(element, it, rules, storage)) }
                if (entity == null || element.id in sim.byId) {
                    // A container the lists do not describe yet waits for them; it is not gone.
                    val waiting = element.shortName in IndustrialParts.containers &&
                        element.shortName !in storage.containers
                    val type = if (waiting) {
                        PlanProblemType.LISTS_MISSING
                    } else {
                        PlanProblemType.UNKNOWN_ELEMENT
                    }
                    problems += PlanProblem(type, elementId = element.id)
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
                if (problem != null || fromSlot == null || toSlot == null) {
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
            return sim
        }

        /** [entity] and the children it spawns, in start order (§3.10). */
        private fun partsOf(entity: IoEntity): List<IoEntity> = listOf(entity) + entity.children

        private fun List<IoSlot>.hasPort(name: String): Boolean = any { it.name == name }
    }
}
