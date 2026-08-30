package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState

/**
 * Sheet internals reached by reflection on Android (no public API for raw
 * drag/settle). Kotlin/Native has no reflection, so iOS degrades to no-ops —
 * the sheet still works, only the custom nested-scroll handoff is simpler.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal expect fun SheetState.dispatchRawDeltaCompat(delta: Float): Float

@OptIn(ExperimentalMaterial3Api::class)
internal expect fun SheetState.minAnchorCompat(): Float

@OptIn(ExperimentalMaterial3Api::class)
internal expect suspend fun SheetState.settleCompat(velocity: Float)
