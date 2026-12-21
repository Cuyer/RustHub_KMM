package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoSlot
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.data.electricity.engine.industrial.ContainerInputOutput
import pl.cuyer.rusthub.data.electricity.engine.industrial.findContainerSource
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorReading
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.LIMIT_REACHED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_OFF
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON
import kotlin.math.min

/**
 * Port of the game's `IndustrialConveyor` (docs/electricity-planner.md §11.4): while on, it
 * moves stacks from the storages on its input pipe to the storages on its output pipe, through
 * its filters, every few seconds.
 */
class IndustrialConveyor(spec: EntitySpec) : IoEntity(spec) {

    /**
     * Power In. `ioType` is Industrial, the row's first port (§11.2), which has no main power
     * input of its own; Power In, Turn On and Turn Off are not of that type, so `UpdateFromInput`
     * hands them straight to [ioStateChanged].
     */
    override fun mainPowerInput(): IoSlot? = inputs[POWER_IN]

    private val moveFrequency = rule(RuleKeys.CONVEYOR_MOVE_FREQUENCY)
    private val moveRandom = moveFrequency * rule(RuleKeys.CONVEYOR_MOVE_RANDOM_FRACTION)
    private val maxStackSizePerMove = rule(RuleKeys.CONVEYOR_MAX_STACK_SIZE_PER_MOVE).toInt()
    private val maxStacksPerTick = rule(RuleKeys.CONVEYOR_MAX_STACKS_PER_TICK).toInt()
    private val containerDepth = rule(RuleKeys.CONTAINER_SOURCE_DEPTH).toInt()

    private val mode: ConveyorMode

    /** `filterItems`, as `RPC_ChangeFilters` keeps them. */
    private val filters: List<ConveyorFilter>

    /** `quickItemFilterLookup`: the first usable filter for each item. */
    private val itemFilters = LinkedHashMap<String, ConveyorFilter>()

    /** `quickItemCategoryLookup`: the first usable filter for each category. */
    private val categoryFilters = LinkedHashMap<String, ConveyorFilter>()

    /** Each filter's first place in the plan's list, which events name it by (§11.7). */
    private val filterIndices = LinkedHashMap<ConveyorFilter, Int>()

    init {
        val settings = spec.element.settings.conveyor ?: ConveyorSettings()
        mode = settings.mode
        filters = keptFilters(settings.filters)
        settings.filters.forEachIndexed { index, filter ->
            filterIndices.getOrPut(filter) { index }
        }
        for (filter in filters) {
            if (!isUsable(filter)) continue
            filter.item?.let { itemFilters.getOrPut(it) { filter } }
            filter.category?.let { categoryFilters.getOrPut(it) { filter } }
        }
    }

    /** Started on by the player before the run: it turns on once powered, as after an outage. */
    private var wasOnWhenPowerLost = spec.element.settings.switchedOn
    private var lastFilterState: Boolean? = null

    /** `Flags.Reserved9`, which lights Filter Pass. */
    private var filterPass = false

    /** `Flags.Reserved10`, which lights Filter Fail. */
    private var filterFail = false
    private val activeBuffers = mutableListOf<ActiveBuffer>()

    /** The last run since the conveyor turned on: what it moved, or why it moved nothing. */
    private var lastRun: ConveyorReading? = null

