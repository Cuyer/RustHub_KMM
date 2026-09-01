package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import pl.cuyer.rusthub.domain.model.NotificationDeepLink

/**
 * Hands a URL opened by the system to Compose.
 *
 * Android gets its deep links from the launch intent, which MainActivity can
 * read directly. On iOS the URL arrives in SwiftUI's `onOpenURL`, outside the
 * Compose tree, so it needs somewhere to land until NavigationRoot collects it.
 * A single hot flow is enough: NavigationRoot already consumes each link once
 * and resets the value, and a link that arrives before the tree is composed is
 * still there when it subscribes.
 */
object IosDeepLinkBridge {
    val pending = MutableStateFlow<NotificationDeepLink?>(null)

    /** Called from Swift's `onOpenURL` after the shared parser has run. */
    fun deliver(link: NotificationDeepLink) {
        pending.value = link
    }
}
