package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset

/**
 * One finger's press on the board, judged by the events it sends. It is a tap while the finger
 * stays within [slop] of [start], and a tap held to [timeout] after [downAt] is due its hold
 * check, once. A finger never lies still on glass: it sends small moves all the time, so the
 * hold is judged by the time on each event, not only by a wait that no event cuts short.
 */
internal class BoardPress(
    private val start: Offset,
    downAt: Long,
    timeout: Long,
    private val slop: Float,
) {
    private val holdAt = downAt + timeout
    private var holdChecked = false

    var tapping: Boolean = true
        private set

    /** How long to wait after [uptime] for the hold, or null when no hold is to come. */
    fun wait(uptime: Long): Long? =
        if (tapping && !holdChecked) (holdAt - uptime).coerceAtLeast(0L) else null

    /** The finger moved to [position] at [uptime]: true when its hold is due now. */
    fun moved(position: Offset, uptime: Long): Boolean {
        if (!tapping) return false
        if ((position - start).getDistance() > slop) {
            tapping = false
            return false
        }
        return due(uptime)
    }

    /** True once, when the finger is still a tap at [uptime], at or past the timeout. */
    fun due(uptime: Long): Boolean {
        if (!tapping || holdChecked || uptime < holdAt) return false
        holdChecked = true
        return true
    }

    /** No event came before the wait ran out: the hold is due. */
    fun timedOut(): Boolean = due(holdAt)

    /** A second finger: no tap and no hold any more. */
    fun cancel() {
        tapping = false
    }
}
