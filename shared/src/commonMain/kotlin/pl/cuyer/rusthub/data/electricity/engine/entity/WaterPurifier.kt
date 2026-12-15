package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Port of the game's `WaterPurifier` (docs/electricity-planner.md §7.40): a container of the
 * water to purify behind Water In, boiled by its furnace, which the planner keeps lit. A
 * `freshWaterRatio`-th of what boils goes into the child container it spawns, which owns
 * Water Out (§3.10).
 */
open class WaterPurifier(spec: EntitySpec) : LiquidContainer(spec.part(PortDirection.INPUT)) {

    private val shortName = spec.component.shortName
    private val waterToProcessPerMinute =
        rule(RuleKeys.item(shortName, "waterToProcessPerMinute"))
    private val freshWaterRatio = rule(RuleKeys.item(shortName, "freshWaterRatio"))
    private val stopWhenOutputFull = rule(RuleKeys.item(shortName, "stopWhenOutputFull")) != 0.0
    private val cookSeconds = rule(RuleKeys.OVEN_UPDATE_RATE)

    /** `purifiedWaterStorage`: the fresh water, spawned empty under `<shortName>.storage`. */
    val purifiedWaterStorage = LiquidContainer(
        spec.part(PortDirection.OUTPUT, "$shortName.storage", ElementSettings()),
    )

    protected var dirtyWaterProcssed = 0.0
    private var pendingFreshWater = 0.0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as WaterPurifier
        dirtyWaterProcssed = source.dirtyWaterProcssed
        pendingFreshWater = source.pendingFreshWater
    }

    /** Whether a furnace boils it: the powered purifier has none. */
    protected open val hasFurnace: Boolean get() = true

    /** Whatever else processing needs: the powered purifier's power (doc §7.41). */
    protected open val canProcess: Boolean get() = true

    override val needsWater: Boolean get() = true

    override val children: List<IoEntity> get() = listOf(purifiedWaterStorage)

    /**
     * `SpawnStorageEnt` connects the store to this purifier. The furnace is lit as the run
     * starts and never runs out: its work queue cooks in steps of `UpdateRate`.
     */
    override fun onStart() {
        purifiedWaterStorage.setConnectedTo(this)
        super.onStart()
        if (hasFurnace) host.invokeRepeating(this, COOK, cookSeconds, cookSeconds)
    }

    override fun onInvoke(method: String) {
        if (method == COOK) cook(cookSeconds) else super.onInvoke(method)
    }

    /** `Cook`: boils the step's worth while the slot holds water; the flag is not modelled. */
    /**
     * Salt water used at `waterToProcessPerMinute` while it processes: it can, holds dirty
     * water, and its store is not full where that stops it (doc §7.40).
     */
    override fun waterPerSecond(): Double {
        val store = purifiedWaterStorage
        val outputFull = stopWhenOutputFull && store.hasLiquidItem() &&
            store.amount >= store.maxStackSize
        return if (canProcess && hasDirtyWater() && !outputFull) {
            -waterToProcessPerMinute / 60.0
        } else {
            0.0
        }
    }

    private fun cook(timeCooked: Double) {
        if (hasDirtyWater()) convertWater(timeCooked)
    }

    /** `HasDirtyWater`. */
    protected fun hasDirtyWater(): Boolean = hasLiquidItem() && amount > 0

    /** `ConvertWater(timeCooked)`, operation for operation (§7.40). */
    protected fun convertWater(timeCooked: Double) {
        val store = purifiedWaterStorage
        val storeHolds = store.hasLiquidItem()
        if (stopWhenOutputFull && storeHolds && store.amount >= store.maxStackSize) return
        var num = timeCooked * (waterToProcessPerMinute / 60.0)
        if (storeHolds) {
            num = min(num, max(store.maxStackSize - store.amount, 0) * freshWaterRatio)
        }
        dirtyWaterProcssed += num
        if (dirtyWaterProcssed >= 1.0) {
            val used = min(floor(dirtyWaterProcssed).toInt(), amount)
            num = used.toDouble()
            useItem(used)
            dirtyWaterProcssed -= used
        }
        pendingFreshWater += num / freshWaterRatio
        if (!(pendingFreshWater >= 1.0)) return
        val made = floor(pendingFreshWater).toInt()
        pendingFreshWater -= made
        store.addItem(WaterSource.FRESH, made)
    }

    private companion object {
        const val COOK = "Cook"

        /** [this] with only its [direction] ports, as [shortName] with [settings]. */
        fun EntitySpec.part(
            direction: PortDirection,
            shortName: String = component.shortName,
            settings: ElementSettings = element.settings,
        ) = EntitySpec(
            element.copy(settings = settings),
            component.copy(
                shortName = shortName,
                ports = component.ports.filter { it.direction == direction },
            ),
            rules,
        )
    }
}
