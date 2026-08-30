package pl.cuyer.rusthub.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.toImmutableSet
import org.koin.mp.KoinPlatform
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.ui.navigation.NavigationRoot
import pl.cuyer.rusthub.ui.navigation.rememberNavigationState
import pl.cuyer.rusthub.ui.navigation.topLevelNavKeys
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * iOS root: the exact Android composition — RustHubTheme → startup gate →
 * RustHubBackground → the shared NavigationRoot. Swift hosts one view
 * controller around this and nothing else.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RustHubRoot() {
    val startupViewModel = remember { KoinPlatform.getKoin().get<StartupViewModel>() }
    val state by startupViewModel.state.collectAsStateWithLifecycle()

    // Same startup hook as MainActivity: run the UMP consent flow once, which
    // flips AdsSessionCoordinator eligibility and lets banner slots load.
    LaunchedEffect(Unit) {
        KoinPlatform.getKoin().get<AdsSessionCoordinator>()
            .gatherConsent(activity = Unit, source = "ios_root")
    }

    // Same theme resolution as MainActivity: the in-app selection wins over the
    // system trait unless the user picked SYSTEM.
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (state.theme) {
        Theme.SYSTEM -> systemDark
        Theme.LIGHT -> false
        Theme.DARK -> true
    }

    RustHubTheme(darkTheme = darkTheme) {
        if (state.isLoading) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            }
        } else {
            val navigationState = rememberNavigationState(
                startKey = state.startDestination,
                topLevelKeys = (topLevelNavKeys + Onboarding).toImmutableSet(),
            )
            RustHubBackground {
                NavigationRoot(navigationState = navigationState)
            }
        }
    }
}
