package pl.cuyer.rusthub.cmpspike

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable

/**
 * Compiles, or it does not. That is the entire point.
 *
 * `androidApp` uses exactly four Expressive-only components; every other
 * material3 symbol it touches has been in Compose Multiplatform for releases.
 * If this file compiles for iOS, the Expressive gap is not a blocker for the
 * full UI port (W8) and W7 is answered.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveProbe(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column {
        MediumFlexibleTopAppBar(title = { Text("Probe") })
        LoadingIndicator()
        CircularWavyProgressIndicator()
        ToggleButton(checked = checked, onCheckedChange = onCheckedChange) {
            Text("Toggle")
        }
    }
}
