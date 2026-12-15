package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoSlot
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.round

/**
 * Port of `ElectricBattery` (docs/electricity-planner.md §7.5), for the three rechargeable
 * batteries. Charge is `rustWattSeconds`; [stored] reports it in rW·s.
 */
class ElectricBattery(spec: EntitySpec) : IoEntity(spec) {
    private val maxOutput = rule(RuleKeys.item(spec.component.shortName, "maxOutput")).toInt()
    private val capacity = rule(RuleKeys.item(spec.component.shortName, "maxCapactiySeconds"))
    private val tickSeconds = rule(RuleKeys.BATTERY_TICK_RATE_SECONDS)
    private val historySize = rule(RuleKeys.BATTERY_INPUT_HISTORY_SIZE).toInt()
    private var charge = 0.0
        set(value) {
            if (field == value) return
            field = value
            host.onWatchedChange(this)
        }
    private var activeDrain = 0
    private var lastChargeIn = 0.0
    private var fullyCharged = false
        set(value) {
            if (field == value) return
            field = value
            host.onWatchedChange(this)
        }
    private val inputHistory = ArrayDeque<Int>()

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as ElectricBattery
        charge = source.charge
        activeDrain = source.activeDrain
        lastChargeIn = source.lastChargeIn
        fullyCharged = source.fullyCharged
        inputHistory.clear()
        inputHistory.addAll(source.inputHistory)
    }

    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    override fun maximalPowerOutput(): Int = maxOutput

    override fun getCurrentEnergy(): Int = currentEnergy

    /** `ServerInit` joins `DischargeQueue`, which runs `CheckDischarge` every second. */
    override fun onStart() {
        charge = capacity * spec.element.settings.startLevelPercent.coerceIn(0, 100) / 100
        fullyCharged = isFullCharge()
        val every = rule(RuleKeys.BATTERY_DISCHARGE_CHECK_SECONDS)
        host.invokeRepeating(this, CHECK_DISCHARGE, every, every)
    }

    override fun onInvoke(method: String) = when (method) {
        CHECK_DISCHARGE -> checkDischarge()
        TICK_USAGE -> tickUsage()
        ADD_CHARGE -> addCharge()
        else -> super.onInvoke(method)
    }

    /** `CheckDischarge`. */
    private fun checkDischarge() {
        if (charge < rule(RuleKeys.BATTERY_DISCHARGE_MINIMUM_CHARGE)) {
            setPassthroughOn(false)
            return
        }
        activeDrain = getDrain()
        setPassthroughOn(outputs.any { it.connectedTo != null })
    }

    /** `SetPassthroughOn`: discharging is the On flag, with `TickUsage` every second. */
    private fun setPassthroughOn(wantsOn: Boolean) {
        if (wantsOn == isOn) return
        isOn = wantsOn
        if (isOn) {
            if (!host.isInvoking(this, TICK_USAGE)) {
                host.invokeRepeating(this, TICK_USAGE, tickSeconds, tickSeconds)
            }
        } else {
            host.cancelInvoke(this, TICK_USAGE)
        }
        markDirty()
    }

    /** `TickUsage`: one second of `activeDrain`. */
    private fun tickUsage() {
        val had = charge > 0
        if (charge >= rule(RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE)) {
            charge -= tickSeconds * activeDrain
        }
        if (charge <= 0) charge = 0.0
        chargeChanged()
        if (had != charge > 0) markDirty()
    }

    /** `GetDrain`: what the consumers behind the outputs want, up to the maximum output. */
    private fun getDrain(): Int {
        val connected = LinkedHashSet<Pair<IoEntity, Int>>()
        outputs.getOrNull(0)?.let { collect(it, connected) }
        var auxDrain = 0
        if (fullyCharged) {
            val aux = LinkedHashSet<Pair<IoEntity, Int>>()
            outputs.getOrNull(1)?.let { collect(it, aux) }
            val cap = rule(RuleKeys.BATTERY_FULL_CHARGE_OUTPUT).toInt()
            for ((entity, input) in aux) {
                if (!entity.shouldDrainBattery(this)) continue
                auxDrain += entity.desiredPower(input)
                if (auxDrain >= cap) {
                    auxDrain = cap
                    break
                }
            }
        }
        var drain = auxDrain
        for ((entity, input) in connected) {
            if (!entity.shouldDrainBattery(this)) continue
            drain += entity.desiredPower(input)
            if (drain >= maxOutput) {
                drain = maxOutput
                break
            }
        }
        return drain
    }

    private fun collect(output: IoSlot, into: MutableSet<Pair<IoEntity, Int>>) {
        val target = output.connectedTo ?: return
        if (target.wantsPower(output.connectedToSlot)) {
            addConnectedRecursive(target, output.connectedToSlot, into)
        } else {
            into += target to output.connectedToSlot
        }
    }

    /** `AddConnectedRecursive`. */
    private fun addConnectedRecursive(
        root: IoEntity,
        inputIndex: Int,
        into: MutableSet<Pair<IoEntity, Int>>,
    ) {
        into += root to inputIndex
        if (!root.wantsPassthroughPower()) return
        root.outputs.forEachIndexed { index, slot ->
            if (!root.allowDrainFrom(index) || slot.kind != IoKind.ELECTRIC) return@forEachIndexed
            val next = slot.connectedTo ?: return@forEachIndexed
            if (next to slot.connectedToSlot !in into && next.wantsPower(slot.connectedToSlot)) {
                addConnectedRecursive(next, slot.connectedToSlot, into)
            }
        }
    }

    /** `DesiredPower`: nothing once full, else the input up to four times the output. */
    override fun desiredPower(inputIndex: Int): Int {
        if (charge >= capacity) return 0
        if (isFlickering()) return inputHistory.maxOrNull() ?: 0
        val ratio = rule(RuleKeys.BATTERY_MAXIMUM_INBOUND_ENERGY_RATIO)
        return min(currentEnergy, floor(maxOutput * ratio).toInt())
    }

    override fun wantsPower(inputIndex: Int): Boolean = charge < capacity

    /** `IOStateChanged`: a powered input starts `AddCharge` every second, a dead one stops it. */
    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        super.ioStateChanged(inputAmount, inputSlot)
        if (isFlickering()) {
            if (inputHistory.size >= historySize) inputHistory.removeFirst()
            inputHistory.addLast(inputAmount)
        }
        if (inputSlot != 0) return
        if (!hasPower && !isFlickering()) {
            host.cancelInvoke(this, ADD_CHARGE)
            lastChargeIn = 0.0
        } else if (!host.isInvoking(this, ADD_CHARGE)) {
            host.invokeRepeating(this, ADD_CHARGE, tickSeconds, tickSeconds)
        }
    }

    /** `AddCharge`: a quarter of what comes in. */
    private fun addCharge() {
        val input = if (isFlickering()) inputHistory.maxOrNull() ?: 0 else currentEnergy
        val added = min(input, desiredPower(0)) * tickSeconds *
            rule(RuleKeys.BATTERY_CHARGE_RATIO)
        lastChargeIn = added
        if (added <= 0) return
        charge = (charge + added).coerceIn(0.0, capacity)
        chargeChanged()
    }

    /** `ChargeChanged`'s full flag, which drives the Fully Charged output. */
    private fun chargeChanged() {
        val full = isFullCharge()
        if (full && !fullyCharged) {
            fullyCharged = true
            markDirtyForceUpdateOutputs()
        } else if (!full && fullyCharged && (activeDrain > lastChargeIn || lastChargeIn == 0.0)) {
            fullyCharged = false
            markDirtyForceUpdateOutputs()
        }
    }

    /** `RoundToInt(rustWattSeconds / 60) >= maxCapactiySeconds / 60`, rounding half to even. */
    private fun isFullCharge(): Boolean {
        val unit = rule(RuleKeys.BATTERY_FULL_CHARGE_ROUNDING_SECONDS)
        return round(charge / unit) >= capacity / unit
    }

    /** Power Output carries the maximum while discharging; Fully Charged a signal when full. */
    override fun getPassthroughAmount(outputSlot: Int): Int = when (outputSlot) {
        0 -> if (isOn && charge >= rule(RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE)) maxOutput else 0
        1 -> if (fullyCharged) rule(RuleKeys.BATTERY_FULL_CHARGE_OUTPUT).toInt() else 0
        else -> 0
    }

    /**
     * 100 while the game's full flag is set, 0 once too low to discharge, otherwise the share
     * of the capacity held between them; so `FULL` and `EMPTY` fall where the game's do.
     */
    override fun levelPercent(): Int = when {
        fullyCharged -> 100
        charge < rule(RuleKeys.BATTERY_DISCHARGE_MINIMUM_CHARGE) -> 0
        else -> floor(charge * 100 / capacity).toInt().coerceIn(1, 99)
    }

    override fun stored(): Int = floor(charge).toInt()

    /** The charge in rW·s, unrounded, for the plan's total level ([stored] floors it). */
    val chargeWattSeconds: Double get() = charge

    /** `maxCapactiySeconds`: what a full battery holds, in rW·s. */
    val capacityWattSeconds: Double get() = capacity

    private companion object {
        const val CHECK_DISCHARGE = "CheckDischarge"
        const val TICK_USAGE = "TickUsage"
        const val ADD_CHARGE = "AddCharge"
    }
}
