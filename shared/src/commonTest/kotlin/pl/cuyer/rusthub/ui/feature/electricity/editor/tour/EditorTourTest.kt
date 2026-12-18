package pl.cuyer.rusthub.ui.feature.electricity.editor.tour

import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorTourTest {

    @Test
    fun `the editor tour walks add, wire, summary and simulate`() {
        val steps = ElectricityTour.EDITOR.steps
        val onScreen: Set<Any> = steps.toSet()
        val walked = generateSequence(nextTourStep(steps, null, onScreen)) {
            nextTourStep(steps, it, onScreen)
        }.toList()

        assertEquals(
            listOf(TourStep.ADD, TourStep.WIRE, TourStep.SUMMARY, TourStep.SIMULATE),
            walked,
        )
        assertTrue(isLastTourStep(steps, TourStep.SIMULATE, onScreen))
        assertFalse(isLastTourStep(steps, TourStep.SUMMARY, onScreen))
    }

    @Test
    fun `a step whose control is not on screen is skipped`() {
        val steps = ElectricityTour.SIMULATION.steps
        val onScreen: Set<Any> = setOf(TourStep.SPEED, TourStep.COLLAPSE)

        assertEquals(TourStep.SPEED, nextTourStep(steps, null, onScreen))
        assertEquals(TourStep.COLLAPSE, nextTourStep(steps, TourStep.SPEED, onScreen))
    }

    @Test
    fun `the last available step is the last one on screen`() {
        val steps = ElectricityTour.SIMULATION.steps
        val onScreen: Set<Any> = setOf(TourStep.SPEED, TourStep.CHART)

        assertTrue(isLastTourStep(steps, TourStep.CHART, onScreen))
        assertNull(nextTourStep(steps, TourStep.CHART, onScreen))
    }

    @Test
    fun `no step on screen means no tour`() {
        assertNull(nextTourStep(ElectricityTour.EDITOR.steps, null, emptySet()))
    }

    @Test
    fun `controls of the other tour are not steps of this one`() {
        val onScreen: Set<Any> = setOf(TourStep.SIMULATE, TourStep.SPEED)
        assertEquals(TourStep.SIMULATE, nextTourStep(ElectricityTour.EDITOR.steps, null, onScreen))
        assertNull(nextTourStep(ElectricityTour.EDITOR.steps, TourStep.SIMULATE, onScreen))
    }

    @Test
    fun `a step Reveal refuses is passed over`() = runTest {
        val steps = ElectricityTour.EDITOR.steps
        val onScreen: Set<Any> = steps.toSet()
        val asked = mutableListOf<TourStep>()

        val shown = revealNextStep(steps, TourStep.ADD, { onScreen }) { step ->
            asked += step
            step != TourStep.WIRE
        }

        assertEquals(TourStep.SUMMARY, shown)
        assertEquals(listOf(TourStep.WIRE, TourStep.SUMMARY), asked)
    }

    @Test
    fun `nothing is revealed when every step left is refused`() = runTest {
        val steps = ElectricityTour.SIMULATION.steps
        val onScreen: Set<Any> = steps.toSet()

        assertNull(revealNextStep(steps, null, { onScreen }) { false })
    }
}
