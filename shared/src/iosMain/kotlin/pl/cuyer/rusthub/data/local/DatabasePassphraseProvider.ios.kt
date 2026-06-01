package pl.cuyer.rusthub.data.local

@Suppress("DEPRECATION")
actual class DatabasePassphraseProvider {
    actual suspend fun getPassphrase(): String = ""
}
