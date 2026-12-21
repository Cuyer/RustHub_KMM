package pl.cuyer.rusthub.data.electricity.engine.industrial

import pl.cuyer.rusthub.domain.model.electricity.ContainerRules
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.floor

/** `ItemModCookable`: what a unit becomes and how long it takes at smelt speed 1. */
data class Cookable(val product: String, val cookTime: Double, val amountOfBecome: Double = 1.0)

/** Why a furnace went out on its own (doc §11.9). */
enum class OvenStop { OUT_OF_FUEL, FULL }

/**
 * `BaseOven.Cook` for the furnace a container node sits on (doc §11.9), as the decompiled
 * server build runs it every [COOK_INTERVAL] seconds while the oven is on:
 *
 * - `IncreaseCookTime` shares `delta × smeltSpeed` among every stack in the input slots, so two
 *   stacks cook no faster together than one;
 * - `ItemModCookable.CycleCooking` turns a stack's spent cook time into whole units, carries the
 *   rest over, and stacks the product onto the first same item that stays under its stack size,
 *   else into a free output slot; with no room the oven is full and goes out;
 * - the first burnable item burns `cookingTemperature / 200` fuel a second, and each burnt wood
 *   leaves [charcoalShare] charcoal on average.
 *
 * The game rolls dice for fractional charcoal and products; the planner carries the fractions
 * instead, so a run is the same every time. Wood is the only fuel (`OvenAccept.fuel`).
 */
