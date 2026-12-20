package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoSlot
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.data.electricity.engine.industrial.ItemContainer
import pl.cuyer.rusthub.data.electricity.engine.industrial.OvenSlots
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SlotStack

/** The container node (doc §11.2): IndustrialStorageAdaptor over the container it sits on. */
class IndustrialStorageAdaptor(spec: EntitySpec) : IoEntity(spec) {

    /**
     * Power In. `ioType` is Industrial, the row's first port (§11.2), which has no main power
     * input of its own.
     */
    override fun mainPowerInput(): IoSlot? = inputs[POWER_IN]

    /**
     * `IOStateChanged`: Power In is not of `ioType`, so `UpdateFromInput` hands it here. The game
     * keeps it in `cachedPassthroughPower` and returns that less its draw from `GetCurrentEnergy`;
     * the energy field holds it here, which reads the same.
     */
    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        super.ioStateChanged(inputAmount, inputSlot)
        if (inputSlot == POWER_IN) {
            currentEnergy = inputAmount
            updateHasPower(inputAmount, inputSlot)
            markDirtyForceUpdateOutputs()
        }
    }

    val container = ItemContainer(
        capacity = spec.storage.containers[spec.component.shortName]?.slots ?: 0,
        oven = ovenSlots(),
        items = spec.storage.items,
    ).apply { load(spec.element.settings.contents) }

    /** IIndustrialStorage.InputSlotRange: where conveyors put items. */
    fun inputSlotRange(): IntRange {
        val oven = container.oven ?: return 0 until container.capacity
        return 0 until minOf(oven.fuel + oven.input, container.capacity)
    }

    /** IIndustrialStorage.OutputSlotRange: where conveyors take items from. */
    fun outputSlotRange(): IntRange {
        val oven = container.oven ?: return 0 until container.capacity
        val start = oven.fuel + oven.input
        return start until minOf(start + oven.output, container.capacity)
    }

    /** How many of its slots hold a stack (§11.7): the watch logs FULL and EMPTY from it. */
    override fun levelPercent(): Int = container.fillPercent()

    override fun contents(): List<SlotStack> = container.stacks()

    /** `GetPassthroughAmount`: everything past its own draw, on every output, undivided. */
    override fun getPassthroughAmount(outputSlot: Int): Int = getCurrentEnergy()

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        container.copyFrom((source as IndustrialStorageAdaptor).container)
    }

    private fun ovenSlots(): OvenSlots? =
        when (IndustrialParts.containers[spec.component.shortName]) {
            ContainerRules.FURNACE -> OvenSlots(
                fuel = rule(RuleKeys.FURNACE_FUEL_SLOTS).toInt(),
                input = rule(RuleKeys.FURNACE_INPUT_SLOTS).toInt(),
                output = rule(RuleKeys.FURNACE_OUTPUT_SLOTS).toInt(),
            )
            ContainerRules.LARGE_FURNACE -> OvenSlots(
                fuel = rule(RuleKeys.LARGE_FURNACE_FUEL_SLOTS).toInt(),
                input = rule(RuleKeys.LARGE_FURNACE_INPUT_SLOTS).toInt(),
                output = rule(RuleKeys.LARGE_FURNACE_OUTPUT_SLOTS).toInt(),
            )
            ContainerRules.PLAIN, null -> null
        }

    private companion object {
        /** Power In, slot 1 as in the game. */
        const val POWER_IN = 1
    }
}
