package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test

class ColorSchemeContrastTest {

    private val schemes = listOf("light" to lightScheme, "dark" to darkScheme)

    /** Every tier a card, a sheet, a bar or a field can put under content. */
    private fun ColorScheme.surfaces(): List<Pair<String, Color>> = listOf(
        "surface" to surface,
        "surfaceVariant" to surfaceVariant,
        "surfaceContainerLowest" to surfaceContainerLowest,
        "surfaceContainerLow" to surfaceContainerLow,
        "surfaceContainer" to surfaceContainer,
        "surfaceContainerHigh" to surfaceContainerHigh,
        "surfaceContainerHighest" to surfaceContainerHighest,
    )

    private fun onEverySurface(
        roles: ColorScheme.() -> List<Pair<String, Color>>,
        floor: Float,
    ): List<ContrastCase> = schemes.flatMap { (theme, scheme) ->
        scheme.roles().flatMap { (role, color) ->
            scheme.surfaces().map { (surface, ground) ->
                ContrastCase("$theme $role on $surface", color, ground, floor)
            }
        }
    }

    @Test
    fun `text and accent roles read on every surface tier`() {
        assertContrast(
            onEverySurface(
                roles = {
                    listOf(
                        "onSurface" to onSurface,
                        "onSurfaceVariant" to onSurfaceVariant,
                        "primary" to primary,
                        "secondary" to secondary,
                        "tertiary" to tertiary,
                        "error" to error,
                    )
                },
                floor = TEXT_FLOOR,
            ),
        )
    }

    @Test
    fun `an outline shows on every surface tier`() {
        assertContrast(onEverySurface(roles = { listOf("outline" to outline) }, GRAPHIC_FLOOR))
    }

    @Test
    fun `content reads on its own container`() {
        assertContrast(
            schemes.flatMap { (theme, scheme) ->
                with(scheme) {
                    listOf(
                        Triple("primary", onPrimary, primary),
                        Triple("primaryContainer", onPrimaryContainer, primaryContainer),
                        Triple("secondary", onSecondary, secondary),
                        Triple("secondaryContainer", onSecondaryContainer, secondaryContainer),
                        Triple("tertiary", onTertiary, tertiary),
                        Triple("tertiaryContainer", onTertiaryContainer, tertiaryContainer),
                        Triple("error", onError, error),
                        Triple("errorContainer", onErrorContainer, errorContainer),
                        Triple("inverseSurface", inverseOnSurface, inverseSurface),
                        Triple("snackbar action on inverseSurface", inversePrimary, inverseSurface),
                    )
                }.map { (name, color, ground) ->
                    ContrastCase("$theme $name", color, ground, TEXT_FLOOR)
                }
            },
        )
    }

    /**
     * An accent container marks a state or a part - the selected tab, a section's title band, a
     * selected row - so it has to stand off the surface it lies on at least as far as one surface
     * tier stands off the next. The light tiers were widened on 2026-09-02 and left the accents
     * behind: a selected raid differed from its neighbours by 1.05:1.
     */
    @Test
    fun `an accent container stands a tier off the surfaces it lies on`() {
        assertContrast(
            schemes.flatMap { (theme, scheme) ->
                with(scheme) {
                    val containers = listOf(
                        "primaryContainer" to primaryContainer,
                        "secondaryContainer" to secondaryContainer,
                        "tertiaryContainer" to tertiaryContainer,
                        "errorContainer" to errorContainer,
                    )
                    val grounds = listOf(
                        "surface" to surface,
                        "surfaceContainerLow" to surfaceContainerLow,
                        "surfaceContainer" to surfaceContainer,
                        "surfaceContainerHigh" to surfaceContainerHigh,
                    )
                    containers.flatMap { (name, color) ->
                        grounds.map { (surface, ground) ->
                            ContrastCase("$theme $name on $surface", color, ground, TIER_STEP)
                        }
                    }
                }
            },
        )
    }

    private companion object {
        /** The least two neighbouring light surface tiers differ by (Color.kt). */
        const val TIER_STEP = 1.1f
    }
}
