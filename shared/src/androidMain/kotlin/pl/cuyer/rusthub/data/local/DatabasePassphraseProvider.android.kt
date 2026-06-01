package pl.cuyer.rusthub.data.local

import android.content.Context

@Suppress("DEPRECATION", "UNUSED_PARAMETER")
actual class DatabasePassphraseProvider(context: Context) {
    actual suspend fun getPassphrase(): String = ""
}
