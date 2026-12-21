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
import pl.cuyer.rusthub.data.electricity.engine.industrial.ovenSlotsFor
import pl.cuyer.rusthub.data.electricity.engine.industrial.Oven
import pl.cuyer.rusthub.data.electricity.engine.industrial.OvenStop
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.IoKind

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

    private val kind = IndustrialParts.containers[spec.component.shortName]

    val container = ItemContainer(
        capacity = spec.storage.containers[spec.component.shortName]?.slots ?: 0,
        oven = ovenSlots(),
        items = spec.storage.items,
    ).apply { load(spec.element.settings.contents) }

    /** The furnace under the adaptor, or null for plain storage (doc §11.9). */
    private val oven = Oven.forContainer(kind, container, spec.rules)
    private val electric = kind == ContainerRules.ELECTRIC_FURNACE

    /** `IsOn`: the furnace is cooking. The base state, so readings and copies carry it. */
    val ovenOn: Boolean get() = isOn

    /** An electric furnace that ran out of room waits for a stack to leave (`PauseCooking`). */
    private var paused = false

    /** Moving items needs no power (§11.2); an electric furnace smelts only on its 3 rW. */
    val needsPower: Boolean get() = electric

    override val logsFull: Boolean get() = oven == null

    /** A wood furnace that went out on its own: it needs a player to light it again. */
    private var wentOut = false

    /**
     * A furnace the plan lights is lit by its player as soon as it first has wood
     * (`StartCooking` needs a burnable), at the start or when a conveyor brings it; one that
     * went out stays out. An electric one waits for its power.
     */
    override fun onStart() {
        super.onStart()
        lightIfReady()
    }

    /** A conveyor put items in: the first wood lights a lit furnace. */
    fun onItemsReceived() = lightIfReady()

    private fun lightIfReady() {
        val oven = oven ?: return
        if (electric || ovenOn || wentOut || !spec.element.settings.switchedOn) return
        if (oven.burnableSlot() != null) startCooking()
    }

    /** `ElectricFurnaceIO.UpdateHasPower`: power starts the electric furnace, none stops it. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        if (!electric || oven == null) return
        if (hasPower && !ovenOn) startCooking() else if (!hasPower && ovenOn) stopCooking(null)
    }

    /**
     * `ElectricFurnaceIO` is an Electric part, so its draw drains a battery like any
     * consumer's; a box's adaptor is Industrial and never does.
     */
    override fun shouldDrainBattery(battery: IoEntity): Boolean =
        if (electric) battery.ioType == IoKind.ELECTRIC else super.shouldDrainBattery(battery)

    override fun onInvoke(method: String) {
        if (method != COOK) return super.onInvoke(method)
        if (paused) return
        val stop = oven?.cook(Oven.COOK_INTERVAL, canRunWithNoFuel = electric && hasPower) ?: return
        if (electric && stop == OvenStop.FULL) {
            paused = true
            host.emit(this, SimulationEventType.FULL, null, null)
        } else {
            stopCooking(stop)
        }
    }

    /** `OnItemAddedOrRemoved`: a stack that left makes room, and a paused furnace goes on. */
    fun onItemsRemoved() {
        paused = false
    }

    private fun startCooking() {
        isOn = true
        host.invokeRepeating(this, COOK, Oven.COOK_INTERVAL, Oven.COOK_INTERVAL)
    }

    /** `StopCooking`: a wood furnace that went out stays out until a player lights it again. */
    private fun stopCooking(reason: OvenStop?) {
        isOn = false
        if (reason != null) wentOut = true
        host.cancelInvoke(this, COOK)
        when (reason) {
            OvenStop.OUT_OF_FUEL -> host.emit(this, SimulationEventType.OUT_OF_FUEL, null, null)
            OvenStop.FULL -> host.emit(this, SimulationEventType.OVEN_FULL, null, null)
            null -> Unit
        }
    }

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
        val twin = source as IndustrialStorageAdaptor
        container.copyFrom(twin.container)
        paused = twin.paused
        wentOut = twin.wentOut
        twin.oven?.let { oven?.copyFrom(it) }
    }

    private fun ovenSlots(): OvenSlots? =
        ovenSlotsFor(IndustrialParts.containers[spec.component.shortName], spec.rules)

    private companion object {
        /** Power In, slot 1 as in the game. */
        const val POWER_IN = 1
        const val COOK = "Cook"
    }
}
