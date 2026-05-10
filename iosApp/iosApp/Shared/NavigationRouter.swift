//
//  NavigationRouter.swift
//  iosApp
//
//  Block 00 — Foundation. Owns the NavigationPath for each tab and provides a
//  single API surface that `UiEventHandler` mutates when shared VMs emit
//  navigation events.
//
//  The Android host uses Navigation 3's `NavBackStack`. On iOS each tab gets
//  its own `NavigationStack(path:)` so back stacks don't bleed between tabs.
//  The currently-active tab routes events; cross-tab navigation flips the
//  selected tab first and then pushes onto the destination tab's stack.
//

import SwiftUI
import shared

/// Identifiers for the four root tabs in `ContentView`. Mirrors the order the
/// `TabView` declares them in.
enum AppTab: Hashable {
    case servers
    case items
    case monuments
    case raids
    case settings
}

@MainActor
final class NavigationRouter: ObservableObject {

    // MARK: - Tab paths

    /// `@Published NavigationPath` per tab, bound to the corresponding
    /// `NavigationStack(path:)` in `ContentView`.
    @Published var servers = NavigationPath()
    @Published var items = NavigationPath()
    @Published var monuments = NavigationPath()
    @Published var raids = NavigationPath()
    @Published var settings = NavigationPath()

    /// The currently-selected tab. `ContentView` binds this to its `TabView`'s
    /// selection. Defaults to `.servers` (matches the Android start destination
    /// when the user is signed in).
    @Published var selectedTab: AppTab = .servers

    // MARK: - Mutation API (used by UiEventHandler)

    /// Push `route` onto the currently-selected tab's stack. Used for forward
    /// navigation that should keep the user on the active tab (e.g. tapping a
    /// server in the list pushes its details onto the `servers` stack).
    func push(_ route: AppRoute) {
        push(route, on: selectedTab)
    }

    /// Push `route` onto a specific tab's stack. Use this when the destination
    /// belongs to a different tab than the currently active one. The router
    /// switches to the target tab first, then pushes.
    func push(_ route: AppRoute, on tab: AppTab) {
        if selectedTab != tab {
            selectedTab = tab
        }
        mutatePath(for: tab) { $0.append(route) }
    }

    /// Pop the top of the currently-selected tab's stack. No-op if the stack
    /// is empty (we never pop past the root — that's the OS's job via the
    /// system back gesture).
    func pop() {
        mutatePath(for: selectedTab) { path in
            guard !path.isEmpty else { return }
            path.removeLast()
        }
    }

    /// Pop everything except the root on the currently-selected tab.
    func popToRoot() {
        mutatePath(for: selectedTab) { path in
            guard !path.isEmpty else { return }
            path = NavigationPath()
        }
    }

    /// Replace the current tab's stack with `routes`. Used when the auth gate
    /// flips state (e.g. user signs out, the navigator should drop everything
    /// and land on `Onboarding` only).
    func replace(with routes: [AppRoute]) {
        mutatePath(for: selectedTab) { path in
            path = NavigationPath()
            for route in routes {
                path.append(route)
            }
        }
    }

    // MARK: - Internal helper

    private func mutatePath(for tab: AppTab, _ mutate: (inout NavigationPath) -> Void) {
        switch tab {
        case .servers:   mutate(&servers)
        case .items:     mutate(&items)
        case .monuments: mutate(&monuments)
        case .raids:     mutate(&raids)
        case .settings:  mutate(&settings)
        }
    }
}
