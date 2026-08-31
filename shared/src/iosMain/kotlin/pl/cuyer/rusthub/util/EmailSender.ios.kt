package pl.cuyer.rusthub.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual class EmailSender {
    /**
     * Opens the system mail composer. Called straight from the UI thread rather than
     * dispatched onto the main queue, because `openURL` only reports whether a handler
     * took the mailto: link through its return value, and an async dispatch would drop it.
     */
    actual fun sendEmail(recipient: String, subject: String): Boolean {
        val encodedSubject = subject.percentEncodeQueryComponent()
        val url = NSURL.URLWithString("mailto:$recipient?subject=$encodedSubject") ?: return false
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
