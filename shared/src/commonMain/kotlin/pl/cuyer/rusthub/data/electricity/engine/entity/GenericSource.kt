package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity

/** Port of `ElectricGenerator`: the fallback for an Electric item that generates (§3.7). */
open class GenericSource(spec: EntitySpec) : IoEntity(spec) {
    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    override fun maximalPowerOutput(): Int = spec.component.generation ?: 0

    override fun getCurrentEnergy(): Int = maximalPowerOutput()
}
