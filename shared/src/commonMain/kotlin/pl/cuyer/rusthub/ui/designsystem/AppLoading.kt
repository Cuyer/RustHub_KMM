package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * RustHub loading language:
 *
 * - shimmer skeletons are reserved for first paint where layout is already known;
 * - `LoadingIndicator` is used for brief waits such as details, append, and button work;
 * - this blocking wavy overlay is reserved for longer operations that must prevent input.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppBlockingLoadingOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // The overlay only dimmed; it did not block. Everything underneath
            // stayed tappable, which on the subscription screen meant a second
            // Subscribe tap could land while a Play Billing purchase was already
            // in flight, and on settings a second Log out during sign-out.
            // Consuming on the Initial pass means children never see the event.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                            .changes
                            .forEach { it.consume() }
                    }
                }
            }
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator()
    }
}
