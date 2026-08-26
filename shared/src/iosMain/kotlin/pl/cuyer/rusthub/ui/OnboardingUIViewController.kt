package pl.cuyer.rusthub.ui

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel

/**
 * Entry point for the iOS host.
 *
 * Renders the Compose navigation display rather than a bare screen, so
 * navigation between ported destinations happens inside Compose using the same
 * `AppDestination` keys as Android. While only Onboarding is ported the visible
 * result is the same, but the back stack is real.
 *
 * The ViewModel is passed in rather than pulled from Koin here — Swift already
 * resolves ViewModels through `KoinDI.swift`, and keeping the lookup there
 * leaves this layer free of a service locator.
 */
fun OnboardingUIViewController(viewModel: OnboardingViewModel): UIViewController =
    ComposeUIViewController {
        RustHubNavDisplay(onboardingViewModel = viewModel)
    }
