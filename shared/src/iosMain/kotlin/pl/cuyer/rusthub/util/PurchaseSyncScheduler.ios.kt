package pl.cuyer.rusthub.util

/**
 * Deliberately empty. Nothing can queue a purchase for sync under RevenueCat:
 * purchases carry no confirmable token, `getOwnedPurchases()` answers empty and
 * entitlement arrives through the RevenueCat webhook, so `ConfirmPurchaseUseCase`
 * never runs and no pending purchase row can exist on iOS.
 */
actual class PurchaseSyncScheduler {
    actual fun schedule() {}
}
