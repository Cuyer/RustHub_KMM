package pl.cuyer.rusthub.data.local

/**
 * Pozostawione pusto po Phase 2 — wcześniej trzymało passphrase do SQLCipher,
 * dziś tokeny żyją w [pl.cuyer.rusthub.data.local.secure.SecureTokenStorage].
 * Klasa zostaje na potrzeby zachowania ABI starych snapshotów; do usunięcia
 * w kolejnym czyszczeniu.
 */
@Deprecated("Tokens migrated to SecureTokenStorage. To be removed.")
expect class DatabasePassphraseProvider {
    suspend fun getPassphrase(): String
}
