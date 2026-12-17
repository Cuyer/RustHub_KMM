package pl.cuyer.rusthub.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.domain.usecase.AuthAnonymouslyUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.ui.util.automationScreen

/**
 * Store screenshots open every frame's screen directly. The driver
 * (`store/screenshots/shoot.py`) names the screen in the automation settings
 * (`rusthub_screen`, see `AutomationFlags`); on launch the app signs in as a guest
 * and goes straight there, with no onboarding and no taps. Read only under the
 * automation flag, so a real user never gets here.
 *
 * Vocabulary: `servers`, `server/<id>/<name>` (the name is the details' title, as a
 * notification passes it), `items`, `item/<id>`, `monuments`,
 * `monument/<slug>`, `raids`, `farming` (which scrolls to its plan) and
 * `electricity` (the plans list, which opens the showcase plan).
 */
internal object AutomationScreen {
    const val ELECTRICITY = "electricity"
    const val FARMING = "farming"

    /** The keys to navigate to, in order; null for a screen this build does not know. */
    fun destinations(spec: String): List<NavKey>? {
        // At most three parts: a server's name may hold a slash itself.
        val parts = spec.trim().split('/', limit = 3)
        val arg = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
        return when (parts[0]) {
            "servers" -> listOf(ServerList)
            "server" -> arg?.toLongOrNull()?.let {
                listOf(ServerList, ServerDetails(it, name = parts.getOrNull(2).orEmpty()))
            }
            "items" -> listOf(ItemList)
            "item" -> arg?.toLongOrNull()?.let { listOf(ItemList, ItemDetails(it)) }
            "monuments" -> listOf(MonumentList)
            "monument" -> arg?.let { listOf(MonumentList, MonumentDetails(it)) }
            "raids" -> listOf(RaidScheduler)
            FARMING -> listOf(FarmingCalculator)
            ELECTRICITY -> listOf(ElectricityPlans)
            else -> null
        }
    }
}

/** Takes an automated run to its [AutomationScreen]; does nothing in normal use. */
@Composable
internal fun AutomationScreenEffect(navigationState: NavigationState, navigator: Navigator) {
    val spec = automationScreen() ?: return
    val authAnonymously: AuthAnonymouslyUseCase = koinInject()
    val getUser: GetUserUseCase = koinInject()
    LaunchedEffect(navigationState, spec) {
        val keys = AutomationScreen.destinations(spec) ?: return@LaunchedEffect
        if (navigationState.startKey == Onboarding) {
            // The guest path of onboarding, without its screen: the mock API signs
            // anyone in. Done once the user is stored; the use case's own result also
            // waits on the Firebase installation id, which an emulator without Google
            // services may never get.
            val signIn = launch { authAnonymously().collect {} }
            getUser().first { it != null }
            signIn.cancel()
            navigator.resetTo(ServerList)
        }
        keys.forEach(navigator::navigate)
    }
}
