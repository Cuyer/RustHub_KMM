package pl.cuyer.rusthub.presentation.features.electricity.editor

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PortDirection

/** The palette's four groups, in the order the sheet shows them (spec §4). */
enum class PaletteCategory { POWER, LOGIC, CONSUMERS, WATER }

/** One tile in the palette; [needsPower] shows the bolt badge. */
@Immutable
data class PaletteEntry(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val category: PaletteCategory,
    val needsPower: Boolean,
)

/**
 * The palette for a catalog (doc §10.6): the items the planner can build, by category, then
 * by name. Items with ports the engine does not model (industrial, kinetic, generic), items
 * without ports, and the admin-only command block are left out.
 */
fun buildPalette(catalog: Collection<ElectricityComponent>): List<PaletteEntry> = catalog
    .filter { it.isBuildable() }
    .map { component ->
        PaletteEntry(
            shortName = component.shortName,
            name = component.name,
            iconUrl = component.iconUrl,
            category = component.category(),
            needsPower = component.needsPower(),
        )
    }
    .sortedWith(paletteOrder)

/** Entries whose name holds [query], ignoring case and surrounding spaces; all for a blank one. */
fun List<PaletteEntry>.search(query: String): List<PaletteEntry> {
    val needle = query.trim()
    if (needle.isEmpty()) return this
    return filter { it.name.contains(needle, ignoreCase = true) }
}

private const val COMMAND_BLOCK = "command.block"

private val paletteOrder =
    compareBy<PaletteEntry> { it.category }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }

/** Branches, splitters and the like: routing goes under Power (plan Ruling 10). */
private val routing = setOf(
    "electrical.branch",
    "electric.splitter",
    "electrical.combiner",
    "electric.blocker",
    "electric.cabletunnel",
)

private val batteries = setOf(
    "electric.battery.rechargable.small",
    "electric.battery.rechargable.medium",
    "electric.battery.rechargable.large",
)

/** Gates, memory, timers and RF, then the switches, buttons and sensors that trigger them. */
private val logic = setOf(
    "electric.andswitch",
    "electric.orswitch",
    "electric.xorswitch",
    "electrical.memorycell",
    "electric.counter",
    "electric.timer",
    "electric.random.switch",
    "electric.rf.broadcaster",
    "electric.rf.receiver",
    "electric.switch",
    "smart.switch",
    "electric.button",
    "electric.pressurepad",
    "electric.laserdetector",
    "electric.hbhfsensor",
    "electric.seismicsensor",
    "storage.monitor",
    "electric.digitalclock",
    "target.reactive",
    "paintabletarget.reactive",
)

private fun ElectricityComponent.isBuildable(): Boolean =
    ports.isNotEmpty() &&
        ports.all { it.kind == IoKind.ELECTRIC || it.kind == IoKind.FLUID } &&
        shortName != COMMAND_BLOCK

/** Water first, so the pump is Water; Logic before the sources, so the button is Logic. */
private fun ElectricityComponent.category(): PaletteCategory = when {
    ports.any { it.kind == IoKind.FLUID } -> PaletteCategory.WATER
    shortName in logic -> PaletteCategory.LOGIC
    generation != null || shortName in batteries || shortName in routing -> PaletteCategory.POWER
    else -> PaletteCategory.CONSUMERS
}

private fun ElectricityComponent.needsPower(): Boolean =
    ports.any { it.direction == PortDirection.INPUT && it.kind == IoKind.ELECTRIC } &&
        (consumption ?: 0) > 0
