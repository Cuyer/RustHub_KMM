package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun appElevatedCardElevation() = CardDefaults.elevatedCardElevation()

@Composable
fun appElevatedCardColors(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = contentColorFor(containerColor),
) = CardDefaults.elevatedCardColors(
    containerColor = containerColor,
    contentColor = contentColor,
    // Material's default is its own `surface`, a lit gap among cards on [containerColor].
    disabledContainerColor = containerColor,
)
