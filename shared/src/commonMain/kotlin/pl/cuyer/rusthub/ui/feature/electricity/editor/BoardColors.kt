package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import pl.cuyer.rusthub.domain.model.electricity.WireColor
import pl.cuyer.rusthub.ui.theme.isDark

/**
 * What the board takes from the theme: its ground, and everything that has to show on it.
 *
 * The neutral parts are Material roles, so the board follows the light, the dark and the
 * wallpaper's scheme like the screens round it. What means something by itself - power, water,
 * a lamp's light - has a light and a dark value.
 *
 * Wires, pipes and ports keep the game's colours in both themes ([BoardPalette]). On the dark
 * ground those stand by themselves; on a light one a yellow or a white wire cannot, so there
 * [casing] and [portRim] are dark and give every one of them its edge.
 */
@Immutable
internal class BoardColors(scheme: ColorScheme) {

    private val isDark = scheme.isDark

    private fun byTheme(light: Color, dark: Color): Color = if (isDark) dark else light

    val ground = scheme.surface
    val gridDot = scheme.surfaceContainerHighest

    val nodeFill = scheme.surfaceContainerHigh
    val nodeStroke = scheme.outlineVariant
    val label = scheme.onSurfaceVariant
    val muted = scheme.outline

    val casing = byTheme(light = scheme.onSurfaceVariant, dark = scheme.surfaceContainerLowest)
    val portRim = byTheme(light = scheme.onSurfaceVariant, dark = scheme.surface)

    val pillFill = byTheme(
        light = scheme.surfaceContainerLowest,
        dark = scheme.surfaceContainerHigh,
    )
    val pillStroke = scheme.outlineVariant
    val pillText = byTheme(light = Color(0xFF674B00), dark = Color(0xFFF2C14B))
    val waterPillFill = byTheme(light = Color(0xFFE3F1F7), dark = Color(0xFF10202A))
    val waterPillStroke = byTheme(light = Color(0xFF5C9BB5), dark = Color(0xFF1E5A73))
    val waterPillText = byTheme(light = Color(0xFF0E5673), dark = Color(0xFF8FD3EE))

    val error = scheme.error
    val onError = scheme.onError
    val errorPillStroke = byTheme(light = scheme.error, dark = scheme.errorContainer)

    val ringTrack = scheme.surfaceContainerHighest
    val charge = scheme.secondary
    val spray = byTheme(light = Color(0xFF1F7AA8), dark = Color(0xFF8FD3EE))
    val waterLine = byTheme(light = Color(0xFF1F7AA8), dark = BoardPalette.Pipe)

    val switchOn = byTheme(light = Color(0xFF2FB552), dark = Color(0xFF6EE07A))

    /** Selection, the pending port and the lit ports of a connection in progress. */
    val accent = byTheme(light = Color(0xFFB77900), dark = Color(0xFFF2C14B))

    /** The band under a selected wire. */
    val wireSelection = accent.copy(alpha = if (isDark) 0.35f else 0.55f)

    /** A light ground swallows a pale light, so there the glows are deeper and denser. */
    val glowCoreAlpha = if (isDark) 0.55f else 0.75f
    val glowEdgeAlpha = if (isDark) 0.35f else 0.6f

    fun glow(tint: GlowTint): Color = when (tint) {
        GlowTint.WARM -> byTheme(light = Color(0xFFFFB300), dark = Color(0xFFFFD27A))
        GlowTint.COOL -> byTheme(light = Color(0xFF6DB9F5), dark = Color(0xFFCFE6FF))
        GlowTint.RED -> Color(0xFFFF5A4E)
        GlowTint.GREEN -> byTheme(light = Color(0xFF35C24A), dark = Color(0xFF6EE07A))
        GlowTint.BLUE -> byTheme(light = Color(0xFF3F86F5), dark = Color(0xFF5AA0FF))
        GlowTint.AMBER -> byTheme(light = Color(0xFFFF8A00), dark = Color(0xFFFFA63D))
        GlowTint.NEON -> byTheme(light = Color(0xFFFF4FCB), dark = Color(0xFFFF6FD8))
    }

    /**
     * A power wire carrying nothing, drawn dashed and without a casing: the board's grey for the
     * default colour, else the wire's own colour pulled towards that grey, so a colour picked
     * before any power flows still shows. A light ground needs a darker grey to pull it to.
     */
    fun offWire(color: WireColor?): Color = when (color) {
        WireColor.GRAY, null -> muted
        else -> lerp(
            start = BoardPalette.wire(color),
            stop = byTheme(light = label, dark = muted),
            fraction = if (isDark) 0.45f else 0.6f,
        )
    }
}

@Composable
internal fun boardColors(): BoardColors {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme) { BoardColors(scheme) }
}
