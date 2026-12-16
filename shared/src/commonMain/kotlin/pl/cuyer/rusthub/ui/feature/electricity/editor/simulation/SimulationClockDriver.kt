package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * Drives the run's clock (plan ruling 6): while [running], about every 100 ms it reports the
 * real seconds since the last report, timed by frames. Frames stop in the background, so the
 * run pauses by itself; the ViewModel caps a long gap at half a second.
 */
@Composable
internal fun SimulationClockDriver(running: Boolean, onTick: (Double) -> Unit) {
    val latest = rememberUpdatedState(onTick)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            delay(TICK_MS)
            val now = withFrameNanos { it }
            latest.value((now - last) / NANOS_PER_SECOND)
            last = now
        }
    }
}

private const val TICK_MS = 100L
private const val NANOS_PER_SECOND = 1_000_000_000.0