class Oven(
    private val container: ItemContainer,
    private val slots: OvenSlots,
    private val smeltSpeed: Double,
    private val cookables: Map<String, Cookable>,
    private val woodFuel: Double,
    private val charcoalShare: Double,
) {
    private val cookLeft = DoubleArray(container.capacity)
    private val fuelLeft = DoubleArray(container.capacity)

    /** The stack each slot's cook or fuel state belongs to: a new stack starts afresh. */
    private val stateEntry = IntArray(container.capacity) { NO_ENTRY }
    private var charcoalDue = 0.0
    private val productDue = HashMap<String, Double>()

    private val inputRange: IntRange get() = slots.fuel until slots.fuel + slots.input
    private val outputRange: IntRange
        get() = (slots.fuel + slots.input).let { it until it + slots.output }

    /** `FindBurnable`: the first stack of fuel, in the order the stacks came in. */
    fun burnableSlot(): Int? = container.slotsInEntryOrder(0 until slots.fuel)
        .firstOrNull { container.itemAt(it) in OvenAccept.fuel }

    /**
     * One `Cook(delta)`. [canRunWithNoFuel] is an electric furnace's power. Returns why the oven
     * went out during it, or null while it keeps going.
     */
    fun cook(delta: Double, canRunWithNoFuel: Boolean): OvenStop? {
        val fuel = burnableSlot()
        if (fuel == null && !canRunWithNoFuel) return OvenStop.OUT_OF_FUEL
        var stop = increaseCookTime(delta * smeltSpeed)
        if (fuel != null) {
            refresh(fuel) { fuelLeft[it] = woodFuel }
            fuelLeft[fuel] -= delta * (SMELTING_TEMPERATURE / FUEL_DIVISOR)
            if (fuelLeft[fuel] <= 0.0) stop = consumeFuel(fuel) ?: stop
        }
        return stop
    }

    fun copyFrom(source: Oven) {
        source.cookLeft.copyInto(cookLeft)
        source.fuelLeft.copyInto(fuelLeft)
        source.stateEntry.copyInto(stateEntry)
        charcoalDue = source.charcoalDue
        productDue.clear()
        productDue.putAll(source.productDue)
    }

    private fun increaseCookTime(amount: Double): OvenStop? {
        val cooking = container.slotsInEntryOrder(inputRange)
        if (cooking.isEmpty()) return null
        val delta = amount / cooking.size
        var stop: OvenStop? = null
        for (slot in cooking) stop = cycleCooking(slot, delta) ?: stop
        return stop
    }

    private fun cycleCooking(slot: Int, delta: Double): OvenStop? {
        val item = container.itemAt(slot) ?: return null
        val cookable = cookables[item] ?: return null
        refresh(slot) { cookLeft[it] = cookable.cookTime }
        cookLeft[slot] -= delta
        if (cookLeft[slot] > 0.0) return null
        val over = -cookLeft[slot]
        val units = minOf(
            1 + floor(over / cookable.cookTime).toInt(),
            container.amountAt(slot),
        )
        cookLeft[slot] = cookable.cookTime - over % cookable.cookTime
        container.remove(slot, units)
        val due = (productDue[cookable.product] ?: 0.0) + cookable.amountOfBecome * units
        val made = floor(due).toInt()
        productDue[cookable.product] = due - made
        return if (made > 0 && !place(cookable.product, made)) OvenStop.FULL else null
    }

    /** `ConsumeFuel`: the byproduct first, then one wood less. */
    private fun consumeFuel(slot: Int): OvenStop? {
        charcoalDue += charcoalShare
        val charcoal = floor(charcoalDue).toInt()
        charcoalDue -= charcoal
        val full = charcoal > 0 && !place(CHARCOAL, charcoal)
        fuelLeft[slot] = woodFuel
        container.remove(slot, 1)
        return if (full) OvenStop.FULL else null
    }

    /**
     * Puts [amount] of [item] where the game puts a product: onto stacks of it, then into free
     * output slots. False when some of it found no room; that part is lost, as the game drops it.
     */
    private fun place(item: String, amount: Int): Boolean {
        var left = amount
        while (left > 0) {
            val moved = container.insert(item, left, outputRange)
            if (moved == 0) return false
            left -= moved
        }
        return true
    }

    /** Runs [reset] on [slot] when its stack is not the one its state belongs to. */
    private inline fun refresh(slot: Int, reset: (Int) -> Unit) {
        val entry = container.entryAt(slot)
        if (stateEntry[slot] != entry) {
            stateEntry[slot] = entry
            reset(slot)
        }
    }

    companion object {
        /** `BaseOven.UpdateRate`: the work queue cooks every half second. */
        const val COOK_INTERVAL = 0.5

        /** `TemperatureType.Smelting`, the furnaces' temperature. */
        private const val SMELTING_TEMPERATURE = 1000.0
        private const val FUEL_DIVISOR = 200.0
        private const val NO_ENTRY = -1
        private const val CHARCOAL = "charcoal"

        /** The oven for [kind] over [container], or null for plain storage. */
        fun forContainer(
            kind: ContainerRules?,
            container: ItemContainer,
            rules: ElectricityRules,
        ): Oven? {
            val slots = container.oven ?: return null
            val speed = when (kind) {
                ContainerRules.FURNACE -> RuleKeys.FURNACE_SMELT_SPEED
                ContainerRules.LARGE_FURNACE -> RuleKeys.LARGE_FURNACE_SMELT_SPEED
                ContainerRules.ELECTRIC_FURNACE -> RuleKeys.ELECTRIC_FURNACE_SMELT_SPEED
                ContainerRules.PLAIN, null -> return null
            }
            return Oven(
                container = container,
                slots = slots,
                smeltSpeed = rules.param(speed),
                cookables = mapOf(
                    "metal.ore" to Cookable(
                        "metal.fragments",
                        rules.param(RuleKeys.METAL_ORE_COOK_TIME),
                    ),
                    "sulfur.ore" to Cookable("sulfur", rules.param(RuleKeys.SULFUR_ORE_COOK_TIME)),
                    "hq.metal.ore" to Cookable(
                        "metal.refined",
                        rules.param(RuleKeys.HQ_METAL_ORE_COOK_TIME),
                    ),
                ),
                woodFuel = rules.param(RuleKeys.WOOD_FUEL_AMOUNT),
                charcoalShare = rules.param(RuleKeys.WOOD_CHARCOAL_SHARE),
            )
        }
    }
}
