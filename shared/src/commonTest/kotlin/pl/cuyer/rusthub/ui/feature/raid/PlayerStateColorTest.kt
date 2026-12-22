package pl.cuyer.rusthub.ui.feature.raid

import pl.cuyer.rusthub.ui.theme.ContrastCase
import pl.cuyer.rusthub.ui.theme.PersonaColorsDark
import pl.cuyer.rusthub.ui.theme.PersonaColorsLight
import pl.cuyer.rusthub.ui.theme.TEXT_FLOOR
import pl.cuyer.rusthub.ui.theme.assertContrast
import pl.cuyer.rusthub.ui.theme.darkScheme
import pl.cuyer.rusthub.ui.theme.lightScheme
import kotlin.test.Test

class PlayerStateColorTest {

    /** Picking a player tints the row, and the state colours were chosen for the plain one. */
    @Test
    fun `a Steam state reads on the row of a picked player and of any other`() {
        assertContrast(
            listOf(
                Triple("light", lightScheme, PersonaColorsLight),
                Triple("dark", darkScheme, PersonaColorsDark),
            ).flatMap { (theme, scheme, palette) ->
                (OFFLINE..LOOKING_TO_PLAY).flatMap { state ->
                    listOf(
                        ContrastCase(
                            name = "$theme state $state, picked",
                            color = playerStateColor(state, picked = true, scheme, palette),
                            ground = scheme.secondaryContainer,
                            floor = TEXT_FLOOR,
                        ),
                        ContrastCase(
                            name = "$theme state $state",
                            color = playerStateColor(state, picked = false, scheme, palette),
                            ground = scheme.surfaceContainer,
                            floor = TEXT_FLOOR,
                        ),
                    )
                }
            },
        )
    }

    private companion object {
        /** The first and the last of Steam's seven `personastate` values. */
        const val OFFLINE = 0
        const val LOOKING_TO_PLAY = 6
    }
}
