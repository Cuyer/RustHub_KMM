//
//  UiEventHandler.swift
//  iosApp
//
//  Block 00 — Foundation. Translates a shared `UiEvent` (emitted by
//  `*ViewModel.uiEvent`) into a `NavigationRouter` mutation.
//
//  Shared shape (`presentation/navigation/UiEvent.kt`):
//      sealed interface UiEvent {
//          data class Navigate(val destination: NavKey) : UiEvent
//          data object NavigateUp : UiEvent
//          data class OnScrollToIndex(val index: Int) : UiEvent
//      }
//
//  Each `Navigate` carries a Kotlin `AppDestination` (one of the data classes
//  in `Destination.kt`). We pattern-match on the concrete type to map back
//  into a Swift `AppRoute`. Add a new branch in `appRoute(from:)` whenever
//  you add a new destination + AppRoute case.
//

import SwiftUI
import shared

/// Result hint for the caller. Most events are fully handled by the router,
/// but `OnScrollToIndex` has no router-level meaning — it must be forwarded
/// to a `ScrollViewReader` owned by the active screen.
enum UiEventHandlingResult {
    case handled
    case scrollToIndex(Int)
}

/// Translate a `UiEvent` into a `NavigationRouter` mutation.
///
/// Use from a SwiftUI screen via:
/// ```swift
/// .onReceive(vm.uiEvents) { event in
///     switch handle(event, router: router) {
///     case .handled: break
///     case .scrollToIndex(let i): scrollProxy?.scrollTo(i, anchor: .top)
///     }
/// }
/// ```
@MainActor
@discardableResult
func handle(_ event: UiEvent, router: NavigationRouter) -> UiEventHandlingResult {
    if let nav = event as? UiEventNavigate {
        if let route = appRoute(from: nav.destination) {
            router.push(route)
        }
        return .handled
    }
    if event is UiEventNavigateUp {
        router.pop()
        return .handled
    }
    if let scroll = event as? UiEventOnScrollToIndex {
        return .scrollToIndex(Int(scroll.index))
    }
    return .handled
}

/// Map a Kotlin `AppDestination` (passed inside `UiEvent.Navigate`) to its
/// Swift `AppRoute` counterpart.
///
/// Returns `nil` when the destination is unknown to this version of the iOS
/// host (which means we never crash on a future shared destination — we just
/// drop the navigation event and the user can retry).
@MainActor
func appRoute(from destination: Any) -> AppRoute? {
    if destination is Onboarding {
        return .onboarding
    }
    if let credentials = destination as? Credentials {
        return .credentials(
            email: credentials.email,
            exists: credentials.exists,
            provider: credentials.provider
        )
    }
    if destination is ServerList {
        return .serverList
    }
    if let serverDetails = destination as? ServerDetails {
        return .serverDetails(id: serverDetails.id, name: serverDetails.name)
    }
    if destination is ItemList {
        return .itemList
    }
    if let itemDetails = destination as? ItemDetails {
        return .itemDetails(id: itemDetails.id, name: itemDetails.name)
    }
    if destination is MonumentList {
        return .monumentList
    }
    if let monumentDetails = destination as? MonumentDetails {
        return .monumentDetails(slug: monumentDetails.slug)
    }
    if destination is RaidScheduler {
        return .raidScheduler
    }
    if let raidForm = destination as? RaidForm {
        return .raidForm(raid: raidForm.raid)
    }
    if let raidDetail = destination as? RaidDetail {
        return .raidDetail(raid: raidDetail.raid)
    }
    if destination is shared.Settings {
        return .settings
    }
    if destination is ChangePassword {
        return .changePassword
    }
    if destination is DeleteAccount {
        return .deleteAccount
    }
    if let upgrade = destination as? UpgradeAccount {
        return .upgradeAccount(source: AppRoute.boxed(appRoute(from: upgrade.source as Any)))
    }
    if let confirm = destination as? ConfirmEmail {
        return .confirmEmail(source: AppRoute.boxed(appRoute(from: confirm.source as Any)))
    }
    if destination is PrivacyPolicy {
        return .privacyPolicy
    }
    if let reset = destination as? ResetPassword {
        return .resetPassword(email: reset.email)
    }
    if destination is Terms {
        return .terms
    }
    if destination is About {
        return .about
    }
    if let subscription = destination as? shared.Subscription {
        return .subscription(
            plan: subscription.plan,
            source: AppRoute.boxed(appRoute(from: subscription.source as Any))
        )
    }
    return nil
}
