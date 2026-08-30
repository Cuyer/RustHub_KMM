package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun SheetState.dispatchRawDeltaCompat(delta: Float): Float = 0f

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun SheetState.minAnchorCompat(): Float = 0f

@OptIn(ExperimentalMaterial3Api::class)
internal actual suspend fun SheetState.settleCompat(velocity: Float) = Unit
