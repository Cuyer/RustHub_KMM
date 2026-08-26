//
//  ObservableOnboardingViewModel.swift
//  iosApp
//
//  Block 01 — Onboarding. Wraps the shared `OnboardingViewModel`. The shared
//  VM emits `Navigate(Credentials(email, exists, provider))` after the email
//  check completes — `UiEventHandler` routes that into the active tab's
//  `NavigationPath`.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableOnboardingViewModel: ObservableViewModel<OnboardingState> {

    private let vm: OnboardingViewModel

    /// Exposed so the Compose screen can be driven by the same instance
    /// that backs this wrapper's state and events.
    var sharedViewModel: OnboardingViewModel { vm }

    init() {
        let resolved = KoinDI.shared.onboarding()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func setEmail(_ value: String) {
        vm.onAction(action: OnboardingActionOnEmailChange(email: value))
    }

    func continueWithEmail() {
        vm.onAction(action: OnboardingActionOnContinueWithEmail.shared)
    }

    func continueAsGuest() {
        vm.onAction(action: OnboardingActionOnContinueAsGuest.shared)
    }

    func socialLogin(_ provider: AuthProvider) {
        vm.onAction(action: OnboardingActionOnSocialLogin(provider: provider))
    }

    func openPrivacyPolicy() {
        vm.onAction(action: OnboardingActionOnPrivacyPolicy.shared)
    }

    func openTerms() {
        vm.onAction(action: OnboardingActionOnTerms.shared)
    }
}
