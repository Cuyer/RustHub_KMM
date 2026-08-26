package pl.cuyer.rusthub.ui

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * Entry point for the iOS host.
 *
 * Renders the Compose navigation display rather than a bare screen, so
 * navigation between ported destinations happens inside Compose using the same
 * `AppDestination` keys as Android. While only Onboarding is ported the visible
 * result is the same, but the back stack is real.
 *
 * ViewModels are resolved inside the nav display via Koin, so the Swift side
 * no longer has to hand them across the boundary.
 */
fun OnboardingUIViewController(): UIViewController =
    ComposeUIViewController {
        RustHubNavDisplay()
    }
