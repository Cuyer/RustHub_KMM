package pl.cuyer.rusthub.ui.feature.electricity.editor.tour

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.svenjacobs.reveal.Key
import com.svenjacobs.reveal.Reveal
import com.svenjacobs.reveal.RevealOverlayArrangement
import com.svenjacobs.reveal.RevealOverlayScope
import com.svenjacobs.reveal.RevealState
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.electricity_tour_add
import pl.cuyer.rusthub.electricity_tour_chart
import pl.cuyer.rusthub.electricity_tour_collapse
import pl.cuyer.rusthub.electricity_tour_done
import pl.cuyer.rusthub.electricity_tour_next
import pl.cuyer.rusthub.electricity_tour_simulate
import pl.cuyer.rusthub.electricity_tour_skip
import pl.cuyer.rusthub.electricity_tour_speed
import pl.cuyer.rusthub.electricity_tour_summary
import pl.cuyer.rusthub.electricity_tour_wire
import pl.cuyer.rusthub.ui.theme.spacing

/** Long enough for the screen's enter animation to settle before the screen dims. */
private const val TOUR_START_DELAY_MS = 500L

/** A pause before looking again, when Reveal turned down every control on screen. */
private const val TOUR_RETRY_MS = 100L

/** Set when the tour ends on purpose, so its hiding is not taken for a control leaving. */
private class TourWalk {
    var ending = false
}

private val CardMaxWidth = 360.dp

/**
 * Runs the guided [tour] over [content] (doc §10.11): each step dims the screen around its
 * control, which marks itself with [tourTarget], and shows a card beside it. A tap anywhere,
 * on the control too, or Next goes on; Skip and Back end the tour.
 *
 * The tour starts once [enabled] (no sheet, dialog or automated run in the way) and its first
 * control is on screen, then reports [onShown]; it ends with [onFinished]. A step whose control
 * is not on screen is left out. [wide] puts the simulation steps' cards beside the side panel.
 */
@Composable
internal fun EditorTourHost(
    tour: ElectricityTour?,
    enabled: Boolean,
    wide: Boolean,
    onShown: () -> Unit,
    onFinished: (skipped: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Not saveable: the view model keeps the tour, and a recreated screen starts it over.
    val state = remember { RevealState() }
    val scope = rememberCoroutineScope()
    val latestOnShown by rememberUpdatedState(onShown)
    val latestOnFinished by rememberUpdatedState(onFinished)
    val steps = tour?.steps.orEmpty()
    val latestSteps by rememberUpdatedState(steps)
    val walk = remember { TourWalk() }

    val finish: (Boolean) -> Unit = { skipped ->
        walk.ending = true
        scope.launch {
            state.hide()
            latestOnFinished(skipped)
        }
    }
    val advance: (Key) -> Unit = { key ->
        scope.launch {
            val next = revealNextStep(
                steps = latestSteps,
                current = key as? TourStep,
                onScreen = { state.revealableKeys },
                tryReveal = { step -> state.tryReveal(step) },
            )
            if (next == null) finish(false)
        }
    }

    LaunchedEffect(tour, enabled) {
        walk.ending = false
        if (tour == null || !enabled) {
            state.hide()
            return@LaunchedEffect
        }
        delay(TOUR_START_DELAY_MS)
        var shown = false
        while (true) {
            snapshotFlow { nextTourStep(tour.steps, null, state.revealableKeys) }
                .filterNotNull()
                .first()
            val first = revealNextStep(
                steps = tour.steps,
                current = null,
                onScreen = { state.revealableKeys },
                tryReveal = { step -> state.tryReveal(step) },
            )
            if (first == null) {
                delay(TOUR_RETRY_MS)
                continue
            }
            if (!shown) {
                shown = true
                latestOnShown()
            }
            // Reveal hides itself when the control it points at leaves the screen, as the
            // panels swap on a rotation: the walk starts over rather than end unannounced.
            snapshotFlow { state.isVisible }.first { !it }
            if (walk.ending) return@LaunchedEffect
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = state.isVisible,
        onBackCompleted = { finish(true) },
    )

    CompositionLocalProvider(LocalEditorTour provides state) {
        Reveal(
            modifier = modifier,
            revealState = state,
            onRevealableClick = advance,
            onOverlayClick = advance,
            overlayContent = { key ->
                val step = key as? TourStep
                if (step != null) {
                    TourCard(
                        text = stringResource(step.text),
                        last = isLastTourStep(latestSteps, step, state.revealableKeys),
                        onSkip = { finish(true) },
                        onNext = { advance(step) },
                        modifier = placeCard(step, wide)
                            .padding(spacing.medium)
                            .widthIn(max = CardMaxWidth),
                    )
                }
            },
        ) {
            content()
        }
    }
}

/**
 * Above the control, as most sit low on the screen; below ▶ in the top bar; beside the side
 * panel for the simulation steps on a wide screen.
 */
private fun RevealOverlayScope.placeCard(step: TourStep, wide: Boolean): Modifier = when {
    wide && step in ElectricityTour.SIMULATION.steps -> Modifier.align(
        RevealOverlayArrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
        confineHeight = false,
    )
    step == TourStep.SIMULATE -> Modifier.align(
        RevealOverlayArrangement.Bottom,
        horizontalAlignment = Alignment.End,
        confineWidth = false,
    )
    else -> Modifier.align(
        RevealOverlayArrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
        confineWidth = false,
    )
}

/** The step's text with Skip and Next, or only Done on the last step. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TourCard(
    text: String,
    last: Boolean,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                // Read out as each step appears.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Row(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                if (!last) {
                    TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes()) {
                        Text(text = stringResource(SharedRes.strings.electricity_tour_skip))
                    }
                }
                Button(onClick = onNext, shapes = ButtonDefaults.shapes()) {
                    Text(
                        text = stringResource(
                            if (last) {
                                SharedRes.strings.electricity_tour_done
                            } else {
                                SharedRes.strings.electricity_tour_next
                            },
                        ),
                    )
                }
            }
        }
    }
}

private val TourStep.text: StringResource
    get() = when (this) {
        TourStep.ADD -> SharedRes.strings.electricity_tour_add
        TourStep.WIRE -> SharedRes.strings.electricity_tour_wire
        TourStep.SUMMARY -> SharedRes.strings.electricity_tour_summary
        TourStep.SIMULATE -> SharedRes.strings.electricity_tour_simulate
        TourStep.SPEED -> SharedRes.strings.electricity_tour_speed
        TourStep.CHART -> SharedRes.strings.electricity_tour_chart
        TourStep.COLLAPSE -> SharedRes.strings.electricity_tour_collapse
    }
