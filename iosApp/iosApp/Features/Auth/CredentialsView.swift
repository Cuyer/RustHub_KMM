//
//  CredentialsView.swift
//  iosApp
//
//  Block 02 — Auth. Credentials form (sign-in or sign-up depending on
//  `userExists` flag passed via the route). Supports social login through
//  the available auth providers reported by the VM state.
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableCredentialsViewModel: ObservableViewModel<CredentialsState> {

    private let vm: CredentialsViewModel

    init(email: String, exists: Bool, provider: AuthProvider?) {
        let resolved = KoinDI.shared.credentials(
            email: email,
            exists: exists,
            provider: provider
        )
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func onAction(_ action: CredentialsAction) { vm.onAction(action: action) }
    func setUsername(_ value: String) { vm.onAction(action: CredentialsActionOnUsernameChange(username: value)) }
    func setPassword(_ value: String) { vm.onAction(action: CredentialsActionOnPasswordChange(password: value)) }
    func submit()                     { vm.onAction(action: CredentialsActionOnSubmit.shared) }
    func forgotPassword()             { vm.onAction(action: CredentialsActionOnForgotPassword.shared) }
    func socialLogin(_ p: AuthProvider) { vm.onAction(action: CredentialsActionOnSocialLogin(provider: p)) }
}

struct CredentialsView: View {

    @StateObject private var vm: ObservableCredentialsViewModel
    @EnvironmentObject private var router: NavigationRouter

    init(email: String, exists: Bool, provider: AuthProvider?) {
        _vm = StateObject(
            wrappedValue: ObservableCredentialsViewModel(
                email: email,
                exists: exists,
                provider: provider
            )
        )
    }

    var body: some View {
        Form {
            Section {
                Text(vm.state.email)
                    .font(.subheadline.monospaced())
                    .foregroundStyle(.secondary)
            } header: {
                Text("Account")
            }

            Section {
                TextField("Username", text: usernameBinding)
                    .textContentType(vm.state.userExists ? .username : .username)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                if let err = vm.state.usernameError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }

                SecureField("Password", text: passwordBinding)
                    .textContentType(vm.state.userExists ? .password : .newPassword)
                if let err = vm.state.passwordError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }

                if vm.state.userExists {
                    Button("Forgot password?") { vm.forgotPassword() }
                        .buttonStyle(.plain)
                        .foregroundStyle(.tint)
                }
            } header: {
                Text(vm.state.userExists ? "Sign in" : "Create account")
            }

            Section {
                Button {
                    vm.submit()
                } label: {
                    HStack {
                        if vm.state.isLoading && vm.state.loadingAuthProvider == nil {
                            ProgressView()
                        } else {
                            Text(vm.state.userExists ? "Sign in" : "Create account")
                                .fontWeight(.semibold)
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isLoading)
            }

            if vm.state.isSocialAuthConfigResolved &&
                !vm.state.availableSocialAuthProviders.isEmpty {
                Section("Or continue with") {
                    ForEach(Array(vm.state.availableSocialAuthProviders), id: \.self) { p in
                        Button {
                            vm.socialLogin(p)
                        } label: {
                            HStack {
                                Image(systemName: socialIcon(p))
                                Text(socialLabel(p))
                                Spacer()
                                if vm.state.loadingAuthProvider == p {
                                    ProgressView()
                                }
                            }
                        }
                        .disabled(vm.state.isLoading)
                    }
                }
            }
        }
        .navigationTitle(vm.state.userExists ? "Sign in" : "Sign up")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    private var usernameBinding: Binding<String> {
        Binding(get: { vm.state.username }, set: vm.setUsername)
    }

    private var passwordBinding: Binding<String> {
        Binding(get: { vm.state.password }, set: vm.setPassword)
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
        case .anonymous: return "Continue as guest"
        case .local:  return "Email"
        default:      return p.name.capitalized
        }
    }
}
