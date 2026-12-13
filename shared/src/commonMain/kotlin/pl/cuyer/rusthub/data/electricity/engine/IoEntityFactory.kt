package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.engine.entity.ANDSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.CableTunnel
import pl.cuyer.rusthub.data.electricity.engine.entity.DigitalClock
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricBattery
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricWaterWheel
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricWindmill
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalBlocker
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalBranch
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalCombiner
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalDFlipFlop
import pl.cuyer.rusthub.data.electricity.engine.entity.FuelGenerator
import pl.cuyer.rusthub.data.electricity.engine.entity.GenericSource
import pl.cuyer.rusthub.data.electricity.engine.entity.ORSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.PowerCounter
import pl.cuyer.rusthub.data.electricity.engine.entity.RANDSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.SolarPanel
import pl.cuyer.rusthub.data.electricity.engine.entity.Splitter
import pl.cuyer.rusthub.data.electricity.engine.entity.TimerSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.XORSwitch
import pl.cuyer.rusthub.domain.model.electricity.IoKind

/** Builds the entity for a catalog item: its own class, else a generic one (§3.7). */
object IoEntityFactory {

    /** Short name → class, for every item doc §2 gives its own class. */
    private val classes: Map<String, (EntitySpec) -> IoEntity> = mapOf(
        // §7.1–§7.4
        "electric.solarpanel.large" to ::SolarPanel,
        "generator.wind.scrap" to ::ElectricWindmill,
        "electric.fuelgenerator.small" to ::FuelGenerator,
        "generator.water" to ::ElectricWaterWheel,
        // §7.5
        "electric.battery.rechargable.small" to ::ElectricBattery,
        "electric.battery.rechargable.medium" to ::ElectricBattery,
        "electric.battery.rechargable.large" to ::ElectricBattery,
        // §7.6–§7.10
        "electric.splitter" to ::Splitter,
        "electrical.branch" to ::ElectricalBranch,
        "electrical.combiner" to ::ElectricalCombiner,
        "electric.blocker" to ::ElectricalBlocker,
        "electric.cabletunnel" to ::CableTunnel,
        // §7.11–§7.13
        "electric.andswitch" to ::ANDSwitch,
        "electric.orswitch" to ::ORSwitch,
        "electric.xorswitch" to ::XORSwitch,
        // §7.14–§7.18
        "electrical.memorycell" to ::ElectricalDFlipFlop,
        "electric.counter" to ::PowerCounter,
        "electric.timer" to ::TimerSwitch,
        "electric.random.switch" to ::RANDSwitch,
        "electric.digitalclock" to ::DigitalClock,
    )

    /** Null for an item the planner hides: anything not Electric-only without a class. */
    fun create(spec: EntitySpec): IoEntity? {
        classes[spec.component.shortName]?.let { return it(spec) }
        if (spec.component.kinds != setOf(IoKind.ELECTRIC)) return null
        return if ((spec.component.generation ?: 0) > 0) GenericSource(spec) else IoEntity(spec)
    }
}
