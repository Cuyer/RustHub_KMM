package pl.cuyer.rusthub.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class UrlOpener {
    actual fun openUrl(url: String) {
        val nsUrl = NSURL.URLWithString(url) ?: return
        dispatch_async(dispatch_get_main_queue()) {
            // Not the one-argument openURL:, deprecated since iOS 10 and inert since iOS 18:
            // UIKit logs "BUG IN CLIENT OF UIKIT ... Force returning false (NO)" and opens
            // nothing, which left the About screen's website link dead on every current device.
            UIApplication.sharedApplication.openURL(
                nsUrl,
                options = emptyMap<Any?, Any?>(),
                completionHandler = null,
            )
        }
    }
}
