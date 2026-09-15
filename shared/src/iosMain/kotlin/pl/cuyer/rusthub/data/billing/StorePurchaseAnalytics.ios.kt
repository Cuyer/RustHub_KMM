package pl.cuyer.rusthub.data.billing

/**
 * RevenueCat buys through StoreKit 2 on iOS (purchases-kmp maps
 * `StoreKitVersion.DEFAULT` to StoreKit 2), and Firebase only collects
 * `in_app_purchase` by itself for StoreKit 1 transactions, so no iOS purchase
 * reached Analytics. The Swift host logs the verified StoreKit transaction for
 * this product instead, through [IosPurchaseAnalyticsBridge].
 */
internal actual fun logStorePurchase(storeProductId: String) {
    IosPurchaseAnalyticsBridge.log(storeProductId)
}

/**
 * Swift side of [logStorePurchase]. FirebaseAnalytics'
 * `Analytics.logTransaction(_:)` takes a StoreKit 2 `Transaction`, which only
 * the Swift host can reach. Mirrors the [pl.cuyer.rusthub.util.AppAnalytics]
 * bridge: until [configure] runs, a purchase is simply not logged.
 */
object IosPurchaseAnalyticsBridge {
    private var logTransaction: ((String) -> Unit)? = null

    /**
     * Called once from `iOSApp.init`, before `doInitKoin`.
     *
     * @param logTransaction receives the App Store product id of a purchase the
     *   store has just completed; `PurchaseAnalyticsBridge` in
     *   AnalyticsBridge.swift looks up and logs its transaction.
     */
    fun configure(logTransaction: (String) -> Unit) {
        this.logTransaction = logTransaction
    }

    internal fun log(productId: String) {
        logTransaction?.invoke(productId)
    }
}
