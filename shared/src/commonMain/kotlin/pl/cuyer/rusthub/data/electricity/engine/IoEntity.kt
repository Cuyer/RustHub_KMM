package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ConveyorReading
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.jvm.JvmName

/**
 * Port of the game's `IOEntity` (docs/electricity-planner.md §3), member by member. Also the
 * plain consumer: an Electric item with no class of its own builds as this.
 *
 * Times are counted in frames; the game's `Time.realtimeSinceStartup` checks become frame
 * differences against the rule's seconds × frames per second.
 */
open class IoEntity(val spec: EntitySpec) {

    val id: String = spec.element.id
    lateinit var host: IoHost

    val inputs: List<IoSlot> =
        spec.component.inputs.mapIndexed { index, port -> IoSlot(index, port.name, port.kind) }
    val outputs: List<IoSlot> =
        spec.component.outputs.mapIndexed { index, port -> IoSlot(index, port.name, port.kind) }

    /** `ioType`: the queue this entity runs in and the input kind it acts on. */
    open val ioType: IoKind =
        inputs.firstOrNull()?.kind ?: outputs.firstOrNull()?.kind ?: IoKind.ELECTRIC

    // The JVM getter is renamed so the field and GetCurrentEnergy() keep the game's names.
    @get:JvmName("getCurrentEnergyField")
    var currentEnergy: Int = 0
    var lastPassthroughEnergy: Int = -1
    var hasPower: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            host.onWatchedChange(this)
        }
    var isOn: Boolean = false
    var ensureOutputsUpdated: Boolean = false

    private var lastEnergy = 0
    protected var cachedOutputsUsed = 0
        private set
    private var lastUpdateFrame = NEVER
    private var lastUpdateBlockedFrame = NEVER
    private val responseFrames =
        rule(RuleKeys.RESPONSE_TIME_SECONDS) * rule(RuleKeys.FRAMES_PER_SECOND)
    private val flickerFrames =
        rule(RuleKeys.FLICKER_WINDOW_SECONDS) * rule(RuleKeys.FRAMES_PER_SECOND)
    private val flickerChanges = rule(RuleKeys.FLICKER_CHANGES).toInt()
    private var changedCount = 0
    private var lastChangeFrame = NEVER

    /** What a tap on this part does in simulation mode; null when it takes no action. */
    open val playerAction: PlayerActionKind? get() = null

    /** Whether the event log reports this entity losing and regaining power. */
    open val logsPower: Boolean get() = true
    open val needsWater: Boolean get() = false
    open val isWaterSource: Boolean get() = false

    /** `IChildIOEntityProvider`: the IO entities this one spawns as part of itself (§3.10). */
    open val children: List<IoEntity> get() = emptyList()

    /**
     * Stands in for the prefab's `IOSlot.mainPowerSlot`: the first input of [ioType] named
     * “Power”, else the first input of [ioType] (doc §2). None when [ioType] is industrial: an
     * industrial slot never carries power (doc §11.2).
     */
    open fun mainPowerInput(): IoSlot? = defaultMainPowerInput

    // Slots never change, and root walks ask for it often: found once.
    private val defaultMainPowerInput: IoSlot? by lazy(LazyThreadSafetyMode.NONE) {
        if (ioType == IoKind.INDUSTRIAL) return@lazy null
        inputs.firstOrNull { it.kind == ioType && it.name.contains("power", ignoreCase = true) }
            ?: inputs.firstOrNull { it.kind == ioType }
    }

    /** `inputs[inputSlot].mainPowerSlot`: by default only [mainPowerInput]. */
    open fun isMainPowerInput(inputSlot: Int): Boolean =
        inputs.getOrNull(inputSlot)?.let { it === mainPowerInput() } == true

    /** `ServerInit`: read settings and start invokes. */
    open fun onStart() {}

    /**
     * Takes the state of [source], this part's twin in the simulation being copied, in place of
     * [onStart] and [init]; [parts] gives the copy of any part that state refers to. A class with
     * state of its own overrides this and calls super first.
     */
    open fun copyStateFrom(source: IoEntity, parts: PartMap) {
        currentEnergy = source.currentEnergy
        lastPassthroughEnergy = source.lastPassthroughEnergy
        hasPower = source.hasPower
        isOn = source.isOn
        ensureOutputsUpdated = source.ensureOutputsUpdated
        lastEnergy = source.lastEnergy
        cachedOutputsUsed = source.cachedOutputsUsed
        lastUpdateFrame = source.lastUpdateFrame
        lastUpdateBlockedFrame = source.lastUpdateBlockedFrame
        changedCount = source.changedCount
        lastChangeFrame = source.lastChangeFrame
        rootWalk = source.rootWalk
        inputs.forEachIndexed { index, slot -> slot.lastSent = source.inputs[index].lastSent }
        outputs.forEachIndexed { index, slot -> slot.lastSent = source.outputs[index].lastSent }
    }

    /** `Init`: count connected outputs; a root pushes one second later (§3.5). */
    fun init() {
        updateUsedOutputs()
        if (isRootEntity()) {
            val delay = rule(RuleKeys.ROOT_START_DELAY_SECONDS)
            host.invoke(this, MARK_DIRTY_FORCE_UPDATE_OUTPUTS, delay)
        }
    }

    open fun isRootEntity(): Boolean = false

    /** `ConsumptionAmount`: the catalog's prefab value, else the class default of 1 (§3.3). */
    open fun consumptionAmount(): Int = spec.component.consumption ?: 1

    /** `MaximalPowerOutput`: 0 unless the class generates. */
    open fun maximalPowerOutput(): Int = 0

    open fun calculateCurrentEnergy(inputAmount: Int, inputSlot: Int): Int = inputAmount

    open fun getCurrentEnergy(): Int = clamp(currentEnergy - consumptionAmount(), 0, currentEnergy)

    open fun getPassthroughAmount(outputSlot: Int = 0): Int {
        if (outputSlot !in outputs.indices) return 0
        val divisor = if (cachedOutputsUsed == 0) 1 else cachedOutputsUsed
        return getCurrentEnergy() / divisor
    }

    open fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        hasPower = getHasPower(inputAmount, inputSlot)
    }

    open fun getHasPower(inputAmount: Int, inputSlot: Int): Boolean =
        inputAmount >= consumptionAmount() && inputAmount > 0

    open fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        val kind = inputs[inputSlot].kind
        if (kind != ioType || kind == IoKind.INDUSTRIAL) {
            ioStateChanged(inputAmount, inputSlot)
            return
        }
        updateHasPower(inputAmount, inputSlot)
        lastEnergy = currentEnergy
        currentEnergy = calculateCurrentEnergy(inputAmount, inputSlot)
        val passthrough = getPassthroughAmount()
        val passthroughChanged = lastPassthroughEnergy != passthrough
        lastPassthroughEnergy = passthrough
        if (currentEnergy != lastEnergy || passthroughChanged) {
            ioStateChanged(inputAmount, inputSlot)
            ensureOutputsUpdated = true
        }
        host.enqueue(this)
    }

    open fun markDirty() {
        updateUsedOutputs()
        touchInternal()
    }

    fun markDirtyForceUpdateOutputs() {
        ensureOutputsUpdated = true
        markDirty()
    }

    fun updateUsedOutputs() {
        cachedOutputsUsed = outputs.count { it.connectedTo != null }
    }

    /** `IOStateChanged`: counts changes for [isFlickering]; overrides call it first (§3.6). */
    open fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        if ((host.frame - lastChangeFrame).toDouble() > flickerFrames) {
            changedCount = 1
        } else {
            changedCount++
        }
        lastChangeFrame = host.frame
    }

    /** `IsFlickering`: more changes than the limit, the last within the window (§3.6). */
    fun isFlickering(): Boolean =
        changedCount > flickerChanges && (host.frame - lastChangeFrame).toDouble() < flickerFrames

    /** `DesiredPower`: what a battery counts as drawn through [inputIndex]. */
    open fun desiredPower(inputIndex: Int = 0): Int {
        if (!isMainPowerInput(inputIndex)) return 0
        val consumption = consumptionAmount()
        if (isFlickering()) return consumption
        return if (currentEnergy < consumption) 0 else consumption
    }

    /**
     * `IsConnectedTo(entity, slot, depth, defaultReturn)`: whether the main power wire into
     * [inputSlot] leads back to [entity] within [depth] steps (§7.8).
     */
    fun isConnectedTo(
        entity: IoEntity,
        inputSlot: Int,
        depth: Int,
        defaultReturn: Boolean,
    ): Boolean {
        if (depth <= 0 || !isMainPowerInput(inputSlot)) return false
        val source = inputs[inputSlot].connectedTo ?: return false
        return source === entity || considerConnectedTo(entity) ||
            source.isConnectedTo(entity, depth - 1, defaultReturn)
    }

    /**
     * `IsConnectedTo(entity, depth, defaultReturn)`: the same through every main power input,
     * answering [defaultReturn] once the depth runs out.
     */
    fun isConnectedTo(entity: IoEntity, depth: Int, defaultReturn: Boolean): Boolean {
        if (depth <= 0) return defaultReturn
        return inputs.indices.any { slot ->
            val source = inputs[slot].connectedTo
            isMainPowerInput(slot) && source != null && (
                source === entity || considerConnectedTo(entity) ||
                    source.isConnectedTo(entity, depth - 1, defaultReturn)
                )
        }
    }

    /**
     * `OutputsConnectedTo`: whether a wire from [outputSlot] (every output for −1) leads on to
     * [entity] within [depth] steps, answering [defaultReturn] once the depth runs out (§7.14).
     */
    fun outputsConnectedTo(
        entity: IoEntity,
        depth: Int,
        defaultReturn: Boolean,
        outputSlot: Int = -1,
    ): Boolean {
        if (depth <= 0) return defaultReturn
        val slots = if (outputSlot >= 0) outputSlot..outputSlot else outputs.indices
        return slots.any { slot ->
            val target = outputs.getOrNull(slot)?.connectedTo
            target != null && (
                target === entity || considerConnectedTo(entity) ||
                    target.outputsConnectedTo(entity, depth - 1, defaultReturn)
                )
        }
    }

    /** `ConsiderConnectedTo`: whether this entity counts as connected to [entity] anyway. */
    protected open fun considerConnectedTo(entity: IoEntity): Boolean = false

    /** `BlockFluidDraining`: a container's drain walk counts nothing here (§7.35). */
    open val blockFluidDraining: Boolean get() = false

    /**
     * `AllowLiquidPassthrough`: whether water from [fromSource] goes on through this entity.
     * Heights are not modelled (§5), so anything with an input passes it.
     */
    open fun allowLiquidPassthrough(fromSource: IoEntity): Boolean = inputs.isNotEmpty()

    /** `SetFuelType`: a container names the liquid this entity draws, or null when it stops. */
    open fun setFuelType(liquid: WaterSource?, source: IoEntity?) {}

    /** The last root walk that passed here: the game's `existing` list, kept on the entity. */
    private var rootWalk = 0L

    /** `SendChangedToRoot` (§7.35). */
    fun sendChangedToRoot(forceUpdate: Boolean) =
        sendChangedToRootRecursive(forceUpdate, host.nextRootWalk())

    /**
     * `SendChangedToRootRecursive`: walks up the main power inputs, telling each source to
     * update its outputs when [forceUpdate], and each root it reaches that its circuit
     * changed; only a root with nothing above it hears it as forced. An entity [walk] has
     * passed is skipped, as one in the game's `existing` list is.
     */
    fun sendChangedToRootRecursive(forceUpdate: Boolean, walk: Long) {
        if (rootWalk == walk) return
        rootWalk = walk
        var hadUpstream = false
        inputs.forEachIndexed { slot, input ->
            val source = input.connectedTo
            if (!isMainPowerInput(slot) || source == null || source.rootWalk == walk) {
                return@forEachIndexed
            }
            hadUpstream = true
            if (forceUpdate) source.ensureOutputsUpdated = true
            source.sendChangedToRootRecursive(forceUpdate, walk)
        }
        if (isRootEntity()) onCircuitChanged(forceUpdate && !hadUpstream)
    }

    /** `OnCircuitChanged`: a root hears that something on its circuit changed. */
    open fun onCircuitChanged(forceUpdate: Boolean) {
        if (forceUpdate) markDirtyForceUpdateOutputs()
    }

    /** `WantsPower`. */
    open fun wantsPower(inputIndex: Int): Boolean = true

    /** `WantsPassthroughPower`: whether a battery's drain search goes on past this entity. */
    open fun wantsPassthroughPower(): Boolean = true

    /** `AllowDrainFrom`. */
    open fun allowDrainFrom(outputSlot: Int): Boolean = true

    /** `ShouldDrainBattery`. */
    open fun shouldDrainBattery(battery: IoEntity): Boolean = ioType == battery.ioType

    open fun updateOutputs() {
        if (!shouldUpdateOutputs() || !ensureOutputsUpdated) return
        ensureOutputsUpdated = false
        outputs.forEachIndexed { index, slot ->
            if (slot.connectedTo != null) sendOutput(index, getPassthroughAmount(index))
        }
    }

    /** Sends [amount] down output [index] if it has a wire, keeping it for the wire's reading. */
    protected fun sendOutput(index: Int, amount: Int) {
        val slot = outputs.getOrNull(index) ?: return
        val target = slot.connectedTo ?: return
        slot.lastSent = amount
        target.updateFromInput(amount, slot.connectedToSlot)
    }

    val hasBlockedUpdatedOutputsThisFrame: Boolean
        get() = lastUpdateBlockedFrame == host.frame

    open fun onInvoke(method: String) {
        if (method == MARK_DIRTY_FORCE_UPDATE_OUTPUTS) markDirtyForceUpdateOutputs()
    }

    open fun onPlayerAction(action: PlayerAction) {}

    /** `IndustrialEntity.RunJob`: what the industrial queue runs (doc §11.6). */
    open fun runIndustrialJob() {}

    open fun levelPercent(): Int? = null

    /** Whether reaching 100 % is news: a furnace's slots are in use while it works (§11.9). */
    open val logsFull: Boolean get() = true

    open fun stored(): Int? = null

    /** Water made (+) or used (−) now, in ml per game-second; zero for power parts. */
    open fun waterPerSecond(): Double = 0.0

    /** A container's stacks (§11.7); null for every other part. */
    open fun contents(): List<SlotStack>? = null

    /** A conveyor's last run (§11.7); null for every other part. */
    open fun conveyorReading(): ConveyorReading? = null

    /** A consumer reports its power and needs some; sources, gates and stores do not. */
    val isConsumer: Boolean
        get() = logsPower && consumptionAmount() > 0

    fun reading(): ElementReading = ElementReading(
        input = currentEnergy,
        output = (listOf(this) + children).sumOf { part -> part.outputs.sumOf { it.lastSent } },
        needed = consumptionAmount(),
        powered = hasPower,
        on = isOn,
        levelPercent = levelPercent(),
        stored = stored(),
        waterPerSecond = waterPerSecond(),
        contents = contents(),
        conveyor = conveyorReading(),
    )

    protected fun rule(key: String): Double = spec.rules.param(key)

    /** `ShouldUpdateOutputs`: at most one push per response time (§3.4). */
    protected fun shouldUpdateOutputs(): Boolean {
        if ((host.frame - lastUpdateFrame).toDouble() < responseFrames - EPSILON) {
            lastUpdateBlockedFrame = host.frame
            host.enqueue(this)
            return false
        }
        lastUpdateFrame = host.frame
        if (outputs.isEmpty()) {
            ensureOutputsUpdated = false
            return false
        }
        return true
    }

    private fun touchInternal() {
        val passthrough = getPassthroughAmount()
        val changed = lastPassthroughEnergy != passthrough
        lastPassthroughEnergy = passthrough
        if (changed) {
            ioStateChanged(currentEnergy, 0)
            ensureOutputsUpdated = true
        }
        host.enqueue(this)
    }

    companion object {
        const val MARK_DIRTY_FORCE_UPDATE_OUTPUTS = "MarkDirtyForceUpdateOutputs"
        private const val NEVER = Long.MIN_VALUE / 2
        private const val EPSILON = 1e-9

        /** Unity's `Mathf.InverseLerp`: where [value] lies from [a] to [b], clamped to 0–1. */
        fun inverseLerp(a: Double, b: Double, value: Double): Double =
            if (a == b) 0.0 else ((value - a) / (b - a)).coerceIn(0.0, 1.0)

        /** Unity's `Mathf.Clamp`: `min` wins when `max < min`. */
        fun clamp(value: Int, min: Int, max: Int): Int = when {
            value < min -> min
            value > max -> max
            else -> value
        }
    }
}
