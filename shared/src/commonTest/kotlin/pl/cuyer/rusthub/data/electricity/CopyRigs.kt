package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.ceilinglight
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.largeFurnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.largeWoodBox
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfBroadcaster
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfReceiver
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterPurifier
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SlotStack

// Rigs for the simulation copy tests: every catalog part wired up and stirred by actions.

const val COPY_RIG_FPS = 60L

/** The frame the copy rigs' actions run to: a cycle past the last copy. */
const val COPY_RIG_END_FRAME = 216_013L + 3600L * COPY_RIG_FPS

/** The catalog with the test parts the rigs use. */
val copyRigCatalog: Map<String, ElectricityComponent> = CatalogFixtures.all +
    listOf(
        TestPulseSource.component,
        TestPulseSource.component3,
        TestPulseSource.component37,
        TestPulseSource.component53,
        TestTap.component,
    ).associateBy { it.shortName }

/** Every catalog item with a power or water port. */
val copyRigItems: List<ElectricityComponent> = CatalogFixtures.all.values.filter { item ->
    item.ports.any { it.kind == IoKind.ELECTRIC || it.kind == IoKind.FLUID }
}

fun copyRigSim(plan: ElectricityPlan): Simulation =
    simOf(plan, catalog = copyRigCatalog, factory = ::testFactory)

/**
 * [item] as "x": a 3 s pulse on its first power input and a 53 s one on every other, a small
 * water catcher on each water input, a ceiling light on each power output and a tap on each
 * water output.
 */
fun copyRig(item: ElectricityComponent): ElectricityPlan = PlanBuilder().apply {
    add(item, "x")
    var powerInputs = 0
    item.inputs.forEachIndexed { i, port ->
        when (port.kind) {
            IoKind.ELECTRIC -> {
                val pulse = if (powerInputs++ == 0) {
                    TestPulseSource.component3
                } else {
                    TestPulseSource.component53
                }
                add(pulse, "p$i")
                wire("p$i", "Power Out", "x", port.name)
            }
            IoKind.FLUID -> {
                add(waterCatcherSmall, "c$i")
                wire("c$i", "Water Out", "x", port.name)
            }
            else -> Unit
        }
    }
    item.outputs.forEachIndexed { i, port ->
        when (port.kind) {
            IoKind.ELECTRIC -> {
                add(ceilinglight, "l$i")
                wire("x", port.name, "l$i", "Power In")
            }
            IoKind.FLUID -> {
                add(TestTap.component, "t$i")
                wire("x", port.name, "t$i", "Water In")
            }
            else -> Unit
        }
    }
}.build(startHour = 18.0)

/** Two broadcasters and two receivers on one frequency, and a purifier fed by a catcher. */
fun radioAndPurifierRig(): ElectricityPlan = PlanBuilder().apply {
    add(TestPulseSource.component37, "p0")
    add(TestPulseSource.component53, "p1")
    add(electricRfBroadcaster, "b0")
    add(electricRfBroadcaster, "b1")
    add(electricRfReceiver, "r0")
    add(electricRfReceiver, "r1")
    add(ceilinglight, "l0")
    add(ceilinglight, "l1")
    add(CatalogFixtures.genericSource, "g0")
    add(CatalogFixtures.genericSource, "g1")
    wire("p0", "Power Out", "b0", "Power In")
    wire("p1", "Power Out", "b1", "Power In")
    wire("g0", "Power Out A", "r0", "Power In")
    wire("g1", "Power Out A", "r1", "Power In")
    wire("r0", "Power Out", "l0", "Power In")
    wire("r1", "Power Out", "l1", "Power In")
    add(waterCatcherSmall, "c")
    add(waterPurifier, "purifier")
    add(TestTap.component, "t")
    wire("c", "Water Out", "purifier", "Water In")
    wire("purifier", "Water Out", "t", "Water In")
}.build(startHour = 18.0)

/**
 * Conveyor "x" (doc §11): two boxes through a combiner into it, and out through a splitter
 * to a box and two furnaces; conveyor "y" takes that box's items back to the second source.
 * "x" filters Metal Ore with a buffer, a keep and a max, and the rest by category; 37 s and
 * 53 s pulses on its Turn On and Turn Off, and a ceiling light on its Passthrough.
 */
fun industrialCopyRig(): ElectricityPlan = PlanBuilder().apply {
    add(CatalogFixtures.genericSource, "g")
    add(TestPulseSource.component37, "p0")
    add(TestPulseSource.component53, "p1")
    val filters = listOf(
        ConveyorFilter("metal.ore", maxInDestination = 3000, buffer = 256, keepInSource = 100),
        ConveyorFilter(category = "Resources", maxInDestination = 2500),
    )
    val conveyor = ConveyorSettings(filters = filters)
    add(industrialConveyor, "x", ElementSettings(switchedOn = true, conveyor = conveyor))
    add(industrialConveyor, "y", ElementSettings(switchedOn = true))
    add(largeWoodBox, "a1", ElementSettings(contents = stacks("metal.ore" to 6, "wood" to 4)))
    add(woodBox, "a2", ElementSettings(contents = stacks("stones" to 5, "sulfur.ore" to 3)))
    add(industrialCombiner, "cb")
    add(industrialSplitter, "sp")
    add(woodBox, "b1")
    add(furnace, "b2")
    add(largeFurnace, "b3")
    add(ceilinglight, "l0")
    wire("g", "Power Out A", "x", "Power In")
    wire("g", "Power Out B", "y", "Power In")
    wire("p0", "Power Out", "x", "Turn On")
    wire("p1", "Power Out", "x", "Turn Off")
    wire("x", "Passthrough", "l0", "Power In")
    wire("a1", "Industrial Out", "cb", "Industrial In 1")
    wire("a2", "Industrial Out", "cb", "Industrial In 2")
    wire("cb", "Industrial Out", "x", "Industrial Input")
    wire("x", "Industrial Output", "sp", "Industrial In")
    wire("sp", "Industrial Out 1", "b1", "Industrial In")
    wire("sp", "Industrial Out 2", "b2", "Industrial In")
    wire("sp", "Industrial Out 3", "b3", "Industrial In")
    wire("b1", "Industrial Out", "y", "Industrial Input")
    wire("y", "Industrial Output", "a2", "Industrial In")
}.build(startHour = 18.0)

/** Full stacks of 1000, in order from slot 0: [count] of each item. */
private fun stacks(vararg counts: Pair<String, Int>): List<SlotStack> =
    counts.flatMap { (item, count) -> List(count) { item } }
        .mapIndexed { slot, item -> SlotStack(slot, item, 1000) }

/** At their frames: toggles and presses of "x", a pause of the first pulse, and rain. */
val copyRigActions: List<Pair<Long, PlayerAction>> = buildList {
    var second = 120L
    while (second * COPY_RIG_FPS < COPY_RIG_END_FRAME) {
        add(second * COPY_RIG_FPS to PlayerAction.Toggle("x"))
        add((second + 60) * COPY_RIG_FPS to PlayerAction.Press("x"))
        second += 120
    }
    add(600L * COPY_RIG_FPS to PlayerAction.Toggle("p0"))
    add(900L * COPY_RIG_FPS to PlayerAction.Toggle("p0"))
    add(1800L * COPY_RIG_FPS to PlayerAction.SetRain(true))
    add(2400L * COPY_RIG_FPS to PlayerAction.SetRain(false))
}.sortedBy { it.first }
