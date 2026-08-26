package pl.cuyer.rusthub.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.Flow
import org.koin.mp.KoinPlatform
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel
import pl.cuyer.rusthub.presentation.features.item.ItemViewModel
import pl.cuyer.rusthub.presentation.features.monument.MonumentViewModel
import pl.cuyer.rusthub.presentation.features.server.ServerViewModel
import pl.cuyer.rusthub.presentation.features.settings.SettingsViewModel
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * Compose-owned navigation for iOS, using the same `AppDestination` keys as
 * Android.
 *
 * ViewModels are resolved through `KoinPlatform.getKoin()` rather than being
 * threaded in from Swift. `GlobalContext` does not resolve from a Kotlin/Native
 * source set; `KoinPlatform` is the multiplatform-safe accessor. Threading 22
 * destinations' worth of ViewModels through the Swift boundary was the
 * alternative, and it does not scale.
 *
 * The back stack is a plain `mutableStateListOf`. `rememberNavBackStack` would
 * survive process death but needs polymorphic serializers for every
 * `AppDestination`; they all carry `@SerialName` already, so that is a small
 * separate step.
 */
@Composable
fun RustHubNavDisplay(startDestination: NavKey = Onboarding) {
    val backStack = remember { mutableStateListOf(startDestination) }

    val snackbarHostState = remember { SnackbarHostState() }

    // The shared ViewModels report every failure through SnackbarController.
    // Without a host here those errors are silently swallowed — which is exactly
    // how a failing guest sign-in looked like nothing happening at all.
    LaunchedEffect(Unit) {
        SnackbarController.events.collect { event ->
            snackbarHostState.showSnackbar(event.message)
        }
    }

    RustHubTheme {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryProvider = entryProvider {
                    entry<Onboarding> {
                        val viewModel = remember { KoinPlatform.getKoin().get<OnboardingViewModel>() }
                        val state by viewModel.state.collectAsStateWithLifecycle()

                        NavigateOnUiEvent(viewModel.uiEvent, backStack)

                        OnboardingScreen(
                            state = state,
                            onAction = viewModel::onAction,
                        )
                    }

                    entry<ServerList> {
                        val viewModel = remember { KoinPlatform.getKoin().get<ServerViewModel>() }
                        val servers = viewModel.paging.collectAsLazyPagingItems()

                        NavigateOnUiEvent(viewModel.uiEvent, backStack)

                        ServerListScreen(
                            servers = servers,
                            onAction = viewModel::onAction,
                        )
                    }

                    entry<ItemList> {
                        val viewModel = remember { KoinPlatform.getKoin().get<ItemViewModel>() }
                        val items = viewModel.paging.collectAsLazyPagingItems()

                        NavigateOnUiEvent(viewModel.uiEvent, backStack)

                        ItemListScreen(items = items, onAction = viewModel::onAction)
                    }

                    entry<MonumentList> {
                        val viewModel = remember { KoinPlatform.getKoin().get<MonumentViewModel>() }
                        val monuments = viewModel.paging.collectAsLazyPagingItems()

                        NavigateOnUiEvent(viewModel.uiEvent, backStack)

                        MonumentListScreen(monuments = monuments, onAction = viewModel::onAction)
                    }

                    entry<Settings> {
                        val viewModel = remember { KoinPlatform.getKoin().get<SettingsViewModel>() }
                        val state by viewModel.state.collectAsStateWithLifecycle()

                        NavigateOnUiEvent(viewModel.uiEvent, backStack)

                        SettingsScreen(
                            state = state,
                            onAction = viewModel::onAction,
                        )
                    }
                },
            )
        }
        }
    }
}

/**
 * Routes a ViewModel's one-off navigation events into the back stack, so
 * navigation stays where the shared ViewModels already put it.
 */
@Composable
private fun NavigateOnUiEvent(
    events: Flow<UiEvent>,
    backStack: MutableList<NavKey>,
) {
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is UiEvent.Navigate -> backStack.add(event.destination)
                UiEvent.NavigateUp -> backStack.removeLastOrNull()
                is UiEvent.OnScrollToIndex -> Unit
            }
        }
    }
}
