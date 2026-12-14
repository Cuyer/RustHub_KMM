package pl.cuyer.rusthub.data.network.electricity

import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection

/** Real `/items/io` rows (the 2026-12-13 export) and what the planner should make of them. */
object CatalogJsonFixtures {
    /** The app's Koin `Json` settings. */
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    const val WATER_PUMP = """{"id":-1284169891,"short_name":"waterpump","name":"Water Pump",
        "image":"https://cdn.rusthub.me/waterpump.webp","categories":["Electrical"],
        "io":{"types":["Electric","Fluidic"],
        "consumption":{"type":"Electric","value":5,"unit":"rW"},
        "generation":{"type":"Fluidic","value":510,"unit":"ml/min"},
        "connections":[{"type":"Electric","direction":"Input","name":"Power In"},
        {"type":"Fluidic","direction":"Output","name":"Water Output"}]}}"""

    const val AND_SWITCH = """{"id":1171735914,"short_name":"electric.andswitch",
        "name":"AND Switch","image":"https://cdn.rusthub.me/electric.andswitch.webp",
        "categories":["Electrical"],"io":{"types":["Electric"],
        "connections":[{"type":"Electric","direction":"Input","name":"Input A"},
        {"type":"Electric","direction":"Input","name":"Input B"},
        {"type":"Electric","direction":"Output","name":"Power Out"}]}}"""

    const val POOL = """{"id":1,"short_name":"abovegroundpool","name":"Above Ground Pool",
        "io":{"types":["Fluidic"]}}"""

    val waterPump = ElectricityComponent(
        shortName = "waterpump",
        name = "Water Pump",
        iconUrl = "https://cdn.rusthub.me/waterpump.webp",
        kinds = setOf(IoKind.ELECTRIC, IoKind.FLUID),
        consumption = 5,
        generation = 510,
        ports = listOf(
            IoPort("Power In", PortDirection.INPUT, IoKind.ELECTRIC),
            IoPort("Water Output", PortDirection.OUTPUT, IoKind.FLUID),
        ),
    )

    val andSwitch = ElectricityComponent(
        shortName = "electric.andswitch",
        name = "AND Switch",
        iconUrl = "https://cdn.rusthub.me/electric.andswitch.webp",
        kinds = setOf(IoKind.ELECTRIC),
        consumption = null,
        generation = null,
        ports = listOf(
            IoPort("Input A", PortDirection.INPUT, IoKind.ELECTRIC),
            IoPort("Input B", PortDirection.INPUT, IoKind.ELECTRIC),
            IoPort("Power Out", PortDirection.OUTPUT, IoKind.ELECTRIC),
        ),
    )
}
