//
//  ObservableStartupViewModel.swift
//  iosApp
//
//  Wraps the shared `StartupViewModel` to drive the root-level gate:
//  show a loading state while Koin + auth resolve, then either present
//  `OnboardingView` (no authenticated user) or `ContentView` (user
//  exists).
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableStartupViewModel: ObservableViewModel<StartupState> {

    private let vm: StartupViewModel

    init() {
        let resolved = KoinDI.shared.startup()
        self.vm = resolved
        super.init(state: resolved.state, events: FlowsKt.emptyUiEventFlow())
    }

    /// Whether the startup check is still running.
    var isLoading: Bool { state.isLoading }

    /// `true` when the user is authenticated and should see the main tab bar.
    var shouldShowMain: Bool {
        !state.isLoading && state.startDestination is ServerList
    }

    /// `true` when no user exists and onboarding should be shown.
    var shouldShowOnboarding: Bool {
        !state.isLoading && state.startDestination is Onboarding
    }
}
