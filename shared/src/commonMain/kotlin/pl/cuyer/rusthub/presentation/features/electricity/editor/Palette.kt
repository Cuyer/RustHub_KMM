package pl.cuyer.rusthub.presentation.features.electricity.editor

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules

/**
 * The palette's tabs, in the order the sheet shows them (spec §4, doc §10.6). [CIRCUITS] holds
 * the ready-made circuits (doc §10.12), never a part; [INDUSTRIAL] the conveyor, the splitter,
 * the combiner and the containers (doc §10.13).
 */
enum class PaletteCategory { CIRCUITS, POWER, LOGIC, CONSUMERS, WATER, INDUSTRIAL, TEST }

/**
 * One tile in the palette. [powerDraw] is what the part draws in rW when it needs power, shown
 * next to the bolt; null for parts that need none.
 */
@Immutable
data class PaletteEntry(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val category: PaletteCategory,
    val powerDraw: Int?,
) {
    val needsPower: Boolean get() = powerDraw != null
}

/**
 * The palette for a catalog (doc §10.6): the items the planner can build, by category, then
 * by name. The industrial parts the engine models are in (doc §10.13); other items with
 * industrial, kinetic or generic ports, the storage adaptor (each container carries it), items
 * without ports, and the admin-only command block are left out.
 */
fun buildPalette(catalog: Collection<ElectricityComponent>): List<PaletteEntry> = catalog
    // One entry per part: a container part replaces the io item of the same name before it.
    .associateBy { it.shortName }.values
    .filter { it.isBuildable() }
    .map { component ->
        PaletteEntry(
            shortName = component.shortName,
            name = component.name,
            iconUrl = component.iconUrl,
            category = component.category(),
            powerDraw = component.consumption.takeIf { component.needsPower() },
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

/**
 * Items players cannot obtain in the game: the admin-only Test Generator and the Cable Tunnel.
 * They go under Test so they do not clutter real electricity. The list is hand-kept: the
 * catalog has no "obtainable" flag, and its crafting and loot fields are empty for real DLC
 * and event items too.
 */
private val unobtainable = setOf(
    "electric.generator.small",
    "electric.cabletunnel",
)

/** Branches, splitters and the like: routing goes under Power (plan Ruling 10). */
private val routing = setOf(
    "electrical.branch",
    "electric.splitter",
    "electrical.combiner",
    "electric.blocker",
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

/**
 * A box or a wood furnace only as the storage lists make it, with its pipes. An electric
 * furnace without them is the plain power part of the io catalog (doc §11.9).
 */
private fun ElectricityComponent.isBuildable(): Boolean = when {
    shortName in IndustrialParts.containers &&
        IndustrialParts.containers[shortName] != ContainerRules.ELECTRIC_FURNACE ->
        ports.any { it.kind == IoKind.INDUSTRIAL }
    shortName in IndustrialParts.shortNames -> true
    else -> ports.isNotEmpty() &&
        ports.all { it.kind == IoKind.ELECTRIC || it.kind == IoKind.FLUID } &&
        shortName != COMMAND_BLOCK
}

/**
 * Test first, whatever the item's ports; then Water, so the pump is Water; Logic before the
 * sources, so the button is Logic.
 */
private fun ElectricityComponent.category(): PaletteCategory = when {
    shortName in unobtainable -> PaletteCategory.TEST
    ports.any { it.kind == IoKind.INDUSTRIAL } -> PaletteCategory.INDUSTRIAL
    ports.any { it.kind == IoKind.FLUID } -> PaletteCategory.WATER
    shortName in logic -> PaletteCategory.LOGIC
    generation != null || shortName in batteries || shortName in routing -> PaletteCategory.POWER
    else -> PaletteCategory.CONSUMERS
}

/**
 * A container's adaptor draws 1 rW, but the container moves items unpowered (doc §11.2); an
 * electric furnace smelts only on its own 3 rW (§11.9).
 */
private fun ElectricityComponent.needsPower(): Boolean =
    (shortName !in IndustrialParts.containers ||
        IndustrialParts.containers[shortName] == ContainerRules.ELECTRIC_FURNACE) &&
        ports.any { it.direction == PortDirection.INPUT && it.kind == IoKind.ELECTRIC } &&
        (consumption ?: 0) > 0
