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
//  For destinations whose iOS screens haven't been migrated yet, we fall back
//  to a small `PendingRouteView` so the navigation contract still resolves —
//  this keeps the foundation usable even before every block is done.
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
            PendingRouteView(title: "Raid scheduler")
        case .raidForm:
            PendingRouteView(title: "Raid form")
        case .raidDetail(let raid):
            PendingRouteView(title: raid.name)
        // Block 07 — Settings (+ legal)
        case .settings:
            SettingsView()
        case .privacyPolicy:
            PrivacyPolicyView()
        case .terms:
            TermsView()
        case .about:
            PendingRouteView(title: "About")
        // Block 09 — Subscription
        case .subscription(let plan, _):
            SubscriptionView(plan: plan)
        }
    }
}

private struct PendingRouteView: View {

    let title: String
    var subtitle: String? = nil

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "hammer")
                .font(.system(size: 56))
                .foregroundStyle(.secondary)
            Text(title)
                .font(.title2)
            if let subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            Text("This screen is still pending iOS migration.")
                .font(.footnote)
                .foregroundStyle(.tertiary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
    }
}
