package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.math.ceil

/**
 * Port of the game's `WaterCatcher` (docs/electricity-planner.md §7.36): a [LiquidContainer]
 * that makes fresh water once a minute, much more while it rains, and hands it to the last
 * container below it with room.
 */
class WaterCatcher(spec: EntitySpec) : LiquidContainer(spec) {

    private val collectInterval = rule(RuleKeys.CATCHER_COLLECT_INTERVAL)
    private val collectIntervalRandom = rule(RuleKeys.CATCHER_COLLECT_INTERVAL_RANDOM)
    private val baseRate = rule(RuleKeys.CATCHER_BASE_RATE)
    private val rainRate = rule(RuleKeys.CATCHER_RAIN_RATE)
    private val maxItemToCreate = rule(RuleKeys.item(spec.component.shortName, "maxItemToCreate"))

    override val isWaterSource: Boolean get() = true

    /** `ServerInit`; the start level stands in for its first 1 ml (`AddResource(1)`). */
    /**
     * `CollectWater`'s yield over `collectInterval`, at today's weather and without the
     * interval's random part; nothing once full (doc §7.36).
     */
    override fun waterPerSecond(): Double {
        if (liquid != null && amount >= maxStackSize) return 0.0
        val rate = baseRate + if (host.raining) rainRate else 0.0
        return ceil(maxItemToCreate * rate) / collectInterval
    }

    override fun onStart() {
        super.onStart()
        scheduleCollect()
    }

    override fun onInvoke(method: String) {
        if (method == COLLECT_WATER) collectWater() else super.onInvoke(method)
    }

    /** `CollectWater`: always outside, with no fog or snow, and rain at full strength. */
    private fun collectWater() {
        scheduleCollect()
        if (liquid != null && amount >= maxStackSize) return
        val rate = baseRate + if (host.raining) rainRate else 0.0
        addResource(ceil(maxItemToCreate * rate).toInt())
    }

    /** `nextCollect`: the interval plus up to a tenth of it, from the seeded random. */
    private fun scheduleCollect() {
        val jitter = host.random.nextDouble() * collectInterval * collectIntervalRandom
        host.invoke(this, COLLECT_WATER, collectInterval + jitter)
    }

    /** `AddResource`: into the last container below with room for fresh water, else here. */
    private fun addResource(count: Int) {
        val below = outputs.firstOrNull()
            ?.let { fluidTarget(it) }
            ?.let { checkPushLiquid(it, backtracking * 2, LinkedHashSet()) }
        // Its slot must be empty or hold fresh water.
        if (below != null && count > 0 &&
            (below.liquid ?: WaterSource.FRESH) == WaterSource.FRESH
        ) {
            below.addItem(WaterSource.FRESH, count)
            return
        }
        addItem(WaterSource.FRESH, count)
    }

    /**
     * The catcher's own `CheckPushLiquid`: depth first, the last container below [connected]
     * that holds less than its size of fresh water.
     */
    private fun checkPushLiquid(
        connected: IoEntity,
        depth: Int,
        checked: MutableSet<IoEntity>,
    ): LiquidContainer? {
        if (depth <= 0 || !connected.allowLiquidPassthrough(this)) return null
        if (connected === this || considerConnectedTo(connected)) return null
        for (slot in connected.outputs) {
            val next = slot.connectedTo ?: continue
            if (next === this || next.inputs[slot.connectedToSlot].kind != IoKind.FLUID) continue
            if (!next.allowLiquidPassthrough(connected) || !checked.add(next)) continue
            checkPushLiquid(next, depth - 1, checked)?.let { return it }
        }
        return (connected as? LiquidContainer)
            ?.takeIf { it.amountOf(WaterSource.FRESH) < it.maxStackSize }
    }

    private companion object {
        const val COLLECT_WATER = "CollectWater"
    }
}
