//
//  OnboardingView.swift
//  iosApp
//
//  Block 01 — Onboarding, rendered by Compose Multiplatform.
//
//  This view is the SwiftUI shell only: it owns navigation and UiEvent
//  handling, while the visible content comes from the shared Compose screen in
//  :shared (iosMain). Both are driven by the same `OnboardingViewModel`
//  instance, so there is no duplicated state and the shared VM is unchanged.
//
//  The previous hand-written SwiftUI implementation is in git history.
//

import Combine
import Foundation
import SwiftUI
import shared

struct OnboardingView: View {

    @StateObject private var vm = ObservableOnboardingViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        ComposeOnboardingContent(viewModel: vm.sharedViewModel)
            .ignoresSafeArea(.keyboard, edges: .bottom)
            .navigationTitle("Welcome")
            .navigationBarTitleDisplayMode(.large)
            .onReceive(vm.uiEvents) { event in
                _ = handle(event, router: router)
            }
            .navigationDestination(for: AppRoute.self) { route in
                AppRouteView(route: route)
            }
    }
}
