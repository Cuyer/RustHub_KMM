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

    val all: Map<String, ElectricityComponent> =
        listOf(
            genericSource,
            genericConsumer,
            industrialConveyor,
            TestPulseSource.component,
            TestTank.component,
        ).associateBy { it.shortName }
}
