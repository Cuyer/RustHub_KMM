package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

/**
 * When simulation mode asks for a new forecast (plan ruling 3). Without new input a forecast
 * stays exact, so it is not re-run with time: only at the start, [debounceMs] after the last
 * action or rain change, and once the run has gone [CHART_WINDOW_HOURS] past the forecast's
 * start, where the chart would need hours the old one does not cover.
 */
class ForecastSchedule(private val debounceMs: Long = 300) {

    /**
     * [lastFromSeconds] is where the last forecast started, null before the first;
     * [dirtySinceMs] when an action came after it, null without one; [elapsedHours] maps game
     * seconds to in-game hours since the start.
     */
    fun due(
        lastFromSeconds: Double?,
        nowSeconds: Double,
        dirtySinceMs: Long?,
        nowMs: Long,
        elapsedHours: (Double) -> Double,
    ): Boolean {
        if (lastFromSeconds == null) return true
        if (dirtySinceMs != null && nowMs - dirtySinceMs >= debounceMs) return true
        val gone = elapsedHours(nowSeconds) - elapsedHours(lastFromSeconds)
        return gone >= CHART_WINDOW_HOURS - HOURS_EPSILON
    }

    private companion object {
        /** Absorbs the binary error of hours mapped to game seconds and back. */
        const val HOURS_EPSILON = 1e-6
    }
}
