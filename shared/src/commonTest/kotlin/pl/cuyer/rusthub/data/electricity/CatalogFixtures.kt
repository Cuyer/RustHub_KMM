package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.INPUT
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.OUTPUT

/** Catalog items for engine tests: doc §2's rows, plus synthetic ones no class claims. */
object CatalogFixtures {

    /** Builds as the generic source, the port of `ElectricGenerator` (doc §3.7). */
    val genericSource = ElectricityComponent(
        shortName = "test.source",
        name = "Test Source",
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = null,
        generation = 100,
        ports = listOf(
            IoPort("Power Out A", OUTPUT, IoKind.ELECTRIC),
            IoPort("Power Out B", OUTPUT, IoKind.ELECTRIC),
        ),
    )

    /** Builds as the plain `IOEntity` consumer. */
    val genericConsumer = ElectricityComponent(
        shortName = "test.consumer",
        name = "Test Consumer",
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = 5,
        generation = null,
        ports = listOf(
            IoPort("Power In", INPUT, IoKind.ELECTRIC),
            IoPort("Power Out", OUTPUT, IoKind.ELECTRIC),
        ),
    )

    /** Industrial only: hidden, never built. */
    val industrialConveyor = ElectricityComponent(
        shortName = "industrial.conveyor",
        name = "Industrial Conveyor",
        iconUrl = null,
        kinds = setOf(IoKind.INDUSTRIAL),
        consumption = null,
        generation = null,
        ports = listOf(
            IoPort("Input", INPUT, IoKind.INDUSTRIAL),
            IoPort("Output", OUTPUT, IoKind.INDUSTRIAL),
        ),
    )

    val largeSolarPanel =
        source("electric.solarpanel.large", "Large Solar Panel", 20, "Electric Output")
    val windTurbine = source("generator.wind.scrap", "Wind Turbine", 150, "Power Out")
    val waterWheel = source("generator.water", "Water Wheel", 30, "Power Out")
    val smallGenerator = ElectricityComponent(
        shortName = "electric.fuelgenerator.small",
        name = "Small Generator",
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = null,
        generation = 40,
        ports = listOf(
            IoPort("Force Start", INPUT, IoKind.ELECTRIC),
            IoPort("Force Stop", INPUT, IoKind.ELECTRIC),
            IoPort("Power Out", OUTPUT, IoKind.ELECTRIC),
        ),
    )

    val smallBattery = battery("electric.battery.rechargable.small", "Small Rechargeable Battery")
    val mediumBattery =
        battery("electric.battery.rechargable.medium", "Medium Rechargeable Battery")
    val largeBattery = battery("electric.battery.rechargable.large", "Large Rechargeable Battery")

    val all: Map<String, ElectricityComponent> =
        listOf(
            genericSource,
            genericConsumer,
            industrialConveyor,
            TestPulseSource.component,
            TestTank.component,
            largeSolarPanel,
            windTurbine,
            waterWheel,
            smallGenerator,
            smallBattery,
            mediumBattery,
            largeBattery,
        ).associateBy { it.shortName }

    private fun source(shortName: String, name: String, generation: Int, output: String) =
        ElectricityComponent(
            shortName = shortName,
            name = name,
            iconUrl = null,
            kinds = setOf(IoKind.ELECTRIC),
            consumption = null,
            generation = generation,
            ports = listOf(IoPort(output, OUTPUT, IoKind.ELECTRIC)),
        )

    private fun battery(shortName: String, name: String) = ElectricityComponent(
        shortName = shortName,
        name = name,
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = null,
        generation = null,
        ports = listOf(
            IoPort("Power In", INPUT, IoKind.ELECTRIC),
            IoPort("Power Output", OUTPUT, IoKind.ELECTRIC),
            IoPort("Fully Charged", OUTPUT, IoKind.ELECTRIC),
        ),
    )
}
