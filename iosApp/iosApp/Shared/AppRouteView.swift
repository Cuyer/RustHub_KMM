//
//  AppRouteView.swift
//  iosApp
//
//  Block 00 — Foundation (lazy companion). The single
//  `.navigationDestination(for: AppRoute.self)` dispatcher used by every tab.
//
//  When a screen pushes `AppRoute.serverDetails(id:name:)` onto the router,
//  SwiftUI calls back into here with the route value; we map the case to the
//  concrete view. Each future block adds a case here whenever it adds a new
//  destination.
//
//  All blocks are now migrated — every `AppRoute` case resolves to a real
//  SwiftUI view.
//

import SwiftUI
import shared

struct AppRouteView: View {

    let route: AppRoute

    var body: some View {
        switch route {
        // Block 03 — Server
        case .serverList:
            ServerListView()
        case .serverDetails(let id, let name):
            ServerDetailsView(id: id, name: name)

        // Block 01 — Onboarding
        case .onboarding:
            OnboardingView()

        // Block 02 — Auth
        case .credentials(let email, let exists, let provider):
            CredentialsView(email: email, exists: exists, provider: provider)
        case .confirmEmail:
            ConfirmEmailView()
        case .changePassword:
            ChangePasswordView()
        case .deleteAccount:
            DeleteAccountView()
        case .upgradeAccount:
            UpgradeAccountView()
        case .resetPassword(let email):
            ResetPasswordView(email: email)
        // Block 04 — Item
        case .itemList:
            ItemListView()
        case .itemDetails(let id, let name):
            ItemDetailsView(id: id, name: name)
        // Block 05 — Monument
        case .monumentList:
            MonumentListView()
        case .monumentDetails(let slug):
            MonumentDetailsView(slug: slug)
        case .raidScheduler:
            RaidSchedulerView()
        case .raidForm(let raid):
            RaidFormView(raid: raid)
        case .raidDetail(let raid):
            RaidDetailView(raid: raid)
        // Block 07 — Settings (+ legal)
        case .settings:
            SettingsView()
        case .privacyPolicy:
            PrivacyPolicyView()
        case .terms:
            TermsView()
        case .about:
            AboutView()
        // Block 09 — Subscription
        case .subscription(let plan, _):
            SubscriptionView(plan: plan)
        }
    }
}
