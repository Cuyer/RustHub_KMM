package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity

/**
 * Port of `ElectricWaterWheel` (§7.4): in open river water, aligned with the flow, with nobody
 * turning it by hand.
 */
class ElectricWaterWheel(spec: EntitySpec) : IoEntity(spec) {
    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    /** `maxPowerGenerationFromWater`. */
    override fun maximalPowerOutput(): Int = spec.component.generation ?: 0

    /** `ServerInit` joins `WaterWheelUpdateWorkQueue`, which runs it on the next frame. */
    override fun onStart() = host.invoke(this, POWER_UPDATE, 0.0)

    override fun onInvoke(method: String) {
        if (method != POWER_UPDATE) return super.onInvoke(method)
        powerUpdate()
    }

    /** `PowerUpdate` in a river: the flow alignment is 1, so the output is the maximum. */
    private fun powerUpdate() {
        val output = maximalPowerOutput()
        if (currentEnergy == output) return
        currentEnergy = output
        markDirty()
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0) currentEnergy else 0

    private companion object {
        const val POWER_UPDATE = "PowerUpdate"
    }
}
