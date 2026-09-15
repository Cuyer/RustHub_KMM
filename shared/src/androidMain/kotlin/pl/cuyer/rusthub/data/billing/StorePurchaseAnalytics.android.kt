package pl.cuyer.rusthub.data.billing

/**
 * Nothing to add: with the Firebase project linked to Google Play, Google
 * Analytics records Play purchases as `in_app_purchase` by itself, and logging
 * one here as well would count every purchase twice.
 */
internal actual fun logStorePurchase(storeProductId: String) = Unit
