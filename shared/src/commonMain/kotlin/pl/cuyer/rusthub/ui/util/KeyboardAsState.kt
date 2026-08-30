package pl.cuyer.rusthub.ui.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity

/**
 * Multiplatform keyboard visibility: IME insets are state-backed, so reading
 * the bottom inset in composition tracks show/hide on both platforms.
 */
@Composable
fun keyboardAsState(): State<Boolean> {
    val density = LocalDensity.current
    return rememberUpdatedState(WindowInsets.ime.getBottom(density) > 0)
}
