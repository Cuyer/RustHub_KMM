//
//  OnboardingView.swift
//  iosApp
//
//  Block 01 — Onboarding. First-launch entry point. The user enters an
//  email; the shared VM checks whether the account already exists and
//  routes to `Credentials(email, exists, provider)` (handled by
//  `UiEventHandler`). Social login + "continue as guest" are also
//  surfaced.
//
//  This file replaces the placeholder `struct OnboardingView` previously
//  defined in `Navigation.swift`.
//

import Combine
import Foundation
import SwiftUI
import shared

struct OnboardingView: View {

    @StateObject private var vm = ObservableOnboardingViewModel()
    @EnvironmentObject private var router: NavigationRouter

    @FocusState private var emailFocused: Bool

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                hero
                emailForm
                if vm.state.isSocialAuthConfigResolved {
                    socialSection
                }
                guestButton
                legalLinks
            }
            .padding(.horizontal, 24)
            .padding(.top, 40)
            .padding(.bottom, 24)
            .frame(maxWidth: .infinity)
        }
        .navigationTitle("Welcome")
        .navigationBarTitleDisplayMode(.large)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
        .navigationDestination(for: AppRoute.self) { route in
            AppRouteView(route: route)
        }
    }

    // MARK: - Sections

    private var hero: some View {
        VStack(spacing: 12) {
            Image(systemName: "shield.lefthalf.filled")
                .font(.system(size: 64))
                .foregroundStyle(.tint)
            Text("Welcome to RustHub")
                .font(.title.weight(.bold))
                .multilineTextAlignment(.center)
            Text("Browse servers, raid scheduling, monument and item lookups — sign in to sync favourites across devices.")
                .font(.callout)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 8)
        }
    }

    private var emailForm: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Email")
                .font(.subheadline.weight(.medium))

            TextField("you@example.com", text: emailBinding)
                .textFieldStyle(.roundedBorder)
                .textContentType(.emailAddress)
                .keyboardType(.emailAddress)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .focused($emailFocused)
                .onSubmit { vm.continueWithEmail() }

            if let err = vm.state.emailError {
                Text(err)
                    .font(.caption)
                    .foregroundStyle(.red)
            }

            Button {
                emailFocused = false
                vm.continueWithEmail()
            } label: {
                HStack {
                    if vm.state.isLoading && vm.state.loadingAuthProvider == nil {
                        ProgressView()
                    } else {
                        Text("Continue").fontWeight(.semibold)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
            }
            .buttonStyle(.borderedProminent)
            .disabled(vm.state.isLoading || vm.state.email.isEmpty)
        }
    }

    @ViewBuilder
    private var socialSection: some View {
        if !vm.state.availableSocialAuthProviders.isEmpty {
            VStack(spacing: 12) {
                HStack {
                    Rectangle().fill(.tertiary).frame(height: 1)
                    Text("or").font(.caption).foregroundStyle(.secondary)
                    Rectangle().fill(.tertiary).frame(height: 1)
                }
                ForEach(Array(vm.state.availableSocialAuthProviders), id: \.self) { provider in
                    Button {
                        vm.socialLogin(provider)
                    } label: {
                        HStack {
                            Image(systemName: socialIcon(provider))
                            Text("Continue with \(socialLabel(provider))")
                                .fontWeight(.medium)
                            Spacer()
                            if vm.state.loadingAuthProvider == provider {
                                ProgressView()
                            }
                        }
                        .padding(.vertical, 8)
                    }
                    .buttonStyle(.bordered)
                    .disabled(vm.state.isLoading)
                }
            }
        }
    }

    private var guestButton: some View {
        Button {
            vm.continueAsGuest()
        } label: {
            HStack {
                if vm.state.continueAsGuestLoading { ProgressView() }
                else { Text("Continue as guest").fontWeight(.medium) }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
        }
        .buttonStyle(.plain)
        .foregroundStyle(.tint)
        .disabled(vm.state.isLoading)
    }

    private var legalLinks: some View {
        HStack(spacing: 16) {
            Button("Privacy") { vm.openPrivacyPolicy() }
            Text("·").foregroundStyle(.tertiary)
            Button("Terms") { vm.openTerms() }
        }
        .font(.caption)
        .foregroundStyle(.secondary)
        .padding(.top, 8)
    }

    // MARK: - Helpers

    private var emailBinding: Binding<String> {
        Binding(get: { vm.state.email }, set: vm.setEmail)
    }

    private func socialIcon(_ p: AuthProvider) -> String {
        switch p {
        case .google: return "g.circle.fill"
        case .vk:     return "v.circle.fill"
        default:      return "person.circle"
        }
    }

    private func socialLabel(_ p: AuthProvider) -> String {
        switch p {
        case .google: return "Google"
        case .vk:     return "VK"
        default:      return p.name.capitalized
        }
    }
}
