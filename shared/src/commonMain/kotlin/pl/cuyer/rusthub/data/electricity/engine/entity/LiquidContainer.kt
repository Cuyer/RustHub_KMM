package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoSlot
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.math.min

/**
 * Port of the game's `LiquidContainer` (docs/electricity-planner.md §7.35): one slot of `water`
 * or `water.salt` that signals what it holds, feeds the drains below it and, with
 * `autofillOutputs`, pushes water into the containers below it. The Hitch & Trough's water
 * store builds as this too.
 */
open class LiquidContainer(spec: EntitySpec) : IoEntity(spec) {

    private val shortName = spec.component.shortName
    val maxStackSize = rule(RuleKeys.item(shortName, "maxStackSize")).toInt()
    private val maxOutputFlow = rule(RuleKeys.item(shortName, "maxOutputFlow")).toInt()
    private val autofillOutputs = rule(RuleKeys.item(shortName, "autofillOutputs")) != 0.0
    private val autofillTickRate = rule(RuleKeys.LIQUID_AUTOFILL_TICK_RATE)
    private val autofillTickAmount = rule(RuleKeys.LIQUID_AUTOFILL_TICK_AMOUNT).toInt()
    private val maxPushTargets = rule(RuleKeys.LIQUID_MAX_PUSH_TARGETS).toInt()
    private val leaveWaterBehind = rule(RuleKeys.WATER_CONTAINERS_LEAVE_WATER_BEHIND) != 0.0
    private val fps = rule(RuleKeys.FRAMES_PER_SECOND)
    private val transferStartFrames = rule(RuleKeys.LIQUID_TRANSFER_START_SECONDS) * fps
    private val drainUpdateFrames = rule(RuleKeys.LIQUID_DRAIN_UPDATE_SECONDS) * fps
    private val recheckSeconds = rule(RuleKeys.LIQUID_RECHECK_SECONDS)
    private val deductFuelSeconds = rule(RuleKeys.LIQUID_DEDUCT_FUEL_SECONDS)
    protected val backtracking = rule(RuleKeys.BACKTRACKING).toInt()

    /** The liquid in the slot; null while it is empty. */
    var liquid: WaterSource? = null
        private set

    /** How much of it, in ml. */
    var amount: Int = 0
        private set(value) {
            if (field == value) return
            field = value
            host.onWatchedChange(this)
        }

