//
//  RootView.swift
//  iosApp
//
//  App-level gate. Mirrors Android's `MainActivity` pattern:
//    1. Show a loading indicator while `StartupViewModel` resolves auth.
//    2. If no user → show `OnboardingView` (with its own NavigationStack).
//    3. If user exists → show `ContentView` (the tab bar).
//
//  When the user signs in (from onboarding) the shared VM flips
//  `startDestination` from `Onboarding` to `ServerList`, which triggers
//  a re-render here and transitions to the tab bar.
//
//  When the user signs out (from settings) the VM flips back to
//  `Onboarding`, returning the user to the onboarding flow.
//

import SwiftUI
import shared

struct RootView: View {

    let appModule: any AppModule

    @StateObject private var startupVM = ObservableStartupViewModel()
    @StateObject private var router = NavigationRouter()

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [
                    Color(.systemBackground),
                    Color(.systemBackground).opacity(0.85)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            if startupVM.isLoading {
                ProgressView()
                    .controlSize(.large)
            } else if startupVM.shouldShowOnboarding {
                NavigationStack {
                    OnboardingView()
                        .navigationDestination(for: AppRoute.self) { route in
                            AppRouteView(route: route)
                        }
                }
                .environmentObject(router)
            } else {
                ContentView(appModule: appModule)
                    .environmentObject(router)
            }
        }
        .snackbarHost()
        .animation(.easeInOut(duration: 0.3), value: startupVM.isLoading)
        .animation(.easeInOut(duration: 0.3), value: startupVM.shouldShowOnboarding)
    }
}
