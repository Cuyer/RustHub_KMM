package pl.cuyer.rusthub.android.theme

import androidx.compose.material3.CardDefaults
import androidx.compose.ui.unit.dp

object AppCardDefaults {
    val elevatedCardElevation = CardDefaults.elevatedCardElevation(
        defaultElevation = 8.dp,
        focusedElevation = 8.dp,
        pressedElevation = 8.dp,
        hoveredElevation = 8.dp,
        draggedElevation = 10.dp,
        disabledElevation = 0.dp
    )
}
