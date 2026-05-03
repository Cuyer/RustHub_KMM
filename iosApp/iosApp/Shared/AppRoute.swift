//
//  AppRoute.swift
//  iosApp
//
//  Block 00 — Foundation. Mirrors `presentation/navigation/Destination.kt`.
//
//  Every `data object` / `data class` declared in `Destination.kt` is
//  represented here as an `AppRoute` case. Add a new case whenever you add a
//  new shared `AppDestination` — the SwiftUI host needs the case to register
//  a `.navigationDestination(for: AppRoute.self)` branch.
//
//  Hashable synthesis works because every associated value is itself
//  Hashable: primitives, Swift `String`, the `AuthProvider` / `SubscriptionPlan`
//  Kotlin enums (NSObject-backed → Hashable in Swift), and the `Raid` data
//  class (also NSObject-backed). Recursive cases are marked `indirect`.
//

import Foundation
import shared

enum AppRoute: Hashable {

    // MARK: - Onboarding & Auth

    case onboarding
    case credentials(email: String, exists: Bool, provider: AuthProvider?)
    case confirmEmail(source: BoxedRoute?)
    case changePassword
    case deleteAccount
    case upgradeAccount(source: BoxedRoute?)
    case resetPassword(email: String)

    // MARK: - Server

    case serverList
    case serverDetails(id: Int64, name: String)

    // MARK: - Item

    case itemList
    case itemDetails(id: Int64, name: String?)

    // MARK: - Monument

    case monumentList
    case monumentDetails(slug: String)

    // MARK: - Raid

    case raidScheduler
    case raidForm(raid: Raid?)
    case raidDetail(raid: Raid)

    // MARK: - Settings & static

    case settings
    case privacyPolicy
    case terms
    case about

    // MARK: - Subscription

    case subscription(plan: SubscriptionPlan?, source: BoxedRoute?)
}

/// Reference-typed wrapper used wherever `AppRoute` recursively references
/// itself (`source: AppRoute?`). Boxing avoids the rare-but-possible
/// `Hashable` synthesis pitfalls with directly recursive enum cases without
/// having to mark every case `indirect`. The wrapper is `Hashable` and
/// transparent to call sites: read `.route`, write `.init(_:)`.
final class BoxedRoute: Hashable {

    let route: AppRoute

    init(_ route: AppRoute) {
        self.route = route
    }

    static func == (lhs: BoxedRoute, rhs: BoxedRoute) -> Bool {
        return lhs.route == rhs.route
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine(route)
    }
}

extension AppRoute {

    /// Convenience: wrap an `AppRoute?` source into a `BoxedRoute?` for the
    /// `confirmEmail` / `upgradeAccount` / `subscription` cases.
    static func boxed(_ route: AppRoute?) -> BoxedRoute? {
        guard let route = route else { return nil }
        return BoxedRoute(route)
    }
}
