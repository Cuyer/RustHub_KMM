package pl.cuyer.rusthub.data.local.secure

/**
 * Platformowo-natywny skarbiec na tokeny dostępowe — Android Keystore +
 * szyfrowane DataStore, iOS Keychain Services. Patrz Phase 3 w
 * docs/refactor-server-storage.md.
 *
 * Kontrakt:
 *  * `save` musi być atomowe (cały [SecureTokens] w jednej operacji),
 *  * `load` zwraca `null`, kiedy skarbiec jest pusty (świeża instalacja /
 *    po `clear` / po wylogowaniu),
 *  * `clear` po sobie czyści również wszelkie cache w pamięci.
 */
interface SecureTokenStorage {
    suspend fun save(tokens: SecureTokens)
    suspend fun load(): SecureTokens?
    suspend fun clear()
}
