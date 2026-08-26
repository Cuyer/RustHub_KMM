package pl.cuyer.rusthub.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import platform.UIKit.UIViewController
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * Entry point for the iOS host: hands SwiftUI a `UIViewController` rendering the
 * shared Compose screen.
 *
 * The ViewModel is passed in rather than pulled from Koin here — Swift already
 * resolves ViewModels through `KoinDI.swift`, and keeping the lookup there
 * leaves this layer free of a service locator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun OnboardingUIViewController(viewModel: OnboardingViewModel): UIViewController =
    ComposeUIViewController {
        val state by viewModel.state.collectAsStateWithLifecycle()

        RustHubTheme {
            // Surface paints the theme background; without it the Compose view
            // is transparent and shows the host's white instead of RustHub's.
            Surface(modifier = Modifier.fillMaxSize()) {
                OnboardingScreen(
                    state = state,
                    onAction = viewModel::onAction,
                )
            }
        }
    }
