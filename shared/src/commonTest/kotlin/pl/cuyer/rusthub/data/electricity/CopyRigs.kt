package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.ceilinglight
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfBroadcaster
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfReceiver
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterPurifier
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction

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
