//
//  ResetPasswordView.swift
//  iosApp
//
//  Block 02 — Auth. Sends a password-reset email. Parameterised by the
//  email captured during sign-in.
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableResetPasswordViewModel: ObservableViewModel<ResetPasswordState> {

    private let vm: ResetPasswordViewModel

    init(email: String) {
        let resolved = KoinDI.shared.resetPassword(email: email)
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func setEmail(_ value: String) { vm.onAction(action: ResetPasswordActionOnEmailChange(email: value)) }
    func send()                    { vm.onAction(action: ResetPasswordActionOnSend.shared) }
}

struct ResetPasswordView: View {

    @StateObject private var vm: ObservableResetPasswordViewModel
    @EnvironmentObject private var router: NavigationRouter

    init(email: String) {
        _vm = StateObject(wrappedValue: ObservableResetPasswordViewModel(email: email))
    }

    var body: some View {
        Form {
            Section {
                TextField("Email", text: emailBinding)
                    .textContentType(.emailAddress)
                    .keyboardType(.emailAddress)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                if let err = vm.state.emailError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }
            } header: {
                Text("Reset password")
            } footer: {
                Text("We'll email you a link to reset your password.")
            }

            Section {
                Button {
                    vm.send()
                } label: {
                    HStack {
                        if vm.state.isLoading { ProgressView() }
                        else { Text("Send reset link").fontWeight(.semibold) }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isLoading)
            }
        }
        .navigationTitle("Reset password")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    private var emailBinding: Binding<String> {
        Binding(get: { vm.state.email }, set: vm.setEmail)
    }
}
