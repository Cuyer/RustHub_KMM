package pl.cuyer.rusthub.ui.feature.electricity.editor.tour

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.svenjacobs.reveal.RevealShape
import com.svenjacobs.reveal.RevealState
import com.svenjacobs.reveal.revealable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour

/** A control the guided tour points at; the Reveal key of that control. */
enum class TourStep { ADD, WIRE, SUMMARY, SIMULATE, SPEED, CHART, COLLAPSE }

private val EditorSteps = listOf(TourStep.ADD, TourStep.WIRE, TourStep.SUMMARY, TourStep.SIMULATE)
private val SimulationSteps = listOf(TourStep.SPEED, TourStep.CHART, TourStep.COLLAPSE)

/** The tour's steps in order; a step whose control is not on screen is left out. */
val ElectricityTour.steps: List<TourStep>
    get() = when (this) {
        ElectricityTour.EDITOR -> EditorSteps
        ElectricityTour.SIMULATION -> SimulationSteps
    }

/**
 * The step after [current] (the first one when null) whose control is [onScreen]: the keys
 * Reveal knows. Null when the tour has nothing more to show.
 */
fun nextTourStep(steps: List<TourStep>, current: TourStep?, onScreen: Set<Any>): TourStep? {
    val from = if (current == null) 0 else steps.indexOf(current) + 1
    return steps.drop(from).firstOrNull { it in onScreen }
}

/**
 * Reveals the first step after [current] that [tryReveal] takes, passing over a step whose
 * control left the screen since [onScreen] was read. Returns it, or null when none is left.
 */
suspend fun revealNextStep(
    steps: List<TourStep>,
    current: TourStep?,
    onScreen: () -> Set<Any>,
    tryReveal: suspend (TourStep) -> Boolean,
): TourStep? {
    var candidate = nextTourStep(steps, current, onScreen())
    while (candidate != null) {
        if (tryReveal(candidate)) return candidate
        candidate = nextTourStep(steps, candidate, onScreen())
    }
    return null
}

/** Whether [current] is the last step there is to show: its button says "Done". */
fun isLastTourStep(steps: List<TourStep>, current: TourStep, onScreen: Set<Any>): Boolean =
    nextTourStep(steps, current, onScreen) == null

/** The tour's Reveal state, for the controls it points at; null outside the editor. */
val LocalEditorTour = staticCompositionLocalOf<RevealState?> { null }

/** Marks this control as [step]'s target, when a tour is around to point at it. */
fun Modifier.tourTarget(state: RevealState?, step: TourStep): Modifier =
    if (state == null) {
        this
    } else {
        revealable(key = step, state = state, shape = step.shape, padding = TargetPadding)
    }

private val TargetPadding = PaddingValues(6.dp)

private val TourStep.shape: RevealShape
    get() = when (this) {
        TourStep.SIMULATE, TourStep.COLLAPSE -> RevealShape.Circle
        TourStep.ADD, TourStep.WIRE -> RevealShape.RoundRect(16.dp)
        TourStep.SUMMARY, TourStep.SPEED, TourStep.CHART -> RevealShape.RoundRect(12.dp)
    }
