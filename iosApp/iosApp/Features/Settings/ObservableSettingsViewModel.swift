//
//  ObservableSettingsViewModel.swift
//  iosApp
//
//  Block 07 — Settings. Wraps the shared `SettingsViewModel`. The VM emits
//  `Navigate(...)` for ChangePassword / DeleteAccount / UpgradeAccount /
//  PrivacyPolicy / Terms / About / Subscription destinations.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableSettingsViewModel: ObservableViewModel<SettingsState> {

    private let vm: SettingsViewModel

    init() {
        let resolved = KoinDI.shared.settings()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func onAction(_ action: SettingsAction) { vm.onAction(action: action) }

    // Account
    func changePassword() { vm.onAction(action: SettingsActionOnChangePasswordClick.shared) }
    func deleteAccount()  { vm.onAction(action: SettingsActionOnDeleteAccount.shared) }
    func upgradeAccount() { vm.onAction(action: SettingsActionOnUpgradeAccount.shared) }
    func logout()         { vm.onAction(action: SettingsActionOnLogout.shared) }

    // Subscription
    func subscriptionTapped() { vm.onAction(action: SettingsActionOnSubscriptionClick.shared) }
    func subscribe()          { vm.onAction(action: SettingsActionOnSubscribe.shared) }
    func dismissSubscriptionDialog() {
        vm.onAction(action: SettingsActionOnDismissSubscriptionDialog.shared)
    }

    // Theme / colors / language
    func setTheme(_ theme: Theme) {
        vm.onAction(action: SettingsActionOnThemeChange(theme: theme))
    }
    func setDynamicColors(_ enabled: Bool) {
        vm.onAction(action: SettingsActionOnDynamicColorsChange(enabled: enabled))
    }
    func setUseSystemColors(_ enabled: Bool) {
        vm.onAction(action: SettingsActionOnUseSystemColorsChange(enabled: enabled))
    }
    func setLanguage(_ language: Language) {
        vm.onAction(action: SettingsActionOnLanguageChange(language: language))
    }

    // Notifications
    func notificationsTapped() { vm.onAction(action: SettingsActionOnNotificationsClick.shared) }

    // Legal / about
    func privacyPolicy() { vm.onAction(action: SettingsActionOnPrivacyPolicy.shared) }
    func terms()         { vm.onAction(action: SettingsActionOnTerms.shared) }
    func about()         { vm.onAction(action: SettingsActionOnAbout.shared) }

    func resume() { vm.onAction(action: SettingsActionOnResume.shared) }
}
