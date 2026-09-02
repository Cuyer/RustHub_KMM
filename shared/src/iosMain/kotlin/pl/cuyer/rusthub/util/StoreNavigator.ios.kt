package pl.cuyer.rusthub.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class StoreNavigator {
    /**
     * The App Store product page, straight into the review composer.
     *
     * Apple addresses a product page by its numeric App Store id, never by the
     * bundle identifier (the previous `itms-apps://itunes.apple.com/app/<bundle
     * id>` resolved to nothing). `action=write-review` is Apple's documented
     * deep link for a rating the user asked to give themselves, which is what
     * the Settings "Rate the app" row is; the unprompted ask goes through
     * [StoreReviewRequester] instead.
     */
    actual fun openStore() {
        open("https://apps.apple.com/app/id$APP_STORE_ID?action=write-review")
    }

    actual fun openSubscriptionManagement(productId: String) {
        open("https://apps.apple.com/account/subscriptions")
    }

    private fun open(string: String) {
        val url = NSURL.URLWithString(string) ?: return
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.openURL(
                url,
                options = emptyMap<Any?, Any?>(),
                completionHandler = null,
            )
        }
    }

    private companion object {
        /** App Store Connect app id of `pl.cuyer.rusthub.ios`. */
        const val APP_STORE_ID = "6806835447"
    }
}