    /** Max limits logged as reached, until a move under the filter to that destination. */
    private val limitsLogged = LinkedHashSet<LimitKey>()

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as IndustrialConveyor
        wasOnWhenPowerLost = source.wasOnWhenPowerLost
        lastFilterState = source.lastFilterState
        filterPass = source.filterPass
        filterFail = source.filterFail
        activeBuffers.clear()
        source.activeBuffers.mapTo(activeBuffers) { ActiveBuffer(it.filter, it.remaining) }
        lastRun = source.lastRun
        limitsLogged.clear()
        limitsLogged.addAll(source.limitsLogged)
    }

    /** `UpdateHasPower` is empty: only Power In sets the powered flag, in [ioStateChanged]. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {}

    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        super.ioStateChanged(inputAmount, inputSlot)
        if (inputSlot == POWER_IN) {
            val powered = inputAmount >= consumptionAmount() && inputAmount > 0
            if (hasPower && isOn && !powered) wasOnWhenPowerLost = true
            hasPower = powered
            if (!powered) {
                filterPass = false
                filterFail = false
            }
            currentEnergy = inputAmount
            ensureOutputsUpdated = true
            if (inputAmount <= 0 && isOn) setSwitch(false)
            if (inputAmount > 0 && wasOnWhenPowerLost && !isOn) {
                setSwitch(true)
                wasOnWhenPowerLost = false
            }
            markDirty()
        }
        if (inputSlot == TURN_ON && !isOn && inputAmount > 0 && hasPower) setSwitch(true)
        if (inputSlot == TURN_OFF && isOn && inputAmount > 0) setSwitch(false)
    }

    /** Passthrough sends what passes its own draw; Filter Fail and Pass 1 rW while lit. */
    override fun getPassthroughAmount(outputSlot: Int): Int {
        val signal = min(1, getCurrentEnergy())
        return when (outputSlot) {
            FILTER_FAIL -> if (filterFail) signal else 0
            FILTER_PASS -> if (filterPass) signal else 0
            PASSTHROUGH -> getCurrentEnergy()
            else -> 0
        }
    }

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == POWER_IN

    override fun shouldDrainBattery(battery: IoEntity): Boolean = isOn

    /**
     * The last run's moves; without any, the first reason that applies (§11.7): power and On
     * as they are now, then what the last run found.
     */
    override fun conveyorReading(): ConveyorReading {
        val run = lastRun
        if (run != null && run.lastMoved.isNotEmpty()) return run
        val idle = when {
            !hasPower -> ConveyorIdle.NO_POWER
            !isOn -> ConveyorIdle.OFF
            else -> run?.idle
        }
        return ConveyorReading(emptyList(), idle)
    }

    /** `SvSwitch`; the game's menu offers switching on only with power (§11.4). */
    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        if (isOn) setSwitch(false) else if (hasPower) setSwitch(true)
    }

    /** `ScheduleMove`: a move waits for this frame's industrial step (§11.6). */
    override fun onInvoke(method: String) {
        if (method == SCHEDULE_MOVE) host.enqueueIndustrial(this) else super.onInvoke(method)
    }

    override fun runIndustrialJob() = runConveyor()

    /** `SetSwitch`, with `OnFlagsChanged` starting or stopping the moves. */
    private fun setSwitch(wantsOn: Boolean) {
        if (wantsOn == isOn) return
        isOn = wantsOn
        filterFail = false
        filterPass = false
        if (wantsOn && moveFrequency > 0.0) {
            host.invokeRandomized(this, SCHEDULE_MOVE, moveFrequency, moveFrequency, moveRandom)
        } else {
            host.cancelInvoke(this, SCHEDULE_MOVE)
        }
        if (!wantsOn) lastFilterState = null
        ensureOutputsUpdated = true
        activeBuffers.clear()
        lastRun = null
        markDirty()
        host.emit(this, if (wantsOn) SWITCHED_ON else SWITCHED_OFF)
    }

    /** Whether a container lies on the input pipe: the walk `RunConveyor` takes. */
    fun hasSource(): Boolean =
        mutableListOf<ContainerInputOutput>()
            .also { findContainerSource(it, containerDepth, input = true) }
            .isNotEmpty()

    /** Whether a container lies on the output pipe. */
    fun hasDestination(): Boolean =
        mutableListOf<ContainerInputOutput>()
            .also { findContainerSource(it, containerDepth, input = false) }
            .isNotEmpty()

    /** `RunConveyor` (§11.4). */
    private fun runConveyor() {
        if (moveFrequency <= 0.0) return
        // Pipes never change during a run, so the walk is the game's cached one.
        val sources = mutableListOf<ContainerInputOutput>()
        findContainerSource(sources, containerDepth, input = true)
        val destinations = mutableListOf<ContainerInputOutput>()
        findContainerSource(
            destinations,
            containerDepth,
            input = false,
            maxStackSize = maxStackSizePerMove,
        )
        val stops = Stops()
        var hasItems = checkIfAnyInputPassesFilters(sources)
        if ((lastFilterState == null || hasItems != lastFilterState) && !hasItems) {
            updateFilterPassthroughs(hasItems)
        }
        val passList = if (hasItems) passList(sources) else emptyList()
        if (passList.isEmpty()) {
            lastRun = ConveyorReading(emptyList(), idle(sources, destinations, stops))
            return
        }
        stops.matched = true
        val moved = LinkedHashMap<Triple<IoEntity, IoEntity, String>, Int>()
        for (destination in destinations) {
            for (pass in passList) {
                val inserted = move(pass, destination.storage, destinations.size, stops)
                if (inserted <= 0) continue
                val key = Triple(pass.source, destination.storage, pass.item)
                moved[key] = (moved[key] ?: 0) + inserted
                // As decompiled, the stacks-moved count restarts for each stack, so a move
                // counts 1 against the cap: only a cap of 1 stops the destination.
                if (maxStacksPerTick <= 1) break
            }
        }
        if (moved.isEmpty() && stops.limit) hasItems = false
        if (lastFilterState == null || hasItems != lastFilterState) {
            updateFilterPassthroughs(hasItems)
        }
        val byItem = LinkedHashMap<String, Int>()
        for ((key, amount) in moved) {
            val (from, to, item) = key
            host.recordTransfer(ItemTransfer(host.gameSeconds, id, from.id, to.id, item, amount))
            byItem[item] = (byItem[item] ?: 0) + amount
        }
        lastRun = if (byItem.isEmpty()) {
            ConveyorReading(emptyList(), idle(sources, destinations, stops))
        } else {
            ConveyorReading(byItem.map { (item, amount) -> ItemAmount(item, amount) }, null)
        }
    }

    /** Why a powered run moved nothing: the first that applies, in [ConveyorIdle]'s order. */
    private fun idle(
        sources: List<ContainerInputOutput>,
        destinations: List<ContainerInputOutput>,
        stops: Stops,
    ): ConveyorIdle = when {
        sources.isEmpty() -> ConveyorIdle.NO_SOURCE
        destinations.isEmpty() -> ConveyorIdle.NO_DESTINATION
        !stops.matched -> ConveyorIdle.NOTHING_MATCHES
        stops.full -> ConveyorIdle.DESTINATION_FULL
        stops.maxReached -> ConveyorIdle.LIMIT_REACHED
        // Only stacks already in their destination, or held back by Keep or Buffer.
        else -> ConveyorIdle.NOTHING_MATCHES
    }

    /** `LIMIT_REACHED`, once until a move under [filter] to [target] happens (§11.7). */
    private fun limitReached(
        target: IndustrialStorageAdaptor,
        filter: ConveyorFilter,
        stops: Stops,
    ) {
        stops.limit = true
        stops.maxReached = true
        val index = filterIndices[filter] ?: return
        if (limitsLogged.add(LimitKey(target.id, index))) {
            host.emit(this, LIMIT_REACHED, relatedId = target.id, filterIndex = index)
        }
    }

    /**
     * One stack of the pass list into [target], found among [found] destinations; returns what
     * moved, noting in [stops] what stopped it.
     */
    private fun move(
        pass: Pass,
        target: IndustrialStorageAdaptor,
        found: Int,
        stops: Stops,
    ): Int {
        val from = pass.source
        val source = from.container
        val item = pass.item
        // Already in the destination, or moved away whole earlier in this run.
        if (from === target) return 0
        if (source.itemAt(pass.slot) != item || source.entryAt(pass.slot) != pass.entry) return 0
        val into = target.inputSlotRange()
        val destination = target.container
        val stack = source.stackSize(item)
        if (destination.isFull() && (stack == 1 || !destination.hasAnyWithSpace(item))) {
            stops.full = true
            return 0
        }
        // Only Any and All give a stack a filter, so its limits apply only there.
        val filter = pass.filter
        if (filter != null && filter.item != null && filter.maxInDestination > 0 &&
            destination.totalAmount(item, into) >= filter.maxInDestination
        ) {
            limitReached(target, filter, stops)
            return 0
        }
        var amount = min(maxStackSizePerMove, stack) / found
        if (filter != null && filter.keepInSource > 0) {
            if (filter.item == item) {
                val held = source.totalAmount(item, from.outputSlotRange())
                amount = min(amount, held - filter.keepInSource)
            } else if (filter.category != null) {
                // As decompiled: the destination's input range, counted in the source.
                val held = source.totalCategoryAmount(filter.category, into)
                amount = min(amount, held - filter.keepInSource)
            }
            if (amount <= 0) return 0
        }
        val inStack = source.amountAt(pass.slot)
        if (inStack == 1 || (amount <= 0 && inStack > 0)) amount = 1
        if (filter != null && filter.buffer > 0) amount = min(amount, bufferRemaining(filter))
        if (filter != null && filter.maxInDestination > 0) {
            val room = when {
                filter.item == item -> filter.maxInDestination - destination.totalAmount(item, into)
                filter.category != null ->
                    filter.maxInDestination - destination.totalCategoryAmount(filter.category, into)
                else -> null
            }
            if (room != null) amount = min(amount, room)
            // The game's flag either way; only a destination at Max is a reached Max (§11.7).
            if (amount <= 0) {
                if (room != null && room <= 0) {
                    limitReached(target, filter, stops)
                } else {
                    stops.limit = true
                }
            }
        }
        amount = min(inStack, amount)
        if (amount <= 0) return 0
        // QuickIndustrialPreCheck and the move: nothing fits, nothing moves.
        val inserted = destination.insert(item, amount, into)
        if (inserted <= 0) {
            // No slot takes it: the destination refuses the item or has no room left.
            stops.full = true
            return 0
        }
        source.remove(pass.slot, inserted)
        from.onItemsRemoved()
        target.onItemsReceived()
        if (filter != null) {
            deductBufferRemaining(filter, inserted)
            filterIndices[filter]?.let { limitsLogged.remove(LimitKey(target.id, it)) }
        }
        // Both containers' fill may have changed: their watches check it after the frame.
        host.onWatchedChange(from)
        host.onWatchedChange(target)
        return inserted
    }

    /** `filterPassList`: each stack once, in walk and `itemList` order, with its filter. */
    private fun passList(sources: List<ContainerInputOutput>): List<Pass> {
        val listed = HashSet<Pair<IoEntity, Int>>()
        val passes = mutableListOf<Pass>()
        for (input in sources) {
            val storage = input.storage
            val container = storage.container
            for (slot in container.slotsInEntryOrder(storage.outputSlotRange())) {
                if (!listed.add(storage to slot)) continue
                val item = container.itemAt(slot) ?: continue
                val filter = filterHasItem(item)
                val passing = when {
                    filters.isEmpty() -> true
                    mode == ConveyorMode.EXCEPT -> filter == null
                    else -> filter != null
                }
                if (!passing) continue
                val ruling = if (mode == ConveyorMode.EXCEPT) null else filter
                passes += Pass(storage, slot, container.entryAt(slot), item, ruling)
            }
        }
        return passes
    }

    /** `CheckIfAnyInputPassesFilters`, member by member (§11.4). */
    private fun checkIfAnyInputPassesFilters(inputs: List<ContainerInputOutput>): Boolean {
        if (filters.isEmpty()) {
            return inputs.any { input ->
                input.storage.container.slotsInEntryOrder(input.storage.outputSlotRange())
                    .isNotEmpty()
            }
        }
        var passing = 0
        val buffersAtStart = if (mode == ConveyorMode.ALL) activeBuffers.size else 0
        for (filter in filters) {
            var buffered = 0
            var kept = 0
            for (input in inputs) {
                val container = input.storage.container
                for (slot in container.slotsInEntryOrder(input.storage.outputSlotRange())) {
                    val item = container.itemAt(slot) ?: continue
                    var matches = filterMatches(filter, item)
                    if (mode == ConveyorMode.EXCEPT) matches = !matches
                    if (!matches) continue
                    val amount = container.amountAt(slot)
                    if (filter.buffer > 0) {
                        buffered += amount
                        if (bufferRemaining(filter) > 0) {
                            passing++
                            break
                        }
                        if (buffered >= filter.buffer + filter.keepInSource) {
                            if (mode != ConveyorMode.ALL) {
                                activeBuffers += ActiveBuffer(filter, filter.buffer)
                            }
                            passing++
                            break
                        }
                    }
                    if (filter.keepInSource > 0) {
                        kept += amount
                        if (kept > filter.keepInSource + filter.buffer) {
                            passing++
                            break
                        }
                    }
                    if (filter.buffer == 0 && filter.keepInSource == 0) {
                        passing++
                        break
                    }
                }
                if (mode != ConveyorMode.ALL && passing > 0) return true
                if (filter.keepInSource > 0) kept = 0
            }
            if (bufferRemaining(filter) > 0 && buffered == 0) clearBuffer(filter)
        }
        val allPass = passing == filters.size || passing == buffersAtStart
        if (mode == ConveyorMode.ALL && passing > 0 && allPass) {
            if (buffersAtStart == 0) {
                filters.mapTo(activeBuffers) { ActiveBuffer(it, it.buffer) }
            }
            return true
        }
        return false
    }

    /** `UpdateFilterPassthroughs`. */
    private fun updateFilterPassthroughs(hasItems: Boolean) {
        lastFilterState = hasItems
        filterPass = hasItems
        filterFail = !hasItems
        ensureOutputsUpdated = true
        markDirty()
    }

    /** `FilterHasItem`: the first filter for the item, else the first for its category. */
    private fun filterHasItem(item: String): ConveyorFilter? =
        itemFilters[item] ?: category(item)?.let { categoryFilters[it] }

    /** `FilterMatches`; a filter that is not usable matches nothing. */
    private fun filterMatches(filter: ConveyorFilter, item: String): Boolean =
        isUsable(filter) &&
            (filter.item == item || (filter.category != null && filter.category == category(item)))

    /**
     * A filter with both an item and a category, or naming an item the storage lists do not
     * know, matches nothing (§11.4).
     */
    private fun isUsable(filter: ConveyorFilter): Boolean = when {
        filter.item != null -> filter.category == null && filter.item in spec.storage.items
        else -> filter.category != null
    }

    private fun category(item: String): String? = spec.storage.items[item]?.category

    /**
     * `RPC_ChangeFilters`: reads the first entries up to its limit and keeps at most
     * `MAX_FILTER_SIZE`, dropping one with neither item nor category and a repeat.
     */
    private fun keptFilters(entries: List<ConveyorFilter>): List<ConveyorFilter> {
        val maxSize = rule(RuleKeys.CONVEYOR_MAX_FILTER_SIZE).toInt()
        val kept = mutableListOf<ConveyorFilter>()
        for (filter in entries.take(rule(RuleKeys.CONVEYOR_FILTERS_MAX_READ).toInt())) {
            if (kept.size >= maxSize) break
            if ((filter.item != null || filter.category != null) && filter !in kept) {
                kept += filter
            }
        }
        return kept
    }

    /** `GetBufferRemainingForFilter`. */
    private fun bufferRemaining(filter: ConveyorFilter): Int =
        activeBuffers.firstOrNull { it.filter == filter }?.remaining ?: 0

    /** `DeductBufferRemaining`: a buffer that runs out ends. */
    private fun deductBufferRemaining(filter: ConveyorFilter, amount: Int) {
        val buffers = activeBuffers.listIterator(activeBuffers.size)
        while (buffers.hasPrevious()) {
            val buffer = buffers.previous()
            if (buffer.filter != filter) continue
            buffer.remaining -= amount
            if (buffer.remaining <= 0) buffers.remove()
        }
    }

    /** `ClearBufferForFilter`. */
    private fun clearBuffer(filter: ConveyorFilter) {
        activeBuffers.removeAll { it.filter == filter }
    }

    /** `ActiveBufferTransfer`: what a filter's buffer still lets through. */
    private class ActiveBuffer(val filter: ConveyorFilter, var remaining: Int)

    /** What stopped a run's moves, for [idle]. */
    private class Stops {
        /** Something passed the filters. */
        var matched = false

        /** A destination was full or refused an item. */
        var full = false

        /** The game's `flag`: a Max check left a move at nothing, so `hasItems` empties. */
        var limit = false

        /** A destination already held a filter's Max: what the reading and the log report. */
        var maxReached = false
    }

    /** A filter's Max reached in a destination; the filter by its place in the plan's list. */
    private data class LimitKey(val destinationId: String, val filterIndex: Int)

    /** One stack of the pass list: where it was when the run began, and its filter. */
    private class Pass(
        val source: IndustrialStorageAdaptor,
        val slot: Int,
        val entry: Int,
        val item: String,
        val filter: ConveyorFilter?,
    )

    private companion object {
        const val POWER_IN = 1
        const val TURN_ON = 2
        const val TURN_OFF = 3
        const val PASSTHROUGH = 1
        const val FILTER_FAIL = 2
        const val FILTER_PASS = 3
        const val SCHEDULE_MOVE = "ScheduleMove"
    }
}
