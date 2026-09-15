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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.toImmutableSet
import org.koin.mp.KoinPlatform
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.IosDeepLinkBridge
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.ui.navigation.NavigationRoot
import pl.cuyer.rusthub.ui.navigation.rememberNavEntryDecorators
import pl.cuyer.rusthub.ui.navigation.rememberNavigationState
import pl.cuyer.rusthub.ui.util.rememberCurrentLanguage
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

    // Runs the UMP consent flow once, on entering the signed-in shell - not at
    // root composition. Firing it here on launch is what MainActivity
    // deliberately does not do, and its comment says why: on a first run that
    // drops the consent form on top of onboarding, before the user has agreed
    // to anything. iOS had reintroduced exactly that bug.
    //
    // The latch mirrors MainActivity's `adsConsentRequested`: NavigationRoot's
    // hook is keyed on entering the shell, so leaving and re-entering it would
    // otherwise ask again.
    val adsSessionCoordinator = remember { KoinPlatform.getKoin().get<AdsSessionCoordinator>() }
    val consentRequested = remember { mutableStateOf(false) }
    val requestAdsConsent: () -> Unit = remember(adsSessionCoordinator) {
        {
            if (!consentRequested.value) {
                consentRequested.value = true
                adsSessionCoordinator.gatherConsent(activity = Unit, source = "ios_root")
            }
        }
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
            // Every screen's ViewModels and saved UI state, remembered outside the
            // language key for the same reason as the back stack. Keeping them
            // across a switch is deliberate and is what Android does - its
            // recreation keeps both. The cost is the same on both platforms: a
            // string a ViewModel resolved before the switch stays in the old
            // language until that ViewModel refreshes it, which the server, item
            // and monument screens do when they next resume (ObserveAppLanguage).
            // Created inside the key, a switch re-created every screen's
            // ViewModel and re-fired item_viewed, server_viewed and the rest.
            val entryDecorators = rememberNavEntryDecorators(navigationState)
            val language by rememberCurrentLanguage()
            // The language the root below is built in. On a switch it trails `language` by a
            // frame in which no root is composed at all: the old root and the new one share
            // `entryDecorators`, and composed in the same frame the new root's entries register
            // their saved state while the old root's still hold it. That threw "Key Settings ...
            // was used multiple times" on every switch in 1.0.4; see NavEntryDecorators.
            var builtLanguage by remember { mutableStateOf(language) }
            RustHubBackground {
                // Keyed on the language so a switch actually redraws.
                //
                // moko-resources' `stringResource` is a plain read of a global
                // (`StringDesc.localeType`), not of snapshot state, so changing
                // the locale invalidates nothing by itself and every string
                // already on screen would keep its old value until something
                // else happened to recompose it. Android does not need this:
                // `setApplicationLocales` recreates the Activity.
                //
                // `navigationState` is remembered OUTSIDE the key on purpose -
                // it is what the back stack lives in, and rebuilding it would
                // dump the reader back at the start destination, which is worse
                // than what Android does (it recreates, then restores). The
                // rebuild does not report the screen to analytics again: the last
                // reported destination lives in a ViewModel of this view
                // controller (ScreenViewTracker), which the key does not reach.
                if (builtLanguage != language) {
                    // Runs after the frame that dropped the old root, whose entries Compose
                    // disposes at the end of that frame; the new root composes in the next.
                    LaunchedEffect(language) { builtLanguage = language }
                } else {
                    key(builtLanguage) {
                        NavigationRoot(
                            navigationState = navigationState,
                            entryDecorators = entryDecorators,
                            deepLinks = IosDeepLinkBridge.pending,
                            onEnterAuthenticatedShell = requestAdsConsent,
                        )
                    }
                }
            }
        }
    }
}
