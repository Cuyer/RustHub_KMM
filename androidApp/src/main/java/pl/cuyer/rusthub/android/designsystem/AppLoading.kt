package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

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
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator()
    }
}
