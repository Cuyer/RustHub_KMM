package pl.cuyer.rusthub.util

import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UINavigationController
import platform.UIKit.UITabBarController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class ShareHandler {
    actual fun share(text: String) {
        dispatch_async(dispatch_get_main_queue()) {
            val presenter = UIApplication.sharedApplication.keyWindow
                ?.rootViewController
                ?.topPresentedViewController()
                ?: return@dispatch_async

            val activity = UIActivityViewController(
                activityItems = listOf(text),
                applicationActivities = null,
            )
            activity.popoverPresentationController?.setSourceView(presenter.view)
            presenter.presentViewController(activity, animated = true, completion = null)
        }
    }
}

private fun UIViewController.topPresentedViewController(): UIViewController {
    var current: UIViewController = this
    while (true) {
        val next = when (current) {
            is UINavigationController -> current.visibleViewController
            is UITabBarController -> current.selectedViewController
            else -> current.presentedViewController
        } ?: return current
        current = next
    }
}
