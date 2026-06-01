//
//  SettingsView.swift
//  iosApp
//
//  Block 07 — Settings. Replaces the `NavigationLink` placeholder with a real
//  sectioned form backed by `SettingsViewModel`.
//
//  Sections (top to bottom): account, theme, language, notifications,
//  subscription, legal, sign out. The shared VM emits `Navigate(...)` for
//  routes; we route those through `UiEventHandler` like every other screen.
//

import Combine
import Foundation
import SwiftUI
import shared

struct SettingsView: View {

    @StateObject private var vm = ObservableSettingsViewModel()
    @EnvironmentObject private var router: NavigationRouter

    /// `SettingsState` does not surface the currently-active language (the
    /// shared util `getCurrentAppLanguage()` reads it from the device locale
    /// at startup). We track the user's last picker choice locally so the
    /// segmented picker stays in sync; `vm.setLanguage` persists the choice.
    @State private var localLanguage: Language = .english

    var body: some View {
        Form {
            accountSection
            appearanceSection
            languageSection
            notificationsSection
            subscriptionSection
            legalSection
            signOutSection
        }
        .navigationTitle("Settings")
        .alert(
            "Active subscription",
            isPresented: subscriptionDialogBinding,
            actions: {
                Button("Cancel", role: .cancel) { vm.dismissSubscriptionDialog() }
                Button("Manage") { vm.subscriptionTapped() }
            },
            message: {
                Text("You have an active subscription. Manage it before continuing.")
            }
        )
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
        .navigationDestination(for: AppRoute.self) { route in
            AppRouteView(route: route)
        }
        .onAppear { vm.resume() }
    }

    // MARK: - Sections

    @ViewBuilder
    private var accountSection: some View {
        Section("Account") {
            if let username = vm.state.username {
                LabeledContent("Username", value: username)
            }
            if let provider = vm.state.provider {
                LabeledContent("Provider", value: providerLabel(provider))
            }
            if vm.state.provider == .anonymous {
                Button("Upgrade account") { vm.upgradeAccount() }
            }
            if vm.state.provider == .local {
                Button("Change password") { vm.changePassword() }
            }
            if vm.state.provider != nil {
                Button(role: .destructive) {
                    vm.deleteAccount()
                } label: {
                    Text("Delete account")
                }
            }
        }
    }

    @ViewBuilder
    private var appearanceSection: some View {
        Section("Appearance") {
            Picker("Theme", selection: themeBinding) {
                Text("System").tag(Theme.system)
                Text("Light").tag(Theme.light)
                Text("Dark").tag(Theme.dark)
            }
            .pickerStyle(.segmented)

            Toggle("Use system colors", isOn: useSystemColorsBinding)
            Toggle("Dynamic colors", isOn: dynamicColorsBinding)
                .disabled(vm.state.useSystemColors)
        }
    }

    @ViewBuilder
    private var languageSection: some View {
        Section("Language") {
            Picker("Language", selection: languageBinding) {
                ForEach(SettingsView.allLanguages, id: \.self) { lang in
                    Text(prettyLanguage(lang)).tag(lang)
                }
            }
        }
    }

    @ViewBuilder
    private var notificationsSection: some View {
        Section("Notifications") {
            Button("Open notification settings") {
                vm.notificationsTapped()
            }
        }
    }

    @ViewBuilder
    private var subscriptionSection: some View {
        Section("Subscription") {
            if vm.state.subscribed {
                LabeledContent("Status", value: vm.state.subscriptionStatus ?? "Active")
                if let plan = vm.state.currentPlan {
                    LabeledContent("Plan", value: planLabel(plan))
                }
                if let expiry = vm.state.subscriptionExpiration {
                    LabeledContent("Renews", value: expiry)
                }
                Button("Manage subscription") { vm.subscriptionTapped() }
            } else {
                Button {
                    vm.subscribe()
                } label: {
                    Label("RustHub Pro", systemImage: "crown.fill")
                        .fontWeight(.semibold)
                }
            }
        }
    }

    @ViewBuilder
    private var legalSection: some View {
        Section("Legal & info") {
            Button("Privacy policy") { vm.privacyPolicy() }
            Button("Terms of service") { vm.terms() }
            Button("About") { vm.about() }
        }
    }

    @ViewBuilder
    private var signOutSection: some View {
        Section {
            Button(role: .destructive) {
                vm.logout()
            } label: {
                HStack {
                    if vm.state.isLoggingOut { ProgressView() }
                    else { Text("Sign out") }
                }
                .frame(maxWidth: .infinity)
            }
            .disabled(vm.state.isLoggingOut)
        }
    }

    // MARK: - Bindings

    private var themeBinding: Binding<Theme> {
        Binding(get: { vm.state.theme }, set: vm.setTheme)
    }

    private var languageBinding: Binding<Language> {
        Binding(
            get: { localLanguage },
            set: { newValue in
                localLanguage = newValue
                vm.setLanguage(newValue)
            }
        )
    }

    private var dynamicColorsBinding: Binding<Bool> {
        Binding(get: { vm.state.dynamicColors }, set: vm.setDynamicColors)
    }

    private var useSystemColorsBinding: Binding<Bool> {
        Binding(get: { vm.state.useSystemColors }, set: vm.setUseSystemColors)
    }

    private var subscriptionDialogBinding: Binding<Bool> {
        Binding(
            get: { vm.state.showSubscriptionDialog },
            set: { newValue in
                if !newValue { vm.dismissSubscriptionDialog() }
            }
        )
    }

    // MARK: - Helpers

    static let allLanguages: [Language] = [
        .english, .polish, .german, .french,
        .russian, .portuguese, .spanish, .ukrainian,
    ]

    private func prettyLanguage(_ lang: Language) -> String {
        switch lang {
        case .english:    return "English"
        case .polish:     return "Polski"
        case .german:     return "Deutsch"
        case .french:     return "Français"
        case .russian:    return "Русский"
        case .portuguese: return "Português"
        case .spanish:    return "Español"
        case .ukrainian:  return "Українська"
        default:          return lang.name.capitalized
        }
    }

    private func providerLabel(_ p: AuthProvider) -> String {
        switch p {
        case .local:     return "Email"
        case .google:    return "Google"
        case .vk:        return "VK"
        case .anonymous: return "Guest"
        default:         return p.name.capitalized
        }
    }

    private func planLabel(_ plan: SubscriptionPlan) -> String {
        switch plan {
        case .monthly:  return "Monthly"
        case .yearly:   return "Yearly"
        case .lifetime: return "Lifetime"
        default:        return plan.name.capitalized
        }
    }
}
