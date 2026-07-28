package pl.cuyer.rusthub.android.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * App bar colors that let [pl.cuyer.rusthub.android.RustHubBackground]'s
 * gradient run through the bar instead of being covered by an opaque slab of
 * `surface`. The scrolled color stays opaque so content scrolling underneath
 * is still separated from the bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)
