package pl.cuyer.rusthub.util

import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual class EmailSender {
    /**
     * Opens the system mail composer and reports whether a mail client took the link.
     *
     * The answer comes from the completion handler of `open(_:options:completionHandler:)`,
     * which UIKit calls on the main thread once it has tried. It used to be the return value
     * of the one-argument `openURL:`, but since iOS 18 that call opens nothing and returns
     * `false` ("BUG IN CLIENT OF UIKIT ... Force returning false (NO)"), so Report a bug,
     * Suggest a feature and Report an ad all ended in the failure snackbar without Mail.
     *
     * There is no `MFMailComposeViewController` here, so [body] rides in the `mailto:`
     * query rather than being set on a compose controller. Same visible result — Mail
     * opens with the body prefilled — with two consequences worth knowing: the whole
     * report has to survive percent-encoding (it does; it is short and plain ASCII apart
     * from the translated prompt), and an empty [body] is left off the URL entirely
     * rather than appended as `&body=`, which some handlers render as a leading blank
     * line.
     */
    actual suspend fun sendEmail(recipient: String, subject: String, body: String): Boolean {
        val query = buildString {
            append("subject=")
            append(subject.percentEncodeQueryComponent())
            if (body.isNotEmpty()) {
                append("&body=")
                append(body.percentEncodeQueryComponent())
            }
        }
        val url = NSURL.URLWithString("mailto:$recipient?$query") ?: return false
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                UIApplication.sharedApplication.openURL(
                    url,
                    options = emptyMap<Any?, Any?>(),
                    completionHandler = { opened ->
                        if (continuation.isActive) continuation.resume(opened)
                    },
                )
            }
        }
    }
}

private fun String.percentEncodeQueryComponent(): String {
    val allowed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    val hex = "0123456789ABCDEF"
    return buildString {
        for (byte in encodeToByteArray()) {
            val value = byte.toInt() and 0xFF
            val char = value.toChar()
            if (char in allowed) {
                append(char)
            } else {
                append('%')
                append(hex[value shr 4])
                append(hex[value and 0x0F])
            }
        }
    }
}
