//
//  ObservableSubscriptionViewModel.swift
//  iosApp
//
//  Block 09 — Subscription. Wraps the shared `SubscriptionViewModel`.
//
//  Notes
//  - The shared `SubscriptionAction.Subscribe(plan, activity)` takes an
//    `activity: Any` — that's an Android Activity reference. On iOS we just
//    pass an `NSObject()` placeholder; the iOS `BillingRepositoryImpl` is a
//    stub today and ignores the activity, surfacing a "not available"
//    snackbar instead of running StoreKit. When real StoreKit is wired up,
//    the activity arg will be replaced with the relevant scene/window.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableSubscriptionViewModel: ObservableViewModel<SubscriptionState_> {

    private let vm: SubscriptionViewModel

    init(plan: SubscriptionPlan? = nil) {
        let resolved = KoinDI.shared.subscription(plan: plan)
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func subscribe(_ plan: SubscriptionPlan) {
        vm.onAction(action: SubscriptionActionSubscribe(plan: plan, activity: NSObject()))
    }
}
