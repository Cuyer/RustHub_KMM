package pl.cuyer.rusthub.data.electricity.engine.industrial

import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/** BaseOven's fuelSlots, inputSlots and outputSlots (doc §11.1). */
data class OvenSlots(val fuel: Int, val input: Int, val output: Int)

/** A furnace's slot split from [rules] (doc §11.1); null for plain storage. */
fun ovenSlotsFor(kind: ContainerRules?, rules: ElectricityRules): OvenSlots? = when (kind) {
    ContainerRules.FURNACE -> OvenSlots(
        fuel = rules.param(RuleKeys.FURNACE_FUEL_SLOTS).toInt(),
        input = rules.param(RuleKeys.FURNACE_INPUT_SLOTS).toInt(),
        output = rules.param(RuleKeys.FURNACE_OUTPUT_SLOTS).toInt(),
    )
    ContainerRules.LARGE_FURNACE -> OvenSlots(
        fuel = rules.param(RuleKeys.LARGE_FURNACE_FUEL_SLOTS).toInt(),
        input = rules.param(RuleKeys.LARGE_FURNACE_INPUT_SLOTS).toInt(),
        output = rules.param(RuleKeys.LARGE_FURNACE_OUTPUT_SLOTS).toInt(),
    )
    ContainerRules.ELECTRIC_FURNACE -> OvenSlots(
        fuel = 0,
        input = rules.param(RuleKeys.ELECTRIC_FURNACE_INPUT_SLOTS).toInt(),
        output = rules.param(RuleKeys.ELECTRIC_FURNACE_OUTPUT_SLOTS).toInt(),
    )
    ContainerRules.PLAIN, null -> null
}

/** ItemContainer and Item.MoveToContainer for one container (doc §11.1). */
class ItemContainer(
    val capacity: Int,
    /** Null for plain storage. */
    val oven: OvenSlots?,
    private val items: Map<String, StorageItem>,
) {
    private val slotItem = arrayOfNulls<String>(capacity)
    private val slotAmount = IntArray(capacity)

    /** When each stack entered: the game's `itemList` order, which picks the stack to top up. */
    private val slotEntry = IntArray(capacity)
    private var nextEntry = 0

    var usedSlots: Int = 0
        private set

    /** The item's stack size; 1 when the item list does not know it. */
    fun stackSize(item: String): Int = items[item]?.stackSize?.coerceAtLeast(1) ?: 1

    /** BaseOven.GetAllowedSlots for ovens, every slot for plain storage; null = refused. */
    fun allowedSlots(item: String): IntRange? {
        val oven = oven ?: return (0 until capacity).takeUnless { it.isEmpty() }
        val inputStart = oven.fuel
        val outputStart = inputStart + oven.input
        val range = when (item) {
            in OvenAccept.fuel -> 0 until oven.fuel
            in OvenAccept.output -> outputStart until outputStart + oven.output
            in OvenAccept.input -> inputStart until outputStart
            else -> return null
        }
        return (range.first..minOf(range.last, capacity - 1)).takeUnless { it.isEmpty() }
    }

    /**
     * One conveyor insert: tops up the item's first partial stack in [range], or else puts up
     * to a stack into the first free slot there that takes the item. Returns what moved; the
     * rest stays with the caller.
     */
    fun insert(item: String, amount: Int, range: IntRange): Int {
        if (amount <= 0) return 0
        val allowed = allowedSlots(item) ?: return 0
        val first = maxOf(range.first, allowed.first)
        val last = minOf(range.last, allowed.last)
        if (first > last) return 0
        val stack = stackSize(item)
        var partial = -1
        for (slot in first..last) {
            if (slotItem[slot] == item && slotAmount[slot] < stack &&
                (partial == -1 || slotEntry[slot] < slotEntry[partial])
            ) {
                partial = slot
            }
        }
        if (partial != -1) {
            val moved = minOf(amount, stack - slotAmount[partial])
            slotAmount[partial] += moved
            return moved
        }
        for (slot in first..last) {
            if (slotItem[slot] == null) {
                val moved = minOf(amount, stack)
                place(slot, item, moved)
                return moved
            }
        }
        return 0
    }

    /** The item in [slot], or null. */
    fun itemAt(slot: Int): String? = slotItem.getOrNull(slot)

    fun amountAt(slot: Int): Int = if (slot in 0 until capacity) slotAmount[slot] else 0

    /** When the stack in [slot] entered: a later stack in the same slot has a later entry. */
    fun entryAt(slot: Int): Int = if (slot in 0 until capacity) slotEntry[slot] else -1

    /** The slots in [range] that hold a stack, in `itemList` order: the order they entered. */
    fun slotsInEntryOrder(range: IntRange): List<Int> =
        range.filter { itemAt(it) != null }.sortedBy { slotEntry[it] }

    /** `IsFull`: every slot holds a stack. */
    fun isFull(): Boolean = usedSlots >= capacity

    /** `HasAnyWithSpace`: a stack of [item] below its stack size anywhere in the container. */
    fun hasAnyWithSpace(item: String): Boolean {
        val stack = stackSize(item)
        return (0 until capacity).any { slotItem[it] == item && slotAmount[it] in 1 until stack }
    }

    /** `GetTotalItemAmount`: how much of [item] the slots in [range] hold. */
    fun totalAmount(item: String, range: IntRange): Int =
        range.sumOf { if (itemAt(it) == item) slotAmount[it] else 0 }

    /** `GetTotalCategoryAmount`: how much of [category] the slots in [range] hold. */
    fun totalCategoryAmount(category: String, range: IntRange): Int = range.sumOf { slot ->
        val item = itemAt(slot)
        if (item != null && category(item) == category) slotAmount[slot] else 0
    }

    /** The item's `ItemCategory`, from the storage lists; null when they do not know it. */
    fun category(item: String): String? = items[item]?.category

    /** Takes up to [amount] from [slot]; returns what was taken. */
    fun remove(slot: Int, amount: Int): Int {
        if (slot !in 0 until capacity || amount <= 0 || slotItem[slot] == null) return 0
        val taken = minOf(amount, slotAmount[slot])
        slotAmount[slot] -= taken
        if (slotAmount[slot] == 0) {
            slotItem[slot] = null
            usedSlots--
        }
        return taken
    }

    fun stacks(): List<SlotStack> = (0 until capacity).mapNotNull { slot ->
        slotItem[slot]?.let { SlotStack(slot, it, slotAmount[slot]) }
    }

    fun fillPercent(): Int = if (capacity == 0) 0 else usedSlots * 100 / capacity

    /** Start contents, with doc §11.1's skip and clamp rules. */
    fun load(start: List<SlotStack>) {
        clear()
        for (stack in start) {
            if (stack.slot !in 0 until capacity || slotItem[stack.slot] != null) continue
            if (stack.amount <= 0) continue
            val allowed = allowedSlots(stack.item) ?: continue
            if (stack.slot !in allowed) continue
            place(stack.slot, stack.item, minOf(stack.amount, stackSize(stack.item)))
        }
    }

    fun copyFrom(source: ItemContainer) {
        source.slotItem.copyInto(slotItem)
        source.slotAmount.copyInto(slotAmount)
        source.slotEntry.copyInto(slotEntry)
        nextEntry = source.nextEntry
        usedSlots = source.usedSlots
    }

    private fun place(slot: Int, item: String, amount: Int) {
        slotItem[slot] = item
        slotAmount[slot] = amount
        slotEntry[slot] = nextEntry++
        usedSlots++
    }

    private fun clear() {
        slotItem.fill(null)
        slotAmount.fill(0)
        usedSlots = 0
    }
}
