package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/**
 * The board's pointer handling: under the touch slop a tap, past it a press then drags, and a
 * second finger a pinch that cancels a move or connection.
 *
 * A finger held within the slop for the long-press timeout (see [BoardPress]) calls [onHold]
 * with what it holds and where it pressed, in screen dp; a held port is also named in
 * [overlay]. Letting go then does nothing more. Moving on past the slop calls [onHoldMoved]
 * and goes on as a press would: a wire from the port, the element follows, or the board pans.
 *
 * Screen positions become board units with the transform current at each event.
 * [interaction], [wireMode], [onHold], [onHoldMoved] and [onOutcome] are called at each event
 * but kept from the first, so pass lambdas that read state rather than captured values.
 *
 * A dropped element stays drawn at its drop until the plan moves it there: the caller clears
 * [overlay] when the plan changes, so the drop never flickers back for a frame.
 */
fun Modifier.boardGestures(
    transform: MutableState<BoardTransform>,
    interaction: () -> BoardInteraction,
    wireMode: () -> Boolean,
    overlay: MutableState<BoardOverlay>,
    onHold: (BoardHold, Offset) -> Unit,
    onHoldMoved: () -> Unit,
    onOutcome: (BoardOutcome) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = down.position
        val press = BoardPress(
            start = start,
            downAt = down.uptimeMillis,
            timeout = viewConfiguration.longPressTimeoutMillis,
            slop = viewConfiguration.touchSlop,
        )
        var lastUptime = down.uptimeMillis
        var gesture: BoardGesture = BoardGesture.Idle
        var tapping = true
        var held: BoardHold? = null

        fun board(position: Offset): Offset = transform.value.toBoard(position / density)

        fun hold(released: Boolean = false) {
            val hold = interaction().hold(board(start), transform.value.scale, wireMode())
                ?: return
            held = hold
            if (hold is BoardHold.Port) {
                // Once the finger is gone a port's bubble has nothing to show, nor a tick.
                if (released) return
                overlay.value = BoardOverlay(named = hold.ref)
            }
            onHold(hold, start / density)
        }

        while (true) {
            val wait = press.wait(lastUptime)
            val event = if (wait == null) {
                awaitPointerEvent()
            } else {
                withTimeoutOrNull(wait) { awaitPointerEvent() }
            }
            if (event == null) {
                if (press.timedOut()) hold()
                continue
            }
            val first = event.changes.first()
            lastUptime = first.uptimeMillis
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                // Let go at or past the timeout before any move told the time: still a hold.
                if (press.due(lastUptime)) hold(released = true)
                val at = board(first.position)
                val scale = transform.value.scale
                val model = interaction()
                val outcome = if (tapping && held != null) {
                    BoardOutcome.None
                } else if (tapping) {
                    model.tap(at, scale, wireMode())
                } else {
                    model.release(gesture, at, scale)
                }
                overlay.value = if (gesture is BoardGesture.Moving) {
                    model.overlay(model.drag(gesture, at, scale))
                } else {
                    BoardOverlay.None
                }
                onOutcome(outcome)
                break
            }
            if (pressed.size > 1) {
                press.cancel()
                tapping = false
                if (held != null) onHoldMoved()
                held = null
                gesture = BoardGesture.Panning
                overlay.value = BoardOverlay.None
                val centroid = event.calculateCentroid(useCurrent = true)
                transform.value = transform.value
                    .panned(event.calculatePan() / density)
                    .zoomed(event.calculateZoom(), centroid / density)
                event.changes.forEach { it.consume() }
                continue
            }
            val change = pressed.first()
            if (tapping) {
                if (press.moved(change.position, lastUptime)) hold()
                if (press.tapping) continue
                tapping = false
                if (held != null) onHoldMoved()
                gesture = interaction().press(board(start), transform.value.scale)
                overlay.value = BoardOverlay.None
            }
            if (gesture == BoardGesture.Panning) {
                transform.value = transform.value.panned(change.positionChange() / density)
            } else {
                val model = interaction()
                gesture = model.drag(gesture, board(change.position), transform.value.scale)
                overlay.value = model.overlay(gesture)
            }
            change.consume()
        }
    }
}
