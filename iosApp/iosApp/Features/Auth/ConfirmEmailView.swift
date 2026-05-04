//
//  ConfirmEmailView.swift
//  iosApp
//
//  Block 02 — Auth. Confirms a freshly-registered email. Buttons: "I've
//  confirmed" (re-checks server-side) and "Resend".
//

import Combine
import Foundation
import SwiftUI
import shared

@MainActor
final class ObservableConfirmEmailViewModel: ObservableViewModel<ConfirmEmailState> {

    private let vm: ConfirmEmailViewModel

    init() {
        let resolved = KoinDI.shared.confirmEmail()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func confirm() { vm.onAction(action: ConfirmEmailActionOnConfirm.shared) }
    func resend()  { vm.onAction(action: ConfirmEmailActionOnResend.shared) }
    func back()    { vm.onAction(action: ConfirmEmailActionOnBack.shared) }
}

struct ConfirmEmailView: View {

    @StateObject private var vm = ObservableConfirmEmailViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        VStack(spacing: 20) {
            Image(systemName: "envelope.badge")
                .font(.system(size: 56))
                .foregroundStyle(.tint)

            Text("Confirm your email")
                .font(.title2.weight(.semibold))

            Text("We sent a confirmation link to:")
                .font(.subheadline)
                .foregroundStyle(.secondary)

            Text(vm.state.email)
                .font(.subheadline.monospaced())

            VStack(spacing: 12) {
                Button {
                    vm.confirm()
                } label: {
                    HStack {
                        if vm.state.isLoading { ProgressView() }
                        else { Text("I've confirmed").fontWeight(.semibold) }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                }
                .buttonStyle(.borderedProminent)
                .disabled(vm.state.isLoading)

                Button {
                    vm.resend()
                } label: {
                    HStack {
                        if vm.state.resendLoading { ProgressView() }
                        else { Text("Resend email") }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                }
                .buttonStyle(.bordered)
                .disabled(vm.state.resendLoading)
            }
            .padding(.horizontal, 24)
            .padding(.top, 12)

            Spacer()
        }
        .padding(.top, 60)
        .padding(.horizontal, 16)
        .navigationTitle("Confirm email")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }
}
