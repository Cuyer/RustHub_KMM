package pl.cuyer.rusthub.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual class EmailSender {
    /**
     * Opens the system mail composer. Called straight from the UI thread rather than
     * dispatched onto the main queue, because `openURL` only reports whether a handler
     * took the mailto: link through its return value, and an async dispatch would drop it.
     *
     * There is no `MFMailComposeViewController` here, so [body] rides in the `mailto:`
     * query rather than being set on a compose controller. Same visible result — Mail
     * opens with the body prefilled — with two consequences worth knowing: the whole
     * report has to survive percent-encoding (it does; it is short and plain ASCII apart
     * from the translated prompt), and an empty [body] is left off the URL entirely
     * rather than appended as `&body=`, which some handlers render as a leading blank
     * line.
     */
    actual fun sendEmail(recipient: String, subject: String, body: String): Boolean {
        val query = buildString {
            append("subject=")
            append(subject.percentEncodeQueryComponent())
            if (body.isNotEmpty()) {
                append("&body=")
                append(body.percentEncodeQueryComponent())
            }
        }
        val url = NSURL.URLWithString("mailto:$recipient?$query") ?: return false
        return UIApplication.sharedApplication.openURL(url)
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
