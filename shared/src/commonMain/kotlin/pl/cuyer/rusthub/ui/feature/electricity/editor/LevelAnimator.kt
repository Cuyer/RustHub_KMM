package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.runtime.Stable

/** How long a store's ring takes to reach a new level. */
const val LEVEL_ANIMATION_NANOS = 300_000_000L

/**
 * Eases each store's level ring from the level it shows to a new one, linearly over
 * [durationNanos], instead of jumping (owner, 2026-12-16). A store seen for the first time
 * shows its level at once, so opening a plan animates nothing. Stable by identity: one per
 * board, mutated only from the frame loop.
 */
@Stable
class LevelAnimator(private val durationNanos: Long = LEVEL_ANIMATION_NANOS) {

    private class Track(var from: Float, var to: Float, var startNanos: Long)

    private val tracks = HashMap<String, Track>()

    /** Sets each store's new level at [nowNanos]; a store missing from [levels] is dropped. */
    fun retarget(levels: Map<String, Int>, nowNanos: Long) {
        tracks.keys.retainAll(levels.keys)
        for ((id, level) in levels) {
            val target = level.toFloat()
            val track = tracks[id]
            when {
                track == null -> tracks[id] = Track(target, target, nowNanos)
                track.to == target -> Unit
                else -> {
                    track.from = valueOf(track, nowNanos)
                    track.to = target
                    track.startNanos = nowNanos
                }
            }
        }
    }

    /** The level [id]'s ring shows at [nowNanos], null for a store it does not know. */
    fun level(id: String, nowNanos: Long): Float? = tracks[id]?.let { valueOf(it, nowNanos) }

    /** Whether any ring is still on its way at [nowNanos]. */
    fun isAnimating(nowNanos: Long): Boolean {
        for (track in tracks.values) {
            if (track.from != track.to && nowNanos - track.startNanos < durationNanos) return true
        }
        return false
    }

    private fun valueOf(track: Track, nowNanos: Long): Float {
        val share = ((nowNanos - track.startNanos).toFloat() / durationNanos).coerceIn(0f, 1f)
        return track.from + (track.to - track.from) * share
    }
}
