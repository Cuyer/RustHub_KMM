package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ItemToken
import kotlin.test.Test
import kotlin.test.assertEquals

class TokenFlightTest {

    private fun token(id: Long) = ItemToken(id, listOf("w1"), "metal.ore", startMs = 0)

    @Test
    fun `a token waits for the first live frame, then flies for 1_2 s`() {
        val starts = HashMap<Long, Long>()
        val tokens = listOf(token(1))

        assertEquals(emptyList(), tokenProgress(tokens, NO_FRAME, starts))
        assertEquals(emptyMap(), starts)
        assertEquals(listOf(0f), tokenProgress(tokens, 5_000, starts).map { it.second })
        assertEquals(listOf(0.5f), tokenProgress(tokens, 5_600, starts).map { it.second })
        assertEquals(emptyList(), tokenProgress(tokens, 6_200, starts))
    }

    @Test
    fun `a token that is gone forgets its start`() {
        val starts = HashMap<Long, Long>()
        tokenProgress(listOf(token(1)), 5_000, starts)

        tokenProgress(listOf(token(2)), 5_100, starts)

        assertEquals(setOf(2L), starts.keys)
    }
}
