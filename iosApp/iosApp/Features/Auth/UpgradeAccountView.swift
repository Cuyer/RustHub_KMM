//
//  UpgradeAccountView.swift
//  iosApp
//
//  Block 02 — Auth. Converts an anonymous account into a full one. Form:
//  email + username + password, plus optional social-link buttons.
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableUpgradeViewModel: ObservableViewModel<UpgradeState> {

    private let vm: UpgradeViewModel

    init() {
        let resolved = KoinDI.shared.upgrade()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func setEmail(_ value: String)    { vm.onAction(action: UpgradeActionOnEmailChange(email: value)) }
    func setUsername(_ value: String) { vm.onAction(action: UpgradeActionOnUsernameChange(username: value)) }
    func setPassword(_ value: String) { vm.onAction(action: UpgradeActionOnPasswordChange(password: value)) }
    func submit()                     { vm.onAction(action: UpgradeActionOnSubmit.shared) }
    func socialLogin(_ p: AuthProvider) { vm.onAction(action: UpgradeActionOnSocialLogin(provider: p)) }
}

struct UpgradeAccountView: View {

    @StateObject private var vm = ObservableUpgradeViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        Form {
            Section {
                Text("Upgrade your guest account so you don't lose your favourites and notifications when you switch device.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("Account details") {
                TextField("Email", text: emailBinding)
                    .textContentType(.emailAddress)
                    .keyboardType(.emailAddress)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                if let err = vm.state.emailError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }

                TextField("Username", text: usernameBinding)
                    .textContentType(.username)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                if let err = vm.state.usernameError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }

                SecureField("Password", text: passwordBinding)
                    .textContentType(.newPassword)
                if let err = vm.state.passwordError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }
            }

            Section {
                Button {
                    vm.submit()
                } label: {
                    HStack {
                        if vm.state.isLoading && vm.state.loadingAuthProvider == nil {
                            ProgressView()
                        } else {
                            Text("Upgrade account").fontWeight(.semibold)
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isLoading)
            }

            if vm.state.isSocialAuthConfigResolved &&
                !vm.state.availableSocialAuthProviders.isEmpty {
                Section("Or link with") {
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
        .navigationTitle("Upgrade account")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    private var emailBinding: Binding<String> {
        Binding(get: { vm.state.email }, set: vm.setEmail)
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
        default:      return p.name.capitalized
        }
    }
}
