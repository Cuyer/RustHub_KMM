package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalMemorycell
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.poweredWaterPurifier
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.entity.level
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.INPUT_UNCONNECTED
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.NON_ROOT_SOURCE
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.NOT_WORKING
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.NO_FLUID_SOURCE
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.UNDERPOWERED
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.UNKNOWN_ELEMENT
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.industrial.boxToBox
import pl.cuyer.rusthub.data.electricity.industrial.ORE
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.CONVEYOR_NO_SOURCE
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.CONVEYOR_NO_DESTINATION
import kotlin.test.assertTrue
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType

/** Doc §3.11. */
class ProblemFinderTest {

    @Test
    fun `an electric furnace needs its power, a box does not`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(CatalogFixtures.electricFurnaceContainer, "f")
                add(CatalogFixtures.woodBox, "b")
            }.build(),
        )

        assertEquals(
            listOf(PlanProblem(PlanProblemType.INPUT_UNCONNECTED, elementId = "f")),
            ProblemFinder.find(sim),
        )
    }

    @Test
    fun `a conveyor without a source or a destination is a problem`() {
        val lone = PlanBuilder().apply {
            add(genericSource, "src")
            add(industrialConveyor, "cv", ElementSettings(switchedOn = true))
            wire("src", "Power Out A", "cv", "Power In")
        }.build()
        val alone = simOf(lone).apply { advanceSeconds(2.0) }
        val chain = simOf(boxToBox(listOf(SlotStack(0, ORE, 10)))).apply { advanceSeconds(2.0) }

        val found = ProblemFinder.find(alone)
        assertTrue(PlanProblem(CONVEYOR_NO_SOURCE, elementId = "cv") in found)
        assertTrue(PlanProblem(CONVEYOR_NO_DESTINATION, elementId = "cv") in found)
        assertTrue(
            ProblemFinder.find(chain).none {
                it.type == CONVEYOR_NO_SOURCE || it.type == CONVEYOR_NO_DESTINATION
            },
        )
    }

    @Test
    fun `INPUT_UNCONNECTED is reported`() {
        val problems = problemsAfter(2.0) {
            add(genericConsumer.copy(shortName = "gone"), "gone")
            add(genericConsumer, "c")
            add(waterBarrel, "b")
        }

        assertEquals(
            listOf(
                PlanProblem(UNKNOWN_ELEMENT, elementId = "gone"),
                PlanProblem(INPUT_UNCONNECTED, elementId = "c"),
            ),
            problems,
        )
    }

    @Test
    fun `UNDERPOWERED is reported`() {
        val problems = problemsAfter(2.0) {
            add(genericSource, "g")
            add(electricalBranch, "br", ElementSettings(branchAmount = 4))
            add(genericConsumer, "c")
            add(waterBarrel, "b")
            add(waterBarrel, "under")
            wire("g", "Power Out A", "br", "Power In")
            wire("br", "Branch Out", "c", "Power In")
            wire("b", "Water Out", "under", "Water In")
        }

        assertEquals(listOf(PlanProblem(UNDERPOWERED, elementId = "c")), problems)
    }

    @Test
    fun `a consumer that gets nothing is off, not underpowered`() {
        val problems = problemsAfter(2.0) {
            add(genericSource, "g")
            add(electricSwitch, "off")
            add(genericConsumer, "c")
            wire("g", "Power Out A", "off", "Power In")
            wire("off", "Power Out", "c", "Power In")
        }

        assertEquals(emptyList(), problems)
    }

    @Test
    fun `NON_ROOT_SOURCE is reported`() {
        val problems = problemsAfter(2.0) {
            add(genericSource, "g")
            add(electricalBranch, "br")
            add(electricalCombiner, "rc")
            wire("g", "Power Out A", "br", "Power In")
            wire("br", "Power Out", "rc", "Root Power 1")
            wire("g", "Power Out B", "rc", "Root Power 2")
        }

        assertEquals(listOf(PlanProblem(NON_ROOT_SOURCE, elementId = "rc")), problems)
    }

    @Test
    fun `NO_FLUID_SOURCE is reported`() {
        val problems = problemsAfter(2.0) {
            add(waterBarrel, "b")
            add(electricSprinkler, "dry")
            add(poweredWaterPurifier, "p", level(10, SALT))
            add(electricSprinkler, "below")
            wire("b", "Water Out", "dry", "Water In")
            wire("p", "Water Out", "below", "Water In")
        }

        assertEquals(
            listOf(PlanProblem(NO_FLUID_SOURCE, elementId = "dry")),
            problems.filter { it.type == NO_FLUID_SOURCE },
        )
    }

    @Test
    fun `NOT_WORKING is reported`() {
        val problems = problemsAfter(3.0) {
            add(electricGeneratorSmall, "p")
            add(electricalMemorycell, "m")
            add(electricalBranch, "b1")
            add(electricalBranch, "b2")
            wire("p", "Power Output 1", "m", "Power In")
            wire("m", "Output", "b1", "Power In")
            wire("b1", "Power Out", "m", "Reset")
            wire("m", "Inverted Output", "b2", "Power In")
            wire("b2", "Power Out", "m", "Set")
        }

        assertEquals(listOf(PlanProblem(NOT_WORKING, elementId = "m")), problems)
    }

    @Test
    fun `a healthy circuit has no problems`() {
        val problems = problemsAfter(2.0) {
            add(genericSource, "g")
            add(genericConsumer, "c")
            add(waterpump, "pump")
            add(waterBarrel, "b", level(1))
            add(electricSprinkler, "s")
            wire("g", "Power Out A", "c", "Power In")
            wire("g", "Power Out B", "pump", "Power In")
            wire("pump", "Water Output", "b", "Water In")
            wire("b", "Water Out", "s", "Water In")
        }

        assertEquals(emptyList(), problems)
    }

    /** The problems of [plan] after [seconds]. */
    private fun problemsAfter(seconds: Double, plan: PlanBuilder.() -> Unit): List<PlanProblem> {
        val sim = simOf(PlanBuilder().apply(plan).build())
        sim.advanceSeconds(seconds)
        return ProblemFinder.find(sim)
    }
}
