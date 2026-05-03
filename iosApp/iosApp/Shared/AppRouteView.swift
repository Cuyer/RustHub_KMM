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

        // Pending blocks — placeholder until each block lands.
        case .onboarding:
            PendingRouteView(title: "Onboarding")
        case .credentials(let email, _, _):
            PendingRouteView(title: "Credentials", subtitle: email)
        case .confirmEmail:
            PendingRouteView(title: "Confirm email")
        case .changePassword:
            PendingRouteView(title: "Change password")
        case .deleteAccount:
            PendingRouteView(title: "Delete account")
        case .upgradeAccount:
            PendingRouteView(title: "Upgrade account")
        case .resetPassword(let email):
            PendingRouteView(title: "Reset password", subtitle: email)
        case .itemList:
            PendingRouteView(title: "Items")
        case .itemDetails(_, let name):
            PendingRouteView(title: name ?? "Item")
        case .monumentList:
            PendingRouteView(title: "Monuments")
        case .monumentDetails(let slug):
            PendingRouteView(title: slug)
        case .raidScheduler:
            PendingRouteView(title: "Raid scheduler")
        case .raidForm:
            PendingRouteView(title: "Raid form")
        case .raidDetail(let raid):
            PendingRouteView(title: raid.name)
        case .settings:
            PendingRouteView(title: "Settings")
        case .privacyPolicy:
            PendingRouteView(title: "Privacy policy")
        case .terms:
            PendingRouteView(title: "Terms")
        case .about:
            PendingRouteView(title: "About")
        case .subscription:
            PendingRouteView(title: "Subscription")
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
