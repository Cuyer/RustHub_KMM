package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireReading
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts

// What the board writes under a node and on a wire's pill; pure, tested in commonTest.
// Units stay untranslated: "rW" is the game's, and water reads in ml/min like its item texts.

private const val SECONDS_PER_MINUTE = 60

/** The live value under an element's node. */
@Immutable
sealed interface NodeValue {
    /** A power source: what it sends. */
    @Immutable
    data class Generating(val rw: Int) : NodeValue

    /** A power consumer: what it gets of what it needs, never more. */
    @Immutable
    data class Demand(val got: Int, val needed: Int) : NodeValue

    /** A store: its level, and for a battery the sign of what it takes in minus gives out. */
    @Immutable
    data class Level(val percent: Int, val trend: Int) : NodeValue

    /** A part that makes (+) or uses (−) water now. */
    @Immutable
    data class Water(val mlPerMinute: Int) : NodeValue

    /** Anything else: what it passes on. */
    @Immutable
    data class Passing(val rw: Int) : NodeValue

    /** A part whose every output is a pipe: the water it passes on. */
    @Immutable
    data class PassingWater(val mlPerMinute: Int) : NodeValue

    /** A container: how many of its [total] slots hold a stack. */
    @Immutable
    data class Slots(val used: Int, val total: Int) : NodeValue

    /** A conveyor: what its last run moved, by item, or why it is idle; neither before a run. */
    @Immutable
    data class Conveyor(val moved: List<ItemAmount>, val idle: ConveyorIdle?) : NodeValue

    /** A part that only routes items, like the industrial splitter: nothing of its own. */
    @Immutable
    data object ItemsOnly : NodeValue

    /** No catalog entry or no reading yet. */
    @Immutable
    data object Unknown : NodeValue
}

enum class PillState { NORMAL, OFF, ERROR }

@Immutable
data class WirePill(val text: String, val state: PillState)

/**
 * What [component] shows, first match wins: water it makes or uses now, the level of a store
 * that uses no power, what a source that uses no power generates, what a power consumer
 * gets, and else what it passes on, in ml/min when all its outputs are pipes. A pump is all
 * of these at once: it shows its water while it pumps and the power it lacks while it cannot.
 */
fun nodeValue(
    component: ElectricityComponent?,
    reading: ElementReading?,
    storage: StorageCatalog = StorageCatalog.Empty,
): NodeValue {
    if (component == null || reading == null) return NodeValue.Unknown
    // Industrial parts first: a container's adaptor draws power, but what it holds matters.
    reading.conveyor?.let { return NodeValue.Conveyor(it.lastMoved, it.idle) }
    reading.contents?.let { contents ->
        // An electric furnace short of its power shows that first: without it nothing smelts.
        val needsPower =
            IndustrialParts.containers[component.shortName] == ContainerRules.ELECTRIC_FURNACE
        if (needsPower && !reading.powered) {
            return NodeValue.Demand(min(reading.input, reading.needed), reading.needed)
        }
        val total = storage.containers[component.shortName]?.slots ?: 0
        return NodeValue.Slots(used = contents.size, total = total)
    }
    if (component.kinds == setOf(IoKind.INDUSTRIAL)) return NodeValue.ItemsOnly
    val usesPower = reading.needed > 0 && component.inputs.any { it.kind == IoKind.ELECTRIC }
    val level = reading.levelPercent
    return when {
        reading.waterPerSecond != 0.0 ->
            NodeValue.Water((reading.waterPerSecond * SECONDS_PER_MINUTE).roundToInt())
        level != null && !usesPower -> NodeValue.Level(
            percent = level,
            // A water store "filling" is not charging; only a battery gets a trend.
            trend = if (IoKind.FLUID in component.kinds) {
                0
            } else {
                (reading.input - reading.output).sign
            },
        )
        component.generation != null && !usesPower -> NodeValue.Generating(reading.output)
        usesPower -> NodeValue.Demand(min(reading.input, reading.needed), reading.needed)
        // A fluid link moves its amount every game-second (doc §10.1).
        component.outputs.isNotEmpty() && component.outputs.all { it.kind == IoKind.FLUID } ->
            NodeValue.PassingWater(reading.output * SECONDS_PER_MINUTE)
        else -> NodeValue.Passing(reading.output)
    }
}

/** [wire]'s pill: ERROR when a problem names it, OFF while it carries nothing. */
fun wirePill(wire: Wire, reading: WireReading?, problems: List<PlanProblem>): WirePill {
    val amount = reading?.amount ?: 0
    // A fluid link moves its amount every game-second (doc §10.1).
    val text = if (wire.kind == IoKind.FLUID) {
        "${amount * SECONDS_PER_MINUTE} ml/min"
    } else {
        "$amount rW"
    }
    val state = when {
        problems.any { it.wireId == wire.id } -> PillState.ERROR
        amount == 0 -> PillState.OFF
        else -> PillState.NORMAL
    }
    return WirePill(text, state)
}

/**
 * The text under the node; [charging] and [draining] are the translated trend words, [itemName]
 * names an item by short name and [idle] says why a conveyor is idle.
 */
fun NodeValue.text(
    charging: String,
    draining: String,
    itemName: (String) -> String = { it },
    idle: (ConveyorIdle) -> String = { "" },
): String = when (this) {
    is NodeValue.Generating -> "$rw rW"
    is NodeValue.Demand -> "$got / $needed rW"
    is NodeValue.Level -> when {
        trend > 0 -> "$percent% · $charging"
        trend < 0 -> "$percent% · $draining"
        else -> "$percent%"
    }
    is NodeValue.Water -> when {
        mlPerMinute > 0 -> "+$mlPerMinute ml/min"
        mlPerMinute < 0 -> "−${-mlPerMinute} ml/min"
        else -> "0 ml/min"
    }
    is NodeValue.Passing -> "$rw rW"
    is NodeValue.PassingWater -> "$mlPerMinute ml/min"
    is NodeValue.Slots -> "$used/$total"
    is NodeValue.Conveyor -> {
        val first = moved.firstOrNull()
        val reason = this.idle
        when {
            first != null -> "${first.amount} × ${itemName(first.item)}" +
                if (moved.size > 1) " +${moved.size - 1}" else ""
            reason != null -> idle(reason)
            else -> ""
        }
    }
    NodeValue.ItemsOnly, NodeValue.Unknown -> ""
}

/** The ring around the node: a store's level, a container's share of slots in use. */
fun NodeValue.ringPercent(): Int? = when (this) {
    is NodeValue.Level -> percent
    is NodeValue.Slots -> if (total > 0) used * 100 / total else 0
    else -> null
}
