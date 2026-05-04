//
//  KoinDI.swift
//  iosApp
//
//  Block 00 — Foundation. Thin Swift facade over the shared Koin graph.
//
//  The Kotlin side exposes per-VM factories on `KoinHelper`
//  (`shared/src/iosMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinHelper.ios.kt`).
//  Each `Observable<Vm>` wrapper resolves its VM through one of these typed
//  accessors. This avoids the need for a generic Skie-shaped `resolve<T>()`,
//  which is impractical without the Skie plugin in this project.
//
//  When a future migration block registers a new VM in
//  `KoinInitializer.ios.kt#platformModule`, also add a typed factory here that
//  mirrors `KoinHelper`'s factory, so SwiftUI screens have a single, typed
//  call site (`KoinDI.shared.<vm>(...)`).
//

import Foundation
import shared

@MainActor
final class KoinDI {

    static let shared = KoinDI()

    private init() {}

    // MARK: - Raw Koin access

    /// Underlying Kotlin `Koin` instance. Most call sites should NOT use this;
    /// prefer the typed factories below. Exposed for blocks that need ad-hoc
    /// lookups during one-off bootstrapping (e.g. `BillingRepository`).
    var koin: Koin_coreKoin {
        return KoinHelper.shared.koin
    }

    // MARK: - No-arg factories (mirror KoinHelper)

    func startup() -> StartupViewModel {
        return KoinHelper.shared.startup()
    }

    func onboarding() -> OnboardingViewModel {
        return KoinHelper.shared.onboarding()
    }

    func settings() -> SettingsViewModel {
        return KoinHelper.shared.settings()
    }

    func item() -> ItemViewModel {
        return KoinHelper.shared.item()
    }

    func monument() -> MonumentViewModel {
        return KoinHelper.shared.monument()
    }

    func confirmEmail() -> ConfirmEmailViewModel {
        return KoinHelper.shared.confirmEmail()
    }

    func changePassword() -> ChangePasswordViewModel {
        return KoinHelper.shared.changePassword()
    }

    func deleteAccount() -> DeleteAccountViewModel {
        return KoinHelper.shared.deleteAccount()
    }

    func upgrade() -> UpgradeViewModel {
        return KoinHelper.shared.upgrade()
    }

    // MARK: - Parameterised factories

    func credentials(
        email: String,
        exists: Bool,
        provider: AuthProvider?
    ) -> CredentialsViewModel {
        return KoinHelper.shared.credentials(
            email: email,
            exists: exists,
            provider: provider
        )
    }

    func resetPassword(email: String) -> ResetPasswordViewModel {
        return KoinHelper.shared.resetPassword(email: email)
    }

    func itemDetails(id: Int64, name: String?) -> ItemDetailsViewModel {
        return KoinHelper.shared.itemDetails(id: id, name: name)
    }

    func monumentDetails(slug: String) -> MonumentDetailsViewModel {
        return KoinHelper.shared.monumentDetails(slug: slug)
    }

    func subscription(plan: SubscriptionPlan?) -> SubscriptionViewModel {
        return KoinHelper.shared.subscription(plan: plan)
    }

    func nativeAdPlacement(placement: AdPlacement) -> NativeAdPlacementViewModel {
        return KoinHelper.shared.nativeAdPlacement(placement: placement)
    }

    // MARK: - Block 03: Server

    func server() -> ServerViewModel {
        return KoinHelper.shared.server()
    }

    func serverDetails(id: Int64, name: String) -> ServerDetailsViewModel {
        return KoinHelper.shared.serverDetails(id: id, name: name)
    }

    // MARK: - Block 06: Raid

    func raidScheduler() -> RaidSchedulerViewModel {
        return KoinHelper.shared.raidScheduler()
    }

    func raidForm(raid: Raid?) -> RaidFormViewModel {
        return KoinHelper.shared.raidForm(raid: raid)
    }

    func raidDetail(raid: Raid) -> RaidDetailViewModel {
        return KoinHelper.shared.raidDetail(raid: raid)
    }
}