    private var currentDrainAmount = 0
    private val connectedList = LinkedHashSet<IoEntity>()
    private val pushTargets = LinkedHashSet<LiquidContainer>()
    private var waterTransferStartFrame = Double.NEGATIVE_INFINITY
    private var lastOutputDrainUpdate = Long.MIN_VALUE / 2
    private var consideredConnectedTo: IoEntity? = null

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as LiquidContainer
        liquid = source.liquid
        amount = source.amount
        currentDrainAmount = source.currentDrainAmount
        connectedList.clear()
        source.connectedList.mapTo(connectedList) { parts[it] }
        pushTargets.clear()
        source.pushTargets.mapTo(pushTargets) { parts[it] }
        waterTransferStartFrame = source.waterTransferStartFrame
        lastOutputDrainUpdate = source.lastOutputDrainUpdate
        consideredConnectedTo = source.consideredConnectedTo?.let { parts[it] }
    }

    override val isWaterSource: Boolean get() = hasLiquidItem()

    /** A store, not a consumer: no power events, and its input is optional (§3.11). */
    override val logsPower: Boolean get() = false

    override val blockFluidDraining: Boolean get() = true

    override fun isRootEntity(): Boolean = true

    /** `SetConnectedTo`: [entity] is never one of this container's push targets (§7.40). */
    fun setConnectedTo(entity: IoEntity) {
        consideredConnectedTo = entity
    }

    override fun considerConnectedTo(entity: IoEntity): Boolean = entity === consideredConnectedTo

    /**
     * Holds its start level of its water source, poured in as the run starts: On, pushing from
     * 10 s, its signal out with the other roots (§7.35).
     */
    override fun onStart() {
        val percent = spec.element.settings.startLevelPercent.coerceIn(0, 100)
        val start = (maxStackSize.toLong() * percent / 100).toInt()
        if (start > 0) {
            liquid = spec.element.settings.waterSource ?: WaterSource.FRESH
            amount = start
            isOn = true
            waterTransferStartFrame = host.frame + transferStartFrames
        }
        if (autofillOutputs && hasLiquidItem()) updatePushLiquidTargets()
    }

    fun hasLiquidItem(): Boolean = liquid != null

    override fun getCurrentEnergy(): Int = clamp(amount, 0, maxOutputFlow)

    override fun calculateCurrentEnergy(inputAmount: Int, inputSlot: Int): Int = when {
        hasLiquidItem() -> getCurrentEnergy()
        else -> super.calculateCurrentEnergy(inputAmount, inputSlot)
    }

    /** 100 only when full and 0 only when empty, so `FULL` and `EMPTY` fall where they do. */
    override fun levelPercent(): Int = when {
        amount <= 0 -> 0
        amount >= maxStackSize -> 100
        else -> (amount.toLong() * 100 / maxStackSize).toInt().coerceIn(1, 99)
    }

    override fun stored(): Int = amount

    override fun updateOutputs() {
        super.updateOutputs()
        if ((host.frame - lastOutputDrainUpdate).toDouble() < drainUpdateFrames - EPSILON) return
        lastOutputDrainUpdate = host.frame
        updateDrainAmount()
        host.invoke(this, UPDATE_DRAIN_AMOUNT, recheckSeconds)
    }

    override fun onInvoke(method: String) {
        when (method) {
            UPDATE_DRAIN_AMOUNT -> updateDrainAmount()
            DEDUCT_FUEL -> deductFuel()
            UPDATE_PUSH_LIQUID_TARGETS -> updatePushLiquidTargets()
            PUSH_LIQUID -> pushLiquidThroughOutputs()
            else -> super.onInvoke(method)
        }
    }

    override fun onCircuitChanged(forceUpdate: Boolean) {
        super.onCircuitChanged(forceUpdate)
        updateDrainAmount()
        host.invoke(this, UPDATE_DRAIN_AMOUNT, recheckSeconds)
        if (autofillOutputs && hasLiquidItem()) {
            host.invoke(this, UPDATE_PUSH_LIQUID_TARGETS, recheckSeconds)
        }
    }

    /**
     * `ItemContainer.AddItem`: tops the held liquid up to the size, or fills the empty slot up
     * to it. The rest is lost, and so is a liquid other than the one held.
     */
    internal fun addItem(water: WaterSource, count: Int) {
        if (count <= 0) return
        when (liquid) {
            water -> amount += min(count, (maxStackSize - amount).coerceAtLeast(0))
            null -> {
                val kept = min(count, maxStackSize)
                if (kept <= 0) return
                liquid = water
                amount = kept
                onItemAddedOrRemoved(added = true)
            }
            else -> Unit
        }
    }

    /** `ItemContainer.GetAmount`: how much of [water] the slot holds. */
    fun amountOf(water: WaterSource): Int = if (liquid == water) amount else 0

    /**
     * `OnItemAddedOrRemoved`: water arrived in the empty slot, or the slot emptied. A top-up
     * only dirties the inventory, which the IO does not hear.
     */
    protected open fun onItemAddedOrRemoved(added: Boolean) {
        isOn = amount > 0
        markDirtyForceUpdateOutputs()
        host.invoke(this, UPDATE_DRAIN_AMOUNT, recheckSeconds)
        if (connectedList.isNotEmpty()) {
            val walk = host.nextRootWalk()
            connectedList.toList().forEach { it.sendChangedToRootRecursive(true, walk) }
        }
        if (hasLiquidItem() && autofillOutputs) {
            host.invoke(this, UPDATE_PUSH_LIQUID_TARGETS, recheckSeconds)
        }
        if (added) waterTransferStartFrame = host.frame + transferStartFrames
    }

    /** `Item.UseItem`: takes [count] from the held liquid and removes the item at 0. */
    protected fun useItem(count: Int) {
        if (count <= 0 || !hasLiquidItem()) return
        amount -= count
        if (amount <= 0) removeItem()
    }

    /** `Item.Remove`: the planner takes the emptied item out at once (§7.35). */
    private fun removeItem() {
        amount = 0
        liquid = null
        onItemAddedOrRemoved(added = false)
    }

    private fun clearDrains() {
        connectedList.forEach { it.setFuelType(null, null) }
        connectedList.clear()
    }

    /** `UpdateDrainAmount`: what the drains below take each second, up to the output flow. */
    private fun updateDrainAmount() {
        clearDrains()
        var total = 0
        val held = liquid
        if (held != null) {
            val checked = LinkedHashSet<IoEntity>()
            for (slot in outputs) {
                val target = fluidTarget(slot) ?: continue
                total += calculateDrain(target, backtracking * 2, this, held, checked)
            }
        }
        currentDrainAmount = clamp(total, 0, maxOutputFlow)
        val deducting = host.isInvoking(this, DEDUCT_FUEL)
        if (currentDrainAmount <= 0 && deducting) {
            host.cancelInvoke(this, DEDUCT_FUEL)
        } else if (currentDrainAmount > 0 && !deducting) {
            host.invokeRepeating(this, DEDUCT_FUEL, 0.0, deductFuelSeconds)
        }
    }

    /** `CalculateDrain`: what [entity] and everything it lets water through to draw. */
    private fun calculateDrain(
        entity: IoEntity,
        depth: Int,
        lastEntity: IoEntity,
        held: WaterSource,
        checked: MutableSet<IoEntity>,
    ): Int {
        if (entity === this || depth <= 0 || entity is LiquidContainer || !checked.add(entity)) {
            return 0
        }
        var total = 0
        if (!entity.blockFluidDraining && entity.isOn) {
            total += entity.desiredPower()
            entity.setFuelType(held, this)
            connectedList += entity
        }
        if (!entity.allowLiquidPassthrough(lastEntity)) return total
        for (slot in entity.outputs) {
            val next = fluidTarget(slot) ?: continue
            if (next !== entity) total += calculateDrain(next, depth - 1, entity, held, checked)
        }
        return total
    }

    /** `DeductFuel`. */
    private fun deductFuel() {
        useItem(currentDrainAmount)
    }

    /** `UpdatePushLiquidTargets`: up to 12 containers below that take this liquid. */
    private fun updatePushLiquidTargets() {
        pushTargets.clear()
        if (!hasLiquidItem() || isConnectedTo(this, backtracking * 2, defaultReturn = false)) return
        val checked = LinkedHashSet<IoEntity>()
        for (slot in outputs) {
            val target = fluidTarget(slot) ?: continue
            checkPushLiquid(target, backtracking * 4, checked)
        }
        if (pushTargets.isNotEmpty()) {
            host.invokeRepeating(this, PUSH_LIQUID, 0.0, autofillTickRate)
        }
    }

    /**
     * `CheckPushLiquid`: stops at the first container on each path; every container takes
     * both liquids (`CanAcceptItem`, §7.35).
     */
    private fun checkPushLiquid(connected: IoEntity, depth: Int, checked: MutableSet<IoEntity>) {
        if (depth <= 0 || amount <= 0) return
        if (!connected.allowLiquidPassthrough(this) || connected === this ||
            considerConnectedTo(connected)
        ) {
            return
        }
        if (connected is LiquidContainer && connected !in pushTargets) {
            pushTargets += connected
            return
        }
        for (slot in connected.outputs) {
            val next = slot.connectedTo ?: continue
            if (next === this || next.inputs[slot.connectedToSlot].kind != IoKind.FLUID) continue
            if (!checked.add(next) || !next.allowLiquidPassthrough(this)) continue
            checkPushLiquid(next, depth - 1, checked)
            if (pushTargets.size >= maxPushTargets) break
        }
    }

    /** `PushLiquidThroughOutputs`. */
    private fun pushLiquidThroughOutputs() {
        if (host.frame < waterTransferStartFrame - EPSILON) return
        val held = liquid
        if (held == null) {
            host.cancelInvoke(this, PUSH_LIQUID)
            return
        }
        if (pushTargets.isNotEmpty()) {
            var share = clamp(autofillTickAmount, 0, amount) / pushTargets.size
            if (share == 0 && amount > 0) share = amount
            if (leaveWaterBehind && share == amount) share--
            if (share == 0) return
            for (target in pushTargets) {
                if (target.liquid != null && target.liquid != held) continue
                val room = (target.maxStackSize - target.amountOf(held)).coerceAtLeast(0)
                val moved = clamp(share, 0, room)
                target.addItem(held, moved)
                amount -= moved
                if (amount <= 0) break
            }
        }
        if (amount <= 0 || pushTargets.isEmpty()) {
            if (amount <= 0) removeItem()
            host.cancelInvoke(this, PUSH_LIQUID)
        }
    }

    /** What water output [slot] feeds, when its wire ends in a water input. */
    protected fun fluidTarget(slot: IoSlot): IoEntity? {
        if (slot.kind != IoKind.FLUID) return null
        val target = slot.connectedTo ?: return null
        return target.takeIf { it.inputs[slot.connectedToSlot].kind == IoKind.FLUID }
    }

    companion object {
        private const val UPDATE_DRAIN_AMOUNT = "UpdateDrainAmount"
        private const val DEDUCT_FUEL = "DeductFuel"
        private const val UPDATE_PUSH_LIQUID_TARGETS = "UpdatePushLiquidTargets"
        private const val PUSH_LIQUID = "PushLiquidThroughOutputs"
        private const val EPSILON = 1e-9
    }
}
