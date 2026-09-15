package pl.cuyer.rusthub.data.billing

/**
 * Passes a purchase the store has just completed to the platform's analytics
 * SDK, where that SDK cannot see the purchase by itself. Called by
 * [RevenueCatBillingRepository] once per successful purchase call, with the
 * store's own product id.
 *
 * Not a custom event: each SDK records its standard `in_app_purchase`, revenue
 * included, from the store transaction.
 */
internal expect fun logStorePurchase(storeProductId: String)
