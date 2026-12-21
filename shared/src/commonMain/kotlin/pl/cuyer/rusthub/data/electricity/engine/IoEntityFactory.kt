package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.engine.entity.ANDSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.AutoTurret
import pl.cuyer.rusthub.data.electricity.engine.entity.BiofuelGenerator
import pl.cuyer.rusthub.data.electricity.engine.entity.CableTunnel
import pl.cuyer.rusthub.data.electricity.engine.entity.DigitalClock
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricBattery
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricWaterWheel
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricWindmill
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalBlocker
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalBranch
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalCombiner
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalDFlipFlop
import pl.cuyer.rusthub.data.electricity.engine.entity.FluidSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.FuelGenerator
import pl.cuyer.rusthub.data.electricity.engine.entity.GenericSource
import pl.cuyer.rusthub.data.electricity.engine.entity.HBHFSensor
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialConveyor
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.engine.entity.LaserDetector
import pl.cuyer.rusthub.data.electricity.engine.entity.LiquidContainer
import pl.cuyer.rusthub.data.electricity.engine.entity.ORSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.PowerCounter
import pl.cuyer.rusthub.data.electricity.engine.entity.PoweredWaterPurifier
import pl.cuyer.rusthub.data.electricity.engine.entity.PressButton
import pl.cuyer.rusthub.data.electricity.engine.entity.PressurePad
import pl.cuyer.rusthub.data.electricity.engine.entity.RANDSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.RFBroadcaster
import pl.cuyer.rusthub.data.electricity.engine.entity.RFReceiver
import pl.cuyer.rusthub.data.electricity.engine.entity.ReactiveTarget
import pl.cuyer.rusthub.data.electricity.engine.entity.SamSite
import pl.cuyer.rusthub.data.electricity.engine.entity.SeismicSensor
import pl.cuyer.rusthub.data.electricity.engine.entity.SolarPanel
import pl.cuyer.rusthub.data.electricity.engine.entity.Splitter
import pl.cuyer.rusthub.data.electricity.engine.entity.Sprinkler
import pl.cuyer.rusthub.data.electricity.engine.entity.StorageMonitor
import pl.cuyer.rusthub.data.electricity.engine.entity.Telephone
import pl.cuyer.rusthub.data.electricity.engine.entity.TimerSwitch
import pl.cuyer.rusthub.data.electricity.engine.entity.WaterCatcher
import pl.cuyer.rusthub.data.electricity.engine.entity.WaterPump
import pl.cuyer.rusthub.data.electricity.engine.entity.WaterPurifier
import pl.cuyer.rusthub.data.electricity.engine.entity.XORSwitch
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules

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
        // §7.19–§7.21
        "electric.switch" to ::ElectricSwitch,
        "smart.switch" to ::ElectricSwitch,
        "electric.button" to ::PressButton,
        // §7.23–§7.26
        "electric.pressurepad" to ::PressurePad,
        "electric.laserdetector" to ::LaserDetector,
        "electric.hbhfsensor" to ::HBHFSensor,
        "electric.seismicsensor" to ::SeismicSensor,
        // §7.27–§7.28
        "electric.rf.broadcaster" to ::RFBroadcaster,
        "electric.rf.receiver" to ::RFReceiver,
        // §7.29–§7.34
        "target.reactive" to ::ReactiveTarget,
        "paintabletarget.reactive" to ::ReactiveTarget,
        "storage.monitor" to ::StorageMonitor,
        "autoturret" to ::AutoTurret,
        "samsite" to ::SamSite,
        "generator.biofuel" to ::BiofuelGenerator,
        "telephone" to ::Telephone,
        // §7.35–§7.38
        "water.barrel" to ::LiquidContainer,
        "hitchtroughcombo" to ::LiquidContainer,
        "water.catcher.small" to ::WaterCatcher,
        "water.catcher.large" to ::WaterCatcher,
        "fluid.splitter" to ::Splitter,
        "fluid.combiner" to ::ElectricalCombiner,
        "fluid.switch" to ::FluidSwitch,
        // §7.39–§7.42
        "waterpump" to ::WaterPump,
        "water.purifier" to ::WaterPurifier,
        "powered.water.purifier" to ::PoweredWaterPurifier,
        "electric.sprinkler" to ::Sprinkler,
        // §11.2: plain IO entities in the game, with no class of their own
        IndustrialParts.SPLITTER to ::IoEntity,
        IndustrialParts.COMBINER to ::IoEntity,
        // §11.4
        IndustrialParts.CONVEYOR to ::IndustrialConveyor,
    )

    /**
     * Null for an item the planner hides: anything not Electric-only without a class, and a
     * container the storage lists do not know.
     */
    fun create(spec: EntitySpec): IoEntity? {
        classes[spec.component.shortName]?.let { return it(spec) }
        // §11.2: a container builds only when the storage lists know it. An electric furnace
        // without them is the plain 3 rW part it was before the planner modelled containers.
        val container = IndustrialParts.containers[spec.component.shortName]
        if (container != null) {
            val known = spec.component.shortName in spec.storage.containers
            if (known) return IndustrialStorageAdaptor(spec)
            if (container != ContainerRules.ELECTRIC_FURNACE) return null
        }
        if (spec.component.kinds != setOf(IoKind.ELECTRIC)) return null
        return if ((spec.component.generation ?: 0) > 0) GenericSource(spec) else IoEntity(spec)
    }
}
