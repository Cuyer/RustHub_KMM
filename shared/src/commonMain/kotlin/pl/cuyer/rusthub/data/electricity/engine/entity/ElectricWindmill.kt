package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.floor

/** Port of `ElectricWindmill` (§7.2), its wind taken from the plan's `windPercent`. */
class ElectricWindmill(spec: EntitySpec) : IoEntity(spec) {
    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    override fun maximalPowerOutput(): Int = spec.component.generation ?: 0

    /** `ServerInit`'s `InvokeRandomized(WindUpdate, …)`; repeats change nothing here. */
    override fun onStart() =
        host.invoke(this, WIND_UPDATE, rule(RuleKeys.WINDMILL_FIRST_WIND_UPDATE_SECONDS))

    override fun onInvoke(method: String) {
        if (method != WIND_UPDATE) return super.onInvoke(method)
        windUpdate()
    }

    /** `WindUpdate`, with `GetWindSpeedScale` replaced by the setting, clamped to 0–100 %. */
    private fun windUpdate() {
        val percent = spec.element.settings.windPercent?.toDouble()
            ?: rule(RuleKeys.WINDMILL_DEFAULT_WIND_PERCENT)
        val scale = percent.coerceIn(0.0, 100.0) / 100
        val output = floor(maximalPowerOutput() * scale).toInt()
        if (currentEnergy == output) return
        currentEnergy = output
        markDirty()
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0) currentEnergy else 0

    private companion object {
        const val WIND_UPDATE = "WindUpdate"
    }
}
