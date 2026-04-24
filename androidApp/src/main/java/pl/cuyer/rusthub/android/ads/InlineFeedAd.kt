package pl.cuyer.rusthub.android.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.paging.LoadState
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private const val INLINE_AD_STABILIZATION_DELAY_MS = 300L

@Composable
fun rememberInlineAdStableGate(
    showAds: Boolean,
    hasEnoughOrganicItems: Boolean,
    refreshState: LoadState,
    hasFailed: Boolean,
): Boolean {
    var stableGateOpen by remember { mutableStateOf(false) }

    LaunchedEffect(showAds, hasEnoughOrganicItems, refreshState, hasFailed) {
        stableGateOpen = false
        if (showAds &&
            hasEnoughOrganicItems &&
            refreshState is LoadState.NotLoading &&
            !hasFailed
        ) {
            delay(INLINE_AD_STABILIZATION_DELAY_MS.milliseconds)
            stableGateOpen = true
        }
    }

    return stableGateOpen
}
