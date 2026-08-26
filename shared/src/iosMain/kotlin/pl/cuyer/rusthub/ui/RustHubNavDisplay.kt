package pl.cuyer.rusthub.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * Compose-owned navigation for iOS, using the same `AppDestination` keys as
 * Android. `NavKey.ios` is now a typealias to the real Navigation 3 `NavKey`,
 * so destinations are genuine navigation keys rather than a marker interface.
 *
 * The back stack is a plain `mutableStateListOf` for now. `rememberNavBackStack`
 * would give save/restore across process death, but that needs polymorphic
 * serializers registered for every `AppDestination` — the destinations already
 * carry `@SerialName`, so it is a small step, just not this one.
 */
@Composable
fun RustHubNavDisplay(
    onboardingViewModel: OnboardingViewModel,
) {
    val backStack = remember { mutableStateListOf<NavKey>(Onboarding) }

    RustHubTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryProvider = entryProvider {
                    entry<Onboarding> {
                        val state by onboardingViewModel.state.collectAsStateWithLifecycle()
                        OnboardingScreen(
                            state = state,
                            onAction = onboardingViewModel::onAction,
                        )
                    }
                },
            )
        }
    }
}
