package pl.cuyer.rusthub.android.theme

import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

@Composable
fun appElevatedCardElevation() = CardDefaults.elevatedCardElevation(
    defaultElevation = 16.dp,
    focusedElevation = 16.dp,
    pressedElevation = 16.dp,
    hoveredElevation = 16.dp,
    draggedElevation = 20.dp,
    disabledElevation = 0.dp
)