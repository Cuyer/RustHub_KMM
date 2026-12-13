package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.floor

/**
 * Port of `SolarPanel` (docs/electricity-planner.md §7.1): unshaded, at full health, facing the
 * noon sun.
 */
class SolarPanel(spec: EntitySpec) : IoEntity(spec) {
    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    override fun maximalPowerOutput(): Int = spec.component.generation ?: 0

    /** `ServerInit` joins `SunUpdateWorkQueue` with `lastSunUpdate` set back: a late first run. */
    override fun onStart() =
        host.invoke(this, SUN_UPDATE, rule(RuleKeys.SOLAR_FIRST_SUN_UPDATE_SECONDS))

    /** `RunJob`: `SunUpdate`, then a new `lastSunUpdate` with a random head start. */
    override fun onInvoke(method: String) {
        if (method != SUN_UPDATE) return super.onInvoke(method)
        sunUpdate()
        val jitter = host.random.nextDouble() * rule(RuleKeys.SOLAR_SUN_UPDATE_JITTER_SECONDS)
        host.invoke(this, SUN_UPDATE, rule(RuleKeys.SOLAR_SUN_UPDATE_SECONDS) + jitter)
    }

    /** `SunUpdate`. */
    private fun sunUpdate() {
        val output = if (host.clock.isNight(host.gameSeconds)) {
            0
        } else {
            val fraction = inverseLerp(
                rule(RuleKeys.SOLAR_DOT_MINIMUM),
                rule(RuleKeys.SOLAR_DOT_MAXIMUM),
                host.clock.sunDot(host.gameSeconds),
            )
            floor(maximalPowerOutput() * fraction).toInt()
        }
        if (currentEnergy == output) return
        currentEnergy = output
        markDirty()
    }

    /** All of it through slot 0: no split, no consumption. */
    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0) currentEnergy else 0

    private companion object {
        const val SUN_UPDATE = "SunUpdate"
    }
}
