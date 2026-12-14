package pl.cuyer.rusthub.data.network.electricity.mapper

import pl.cuyer.rusthub.data.network.electricity.model.ElectricityCatalogItemDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityCatalogResponseDto
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import kotlin.math.roundToInt

/**
 * The catalog in response order, without the items this app cannot represent; of two rows
 * with one short name the first wins, since plans address components by short name.
 */
fun ElectricityCatalogResponseDto.toComponents(): List<ElectricityComponent> =
    items.mapNotNull { it.toComponentOrNull() }.distinctBy { it.shortName }

/**
 * The planner's view of one catalog row, or null when the app cannot represent it.
 *
 * Upstream adds port types over time. An item with a type or direction this version does not
 * know drops out on its own, so the rest of the catalog still loads; a saved element of it
 * then shows as the engine's unknown element instead of being simulated wrongly.
 */
fun ElectricityCatalogItemDto.toComponentOrNull(): ElectricityComponent? {
    val shortName = shortName?.takeIf { it.isNotBlank() } ?: return null
    val io = io ?: return null
    val connections = io.connections.orEmpty()
    if (connections.isEmpty()) return null
    val ports = connections.map { connection ->
        IoPort(
            // Kept exactly as the catalog spells it: saved wires address ports by name.
            name = connection.name?.takeIf { it.isNotBlank() } ?: return null,
            direction = connection.direction.toPortDirection() ?: return null,
            kind = connection.type.toIoKind() ?: return null,
        )
    }
    val declaredKinds = io.types.orEmpty().map { it.toIoKind() ?: return null }.toSet()
    return ElectricityComponent(
        shortName = shortName,
        name = name?.takeIf { it.isNotBlank() } ?: shortName,
        iconUrl = image?.takeIf { it.isNotBlank() },
        kinds = declaredKinds.ifEmpty { ports.map { it.kind }.toSet() },
        consumption = io.consumption?.value.toRate(),
        generation = io.generation?.value.toRate(),
        ports = ports,
    )
}

private fun String?.toIoKind(): IoKind? = when (this?.lowercase()) {
    "electric" -> IoKind.ELECTRIC
    "fluidic" -> IoKind.FLUID
    "kinetic" -> IoKind.KINETIC
    "industrial" -> IoKind.INDUSTRIAL
    "generic" -> IoKind.GENERIC
    else -> null
}

private fun String?.toPortDirection(): PortDirection? = when (this?.lowercase()) {
    "input" -> PortDirection.INPUT
    "output" -> PortDirection.OUTPUT
    else -> null
}

/** rW for power, ml/min for water (doc §2); the engine works in whole units. */
private fun Double?.toRate(): Int? = this?.takeIf { it.isFinite() }?.roundToInt()
