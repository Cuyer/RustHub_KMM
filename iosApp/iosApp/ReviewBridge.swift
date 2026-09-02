import Foundation
import StoreKit
import UIKit
import shared

/// Wires the shared `IosStoreReviewBridge` seam to StoreKit's
/// `AppStore.requestReview(in:)`. App Store Review Guideline 5.6.1 requires the
/// provided API for review prompts and disallows custom ones, so the shared
/// `ReviewPromptCoordinator` asks through here on iOS and never shows the
/// app-owned rating dialog. StoreKit decides whether the sheet appears (at most
/// three times per 365 days, never on TestFlight builds) and reports nothing
/// back, so the call is fire-and-forget by contract.
enum ReviewBridge {
    static func register() {
        IosStoreReviewBridge.shared.requestReview = {
            Task { @MainActor in
                guard let scene = UIApplication.shared.connectedScenes
                    .compactMap({ $0 as? UIWindowScene })
                    .first(where: { $0.activationState == .foregroundActive })
                else { return }
                AppStore.requestReview(in: scene)
            }
        }
    }
}
