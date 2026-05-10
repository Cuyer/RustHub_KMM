//
//  DeleteAccountView.swift
//  iosApp
//
//  Block 02 — Auth. Confirms account deletion. If `hasSubscription` is true
//  the VM raises `showSubscriptionDialog` — surface that as an alert before
//  the destructive action runs.
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableDeleteAccountViewModel: ObservableViewModel<DeleteAccountState> {

    private let vm: DeleteAccountViewModel

    init() {
        let resolved = KoinDI.shared.deleteAccount()
        self.vm = resolved
        super.init(state: resolved.state, events: FlowsKt.emptyUiEventFlow())
    }

    func setPassword(_ value: String) { vm.onAction(action: DeleteAccountActionOnPasswordChange(password: value)) }
    func deleteTapped()               { vm.onAction(action: DeleteAccountActionOnDelete.shared) }
    func confirmDelete()              { vm.onAction(action: DeleteAccountActionOnConfirmDelete.shared) }
    func dismissDialog()              { vm.onAction(action: DeleteAccountActionOnDismissDialog.shared) }
}

struct DeleteAccountView: View {

    @StateObject private var vm = ObservableDeleteAccountViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        Form {
            Section {
                Text("Deleting your account is permanent and cannot be undone.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            } header: {
                Text("Delete account")
            }

            if vm.state.provider == .local {
                Section("Confirm with password") {
                    SecureField("Current password", text: passwordBinding)
                        .textContentType(.password)
                    if let err = vm.state.passwordError {
                        Text(err).font(.caption).foregroundStyle(.red)
                    }
                }
            }

            Section {
                Button(role: .destructive) {
                    vm.deleteTapped()
                } label: {
                    HStack {
                        if vm.state.isLoading { ProgressView() }
                        else { Text("Delete my account").fontWeight(.semibold) }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isLoading)
            }
        }
        .navigationTitle("Delete account")
        .navigationBarTitleDisplayMode(.inline)
        .alert(
            "Active subscription",
            isPresented: subscriptionDialogBinding,
            actions: {
                Button("Cancel", role: .cancel) { vm.dismissDialog() }
                Button("Delete anyway", role: .destructive) { vm.confirmDelete() }
            },
            message: {
                Text("You have an active subscription. Deleting your account will not refund it. Continue?")
            }
        )
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    private var passwordBinding: Binding<String> {
        Binding(get: { vm.state.password }, set: vm.setPassword)
    }

    private var subscriptionDialogBinding: Binding<Bool> {
        Binding(
            get: { vm.state.showSubscriptionDialog },
            set: { newValue in
                if !newValue { vm.dismissDialog() }
            }
        )
    }
}
