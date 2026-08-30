package pl.cuyer.rusthub.util

/**
 * Seam to FirebaseMessaging / FirebaseInstallations, which only the Swift
 * host links (MessagingBridge.swift assigns these at startup). Mirrors the
 * pattern of IosAdsBridge / IosAppCheckBridge.
 */
object IosMessagingBridge {
    /** Reports the Firebase installation id (or null) plus an error string. */
    var fetchInstallationId: ((callback: (String?, String?) -> Unit) -> Unit)? = null

    /** Fire-and-forget FCM topic (un)subscription. */
    var subscribeTopic: ((topic: String) -> Unit)? = null
    var unsubscribeTopic: ((topic: String) -> Unit)? = null
}
