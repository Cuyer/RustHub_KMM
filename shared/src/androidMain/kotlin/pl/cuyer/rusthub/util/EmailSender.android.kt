package pl.cuyer.rusthub.util

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri

actual class EmailSender(private val activityProvider: ActivityProvider) {
    actual suspend fun sendEmail(recipient: String, subject: String, body: String): Boolean {
        val context = activityProvider.currentActivity() ?: return false
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "mailto:".toUri()
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            // Only when there is one: a blank EXTRA_TEXT makes some mail apps open
            // with the cursor below an empty line instead of at the top.
            if (body.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, body)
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
