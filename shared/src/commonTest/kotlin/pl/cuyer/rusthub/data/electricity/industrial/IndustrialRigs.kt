package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.engine.industrial.ItemContainer
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.fail

// Rigs for the industrial tests (doc §11): boxes on a conveyor, and the items they hold.

const val ORE = "metal.ore"
const val SULFUR_ORE = "sulfur.ore"
const val STONES = "stones"
const val WOOD = "wood"
const val HATCHET = "hatchet"

/** How many frames the stepping helpers try before they give up. */
private const val LIMIT = 3_000

/**
 * Box "a" → conveyor "cv" → box "b". "src" feeds the conveyor 100 rW unless [powered] is
 * false, and the conveyor is set to start on unless [startOn] is false.
 */
fun boxToBox(
    source: List<SlotStack>,
    settings: ConveyorSettings = ConveyorSettings(),
    destination: ElectricityComponent = woodBox,
    destinationContents: List<SlotStack> = emptyList(),
    sourceBox: ElectricityComponent = woodBox,
    powered: Boolean = true,
    startOn: Boolean = true,
    more: PlanBuilder.() -> Unit = {},
): ElectricityPlan = PlanBuilder().apply {
    add(genericSource, "src")
    add(sourceBox, "a", ElementSettings(contents = source))
    add(industrialConveyor, "cv", ElementSettings(switchedOn = startOn, conveyor = settings))
    add(destination, "b", ElementSettings(contents = destinationContents))
    if (powered) wire("src", "Power Out A", "cv", "Power In")
    wire("a", "Industrial Out", "cv", "Industrial Input")
    wire("cv", "Industrial Output", "b", "Industrial In")
    more()
}.build()

fun Simulation.container(id: String): ItemContainer =
    (entity(id) as IndustrialStorageAdaptor).container

/** How much of [item] container [id] holds. */
fun Simulation.amount(id: String, item: String = ORE): Int =
    container(id).stacks().filter { it.item == item }.sumOf { it.amount }

/** Steps until conveyor [id] is on; returns that frame. */
fun Simulation.untilOn(id: String = "cv"): Long {
    repeat(LIMIT) {
        stepFrame()
        if (entity(id)?.isOn == true) return frame
    }
    fail("$id never turned on")
}

/** Steps to the next run that moves something; returns its frame. */
fun Simulation.untilMove(): Long {
    val before = transfers.size
    repeat(LIMIT) {
        stepFrame()
        if (transfers.size > before) return frame
    }
    fail("nothing moved")
}
