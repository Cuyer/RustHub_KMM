package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ItemToken
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.TOKEN_FLIGHT_MS

/** The board's frame clock while nothing flies: no token starts on it. */
internal const val NO_FRAME = -1L

/**
 * How far along each of [tokens] is at the frame time [nowMs], from 0 to 1, counted from the
 * first live frame that drew it. [starts] keeps those first frames between draws and forgets
 * tokens that are gone. A token that has arrived is left out, and none starts on [NO_FRAME]:
 * a stale clock would put a new token past its flight before it is ever drawn.
 */
internal fun tokenProgress(
    tokens: List<ItemToken>,
    nowMs: Long,
    starts: MutableMap<Long, Long>,
): List<Pair<ItemToken, Float>> {
    starts.keys.retainAll(tokens.mapTo(HashSet()) { it.id })
    if (nowMs == NO_FRAME) return emptyList()
    return tokens.mapNotNull { token ->
        val progress = (nowMs - starts.getOrPut(token.id) { nowMs }).toFloat() / TOKEN_FLIGHT_MS
        if (progress >= 1f) null else token to progress
    }
}
