//
//  ChangePasswordView.swift
//  iosApp
//
//  Block 02 — Auth. Form: old password + new password, Submit button.
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableChangePasswordViewModel: ObservableViewModel<ChangePasswordState> {

    private let vm: ChangePasswordViewModel

    init() {
        let resolved = KoinDI.shared.changePassword()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func setOld(_ value: String) { vm.onAction(action: ChangePasswordActionOnOldPasswordChange(password: value)) }
    func setNew(_ value: String) { vm.onAction(action: ChangePasswordActionOnNewPasswordChange(password: value)) }
    func submit()                { vm.onAction(action: ChangePasswordActionOnChange.shared) }
}

struct ChangePasswordView: View {

    @StateObject private var vm = ObservableChangePasswordViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        Form {
            Section {
                SecureField("Current password", text: oldBinding)
                    .textContentType(.password)
                if let err = vm.state.oldPasswordError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }

                SecureField("New password", text: newBinding)
                    .textContentType(.newPassword)
                if let err = vm.state.newPasswordError {
                    Text(err).font(.caption).foregroundStyle(.red)
                }
            } header: {
                Text("Update password")
            }

            Section {
                Button {
                    vm.submit()
                } label: {
                    HStack {
                        if vm.state.isLoading { ProgressView() }
                        else { Text("Change password").fontWeight(.semibold) }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isLoading)
            }
        }
        .navigationTitle("Change password")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    private var oldBinding: Binding<String> {
        Binding(get: { vm.state.oldPassword }, set: vm.setOld)
    }

    private var newBinding: Binding<String> {
        Binding(get: { vm.state.newPassword }, set: vm.setNew)
    }
}
