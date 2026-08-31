package pl.cuyer.rusthub.ui.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity

/**
 * Multiplatform keyboard visibility: IME insets are state-backed, so reading
 * the bottom inset tracks show/hide on both platforms.
 *
 * The read is deliberately inside [derivedStateOf] rather than in composition.
 * The inset animates from 0 to its final height over the whole IME transition,
 * so reading it directly invalidated every caller — every text field on screen
 * — once per frame of that animation. Derived state re-reads the inset on each
 * frame but only notifies when the boolean actually crosses, which happens
 * twice per keyboard toggle.
 */
@Composable
fun keyboardAsState(): State<Boolean> {
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    return remember(density, imeInsets) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
}
