package pl.cuyer.rusthub.util

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri

actual class EmailSender(private val activityProvider: ActivityProvider) {
    actual fun sendEmail(recipient: String, subject: String): Boolean {
        val context = activityProvider.currentActivity() ?: return false
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "mailto:".toUri()
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        val chooser = Intent.createChooser(intent, null)
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
