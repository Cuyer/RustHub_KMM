package pl.cuyer.rusthub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.mp.KoinPlatform
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import androidx.navigation3.runtime.NavKey
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * Compose root of the iOS app — the counterpart of Android's `NavigationRoot`.
 * Swift hosts exactly one `ComposeUIViewController` wrapping this; everything
 * else (startup gate, tabs, navigation, snackbars) is Kotlin.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RustHubRoot() {
    val startupViewModel = remember { KoinPlatform.getKoin().get<StartupViewModel>() }
    val startupState by startupViewModel.state.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    // Shared ViewModels report every failure through this singleton; without a
    // host those errors are invisible.
    LaunchedEffect(Unit) {
        SnackbarController.events.collect { event ->
            snackbarHostState.showSnackbar(event.message)
        }
    }

    // One back stack for the whole app; the bottom bar swaps its root.
    val backStack = remember { mutableStateListOf<NavKey>(Onboarding) }
    // Re-seed once startup resolves (and again if sign-out flips it back).
    LaunchedEffect(startupState.isLoading, startupState.startDestination) {
        if (!startupState.isLoading) {
            backStack.clear()
            backStack.add(startupState.startDestination)
        }
    }

    val currentTab = backStack.lastOrNull().toIosTab()
    val showBar = !startupState.isLoading && currentTab != null

    RustHubTheme {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBar) {
                    RustHubBottomBar(current = currentTab) { tab ->
                        // Android keeps one stack per tab; single-stack swap is
                        // the interim behaviour (per-tab state not preserved).
                        backStack.clear()
                        backStack.add(tab.root)
                    }
                }
            },
        ) { padding ->
            Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (startupState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingIndicator()
                    }
                } else {
                    RustHubNavDisplay(backStack = backStack)
                }
            }
        }
    }
}
