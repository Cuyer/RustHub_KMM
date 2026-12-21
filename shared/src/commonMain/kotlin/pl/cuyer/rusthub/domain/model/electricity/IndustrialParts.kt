package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** `IndustrialConveyor.ConveyorMode` (doc §11.4). */
@Serializable
enum class ConveyorMode { ANY, ALL, EXCEPT }

/**
 * One conveyor filter: exactly one of [item] (a short name) or [category] (the game's
 * `ItemCategory` name). Each limit is 0 for none.
 */
@Immutable
@Serializable
data class ConveyorFilter(
    val item: String? = null,
    val category: String? = null,
    val maxInDestination: Int = 0,
    val buffer: Int = 0,
    val keepInSource: Int = 0,
)

@Immutable
@Serializable
data class ConveyorSettings(
    val mode: ConveyorMode = ConveyorMode.ANY,
    val filters: List<ConveyorFilter> = emptyList(),
)

/** One stack: start contents in a plan, live contents in a reading. */
@Immutable
@Serializable
data class SlotStack(val slot: Int, val item: String, val amount: Int)

/** Which game rules a container follows (doc §11.1). */
enum class ContainerRules { PLAIN, FURNACE, LARGE_FURNACE, ELECTRIC_FURNACE }

object IndustrialParts {
    const val CONVEYOR = "industrial.conveyor"
    const val SPLITTER = "industrial.splitter"
    const val COMBINER = "industrial.combiner"
    const val ADAPTOR = "storageadaptor"

    /** `ElectricFurnaceIO.PowerConsumption`, for a catalog that lacks the furnace. */
    private const val ELECTRIC_FURNACE_DRAW = 3

    /**
     * The containers the planner models (spec B1; the electric furnaces from stage 2). Every
     * other adaptor container stays out.
     */
    val containers: Map<String, ContainerRules> = mapOf(
        "box.wooden" to ContainerRules.PLAIN,
        "box.wooden.large" to ContainerRules.PLAIN,
        "furnace" to ContainerRules.FURNACE,
        "furnace.large" to ContainerRules.LARGE_FURNACE,
        "electric.furnace" to ContainerRules.ELECTRIC_FURNACE,
        "industrial.electric.furnace" to ContainerRules.ELECTRIC_FURNACE,
    )

    /** The industrial parts: the three pipe parts and the containers. */
    val shortNames: Set<String> = setOf(CONVEYOR, SPLITTER, COMBINER) + containers.keys

    /**
     * The parts that make a plan schema 2. Electric furnaces were plain power parts before
     * schema 2, so one alone keeps a plan readable by older apps; contents or a pipe on it
     * still make it 2.
     */
    val schemaParts: Set<String> =
        shortNames - containers.filterValues { it == ContainerRules.ELECTRIC_FURNACE }.keys

    /**
     * The editor's catalog: [io] plus each allow-listed container of [storage] as a part
     * (doc §11.2). The adaptor stays in for the engine; the palette hides it.
     */
    fun withContainers(
        io: Collection<ElectricityComponent>,
        storage: StorageCatalog,
    ): List<ElectricityComponent> =
        io.toList() + containerComponents(storage, io.associateBy { it.shortName })

    /**
     * Each allow-listed container in [storage] as a placeable part: the container's short name,
     * name and icon, with the adaptor's ports and consumption from [catalog]. Empty when the
     * catalog has no `storageadaptor` (doc §11.2).
     */
    fun containerComponents(
        storage: StorageCatalog,
        catalog: Map<String, ElectricityComponent>,
    ): List<ElectricityComponent> {
        val adaptor = catalog[ADAPTOR] ?: return emptyList()
        return containers.keys.mapNotNull { shortName ->
            storage.containers[shortName]?.let { container ->
                adaptor.copy(
                    shortName = container.shortName,
                    name = container.name,
                    iconUrl = container.iconUrl,
                    // The real electric furnace passes no power on: only its pipes and input.
                    ports = if (containers[shortName] == ContainerRules.ELECTRIC_FURNACE) {
                        adaptor.ports.filterNot {
                            it.direction == PortDirection.OUTPUT && it.kind == IoKind.ELECTRIC
                        }
                    } else {
                        adaptor.ports
                    },
                    // An electric furnace draws its own 3 rW on the node's Power In (§11.9).
                    consumption = if (containers[shortName] == ContainerRules.ELECTRIC_FURNACE) {
                        catalog[shortName]?.consumption ?: ELECTRIC_FURNACE_DRAW
                    } else {
                        adaptor.consumption
                    },
                )
            }
        }
    }
}

/**
 * 2 when the plan holds an industrial part, a wire of kind INDUSTRIAL, or conveyor
 * settings or contents on any element; otherwise 1. Older apps open schema 1, so a plan
 * whose industrial content was removed goes back to it.
 */
fun ElectricityPlan.requiredSchema(): Int {
    val industrial = elements.any { element ->
        element.shortName in IndustrialParts.schemaParts ||
            element.settings.conveyor != null ||
            element.settings.contents.isNotEmpty()
    } || wires.any { it.kind == IoKind.INDUSTRIAL }
    return if (industrial) 2 else ElectricityPlan.BASE_SCHEMA
}
