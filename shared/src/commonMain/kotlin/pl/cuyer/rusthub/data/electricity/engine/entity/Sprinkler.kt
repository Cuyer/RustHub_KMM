package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource

/**
 * Port of the game's `Sprinkler` (docs/electricity-planner.md §7.42): it runs on its water
 * signal, the container feeding it takes `ConsumptionAmount` a second for it, and the rest of
 * the signal goes on through Passthrough. Splashing is not modelled.
 */
class Sprinkler(spec: EntitySpec) : IoEntity(spec) {

    private val consumption = rule(RuleKeys.SPRINKLER_CONSUMPTION_AMOUNT).toInt()
    private val splashFrequency =
        rule(RuleKeys.item(spec.component.shortName, "SplashFrequency"))
    private val fps = rule(RuleKeys.FRAMES_PER_SECOND)
    private var currentFuelType: WaterSource? = null
    private var currentFuelSource: IoEntity? = null
    private var lastFuelRequestFrame = Long.MIN_VALUE / 2

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as Sprinkler
        currentFuelType = source.currentFuelType
        currentFuelSource = source.currentFuelSource?.let { parts[it] }
        lastFuelRequestFrame = source.lastFuelRequestFrame
    }

    override val needsWater: Boolean get() = true

    /** `BlockFluidDraining`: while a container feeds it, other drain walks skip it. */
    override val blockFluidDraining: Boolean get() = currentFuelSource != null

    override fun consumptionAmount(): Int = consumption

    /** `DeductFuel` takes [consumption] ml a second while it is On (doc §7.42). */
    override fun waterPerSecond(): Double = if (isOn) -consumption.toDouble() else 0.0

    /** `DesiredPower`: no main-input or flicker check. */
    override fun desiredPower(inputIndex: Int): Int =
        if (currentEnergy < consumption) 0 else consumption

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        refreshSprinklerState(inputAmount)
    }

    /** `IOStateChanged`: On without a container, it asks the roots for water. */
    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        super.ioStateChanged(inputAmount, inputSlot)
        if (isOn && currentFuelSource == null) sendChangedToRoot(true)
    }

    override fun calculateCurrentEnergy(inputAmount: Int, inputSlot: Int): Int = inputAmount

    override fun setFuelType(liquid: WaterSource?, source: IoEntity?) {
        currentFuelType = liquid
        currentFuelSource = source
        refreshSprinklerState(currentEnergy)
    }

    override fun onInvoke(method: String) {
        if (method == DO_SPLASH) doSplash() else super.onInvoke(method)
    }

    /** `RefreshSprinklerState`: On while [flow] covers its consumption. */
    private fun refreshSprinklerState(flow: Int) {
        isOn = flow >= consumption
        if (isOn) {
            if (!host.isInvoking(this, DO_SPLASH)) {
                host.invokeRepeating(this, DO_SPLASH, splashFrequency * 0.5, splashFrequency)
            }
        } else {
            host.cancelInvoke(this, DO_SPLASH)
            currentFuelSource = null
        }
    }

    /** `DoSplash`: without a liquid it asks for one, at most every two splashes. */
    private fun doSplash() {
        if (currentFuelType != null) return
        if (host.frame - lastFuelRequestFrame > splashFrequency * 2 * fps) {
            lastFuelRequestFrame = host.frame
            sendChangedToRoot(true)
        }
    }

    private companion object {
        const val DO_SPLASH = "DoSplash"
    }
}
