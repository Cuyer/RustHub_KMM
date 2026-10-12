package pl.cuyer.rusthub.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.open_settings
import pl.cuyer.rusthub.ui.testing.TestTags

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

/**
 * Opens the Settings top-level stack. Published once by the navigation host so
 * top-level screens can offer the gear without taking a navigator dependency.
 * No-op default keeps previews and tests composable.
 */
val LocalOpenSettings = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Trailing app-bar action that replaces the Settings bottom-bar item, which was
 * dropped when Farming took the fifth (and last) slot.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsIconButton(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val openSettings = LocalOpenSettings.current
    IconButton(
        onClick = openSettings,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(TestTags.SETTINGS_GEAR),
    ) {
        Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = stringResource(SharedRes.strings.open_settings),
            tint = tint,
        )
    }
}
