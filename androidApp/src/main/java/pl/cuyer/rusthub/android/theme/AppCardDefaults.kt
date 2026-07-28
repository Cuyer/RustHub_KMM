package pl.cuyer.rusthub.android.theme

import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun appElevatedCardElevation() = CardDefaults.elevatedCardElevation()

@Composable
fun appElevatedCardColors(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = contentColorFor(containerColor),
) = CardDefaults.elevatedCardColors(
    containerColor = containerColor,
    contentColor = contentColor,
)
