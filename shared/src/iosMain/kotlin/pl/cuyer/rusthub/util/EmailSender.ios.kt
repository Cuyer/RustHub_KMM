package pl.cuyer.rusthub.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class EmailSender {
    actual fun sendEmail(recipient: String, subject: String) {
        val encodedSubject = subject.percentEncodeQueryComponent()
        val url = NSURL.URLWithString("mailto:$recipient?subject=$encodedSubject") ?: return
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.openURL(url)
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
