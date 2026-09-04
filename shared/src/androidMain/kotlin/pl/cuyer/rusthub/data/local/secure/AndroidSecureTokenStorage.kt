package pl.cuyer.rusthub.data.local.secure

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore + AES/GCM + DataStore<ByteArray> wokół Json'owego payloadu.
 *
 * Klucz AES nigdy nie opuszcza Keystore (StrongBox jeśli jest dostępny);
 * IV jest losowy per zapis, dopisywany na początek pliku. DataStore zapewnia
 * atomowy update i obsługę crashy w trakcie zapisu.
 *
 * Wzorzec został przeniesiony z dawnego `DatabasePassphraseProvider.android.kt`
 * — używamy go ponownie, ale teraz dla payloadu tokenów zamiast passphrase'a
 * SQLCipher.
 */
class AndroidSecureTokenStorage(
    private val context: Context,
    private val json: Json = DefaultJson,
) : SecureTokenStorage {

    private val keyStore: KeyStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }
    private val storageFile: File by lazy(LazyThreadSafetyMode.NONE) {
        File(context.filesDir, STORAGE_FILE_NAME)
    }
    /**
     * What the last disk read or write left behind, or null until either has
     * happened. A [MutableStateFlow] so the fill-if-empty in [load] and the
     * overwrites in [save] and [clear] are each one atomic step, with no lock.
     */
    private val cache = MutableStateFlow<CachedTokens?>(null)

    /** A settled cache; [tokens] is null when there is no session on disk. */
    private data class CachedTokens(val tokens: SecureTokens?)

    private inner class TokensSerializer : Serializer<ByteArray> {
        override val defaultValue: ByteArray = ByteArray(0)

        override suspend fun readFrom(input: InputStream): ByteArray {
            val bytes = input.readBytes()
            if (bytes.size <= IV_SIZE) return ByteArray(0)
            val iv = bytes.copyOfRange(0, IV_SIZE)
            val cipherData = bytes.copyOfRange(IV_SIZE, bytes.size)
            val cipher = Cipher.getInstance(AES_MODE)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(cipherData)
        }

        override suspend fun writeTo(t: ByteArray, output: OutputStream) {
            if (t.isEmpty()) {
                withContext(Dispatchers.IO) {
                    output.write(ByteArray(0))
                }
                return
            }
            val cipher = Cipher.getInstance(AES_MODE)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(t)
            withContext(Dispatchers.IO) {
                output.write(iv + encrypted)
            }
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val dataStore: DataStore<ByteArray> by lazy {
        DataStoreFactory.create(
            serializer = TokensSerializer(),
            scope = scope,
            produceFile = { storageFile },
        )
    }

    override suspend fun save(tokens: SecureTokens) {
        val payload = json.encodeToString(tokens).encodeToByteArray()
        dataStore.updateData { payload }
        cache.update { CachedTokens(tokens) }
    }

    override suspend fun load(): SecureTokens? {
        cache.value?.let { return it.tokens }
        val raw = try {
            dataStore.data.first()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Skarbiec uszkodzony albo klucz w Keystore zniknął (np. wymiana
            // urządzenia, fabryczny reset Keystore'u). Czyścimy stan i zmuszamy
            // użytkownika do ponownego zalogowania.
            resetStorage()
            ByteArray(0)
        }
        val tokens = if (raw.isEmpty()) {
            null
        } else {
            runCatching { json.decodeFromString<SecureTokens>(raw.decodeToString()) }
                .getOrNull()
        }
        // A save or clear that landed while the disk was being read is newer
        // than what was read, so only an empty cache takes the disk's answer.
        cache.compareAndSet(expect = null, update = CachedTokens(tokens))
        return cache.value?.tokens
    }

    override suspend fun clear() {
        dataStore.updateData { ByteArray(0) }
        cache.update { CachedTokens(null) }
    }

    private fun resetStorage() {
        runCatching {
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
        runCatching { storageFile.delete() }
    }

    private fun getOrCreateKey(): SecretKey {
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        return try {
            generateKey()
        } catch (_: ProviderException) {
            resetStorage()
            generateKey()
        } catch (_: KeyStoreException) {
            resetStorage()
            generateKey()
        }
    }

    private fun generateKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(false)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        private const val KEY_ALIAS = "RustHubSecureTokensKey"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_MODE = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val GCM_TAG_BITS = 128
        private const val STORAGE_FILE_NAME = "secure_tokens_v1"
        private val DefaultJson = Json { ignoreUnknownKeys = true }
    }
}
