@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package pl.cuyer.rusthub.data.local.secure

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFTypeRefVar
import platform.Foundation.NSCopyingProtocol
import platform.Foundation.NSData
import platform.Foundation.NSMutableDictionary
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dictionaryWithCapacity
import platform.Foundation.setObject
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.darwin.OSStatus

/**
 * Implementacja [SecureTokenStorage] na iOS oparta o Keychain Services.
 *
 * Trzymamy jeden rekord generic password z payloadem JSON [SecureTokens]
 * w polu `kSecValueData`. Dostępność `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`
 * — token zostaje na urządzeniu, nie wędruje przez iCloud, ale jest dostępny
 * w tle (workery refresh tokenu) po pierwszym odblokowaniu po reboot'cie.
 *
 * NSMutableDictionary jest toll-free bridged do CFDictionaryRef, więc
 * przekazujemy go bezpośrednio do Sec*Item.
 */
@Suppress("UNCHECKED_CAST")
class IosSecureTokenStorage(
    private val service: String = DEFAULT_SERVICE,
    private val account: String = DEFAULT_ACCOUNT,
    private val json: Json = DefaultJson,
) : SecureTokenStorage {

    override suspend fun save(tokens: SecureTokens) {
        val payload = json.encodeToString(tokens)
        val data = payload.toUtf8NSData() ?: return

        // 1. Pierwsza próba: update istniejącego wpisu (najczęstszy przypadek
        //    przy refreshu tokenu).
        val matchQuery = baseQuery()
        val updateAttrs = NSMutableDictionary.dictionaryWithCapacity(1u).apply {
            setSecurityValue(data, kSecValueData)
        }
        val updateStatus = SecItemUpdate(matchQuery.asCFDictionary(), updateAttrs.asCFDictionary())

        if (updateStatus == errSecItemNotFound) {
            // 2. Brak wpisu — dodaj świeży, z atrybutem dostępności.
            val addQuery = baseQuery().apply {
                setSecurityValue(data, kSecValueData)
                setSecurityValue(kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly, kSecAttrAccessible)
            }
            SecItemAdd(addQuery.asCFDictionary(), null)
        }
    }

    override suspend fun load(): SecureTokens? = memScoped {
        val query = baseQuery().apply {
            setSecurityValue(true, kSecReturnData)
            setSecurityValue(kSecMatchLimitOne, kSecMatchLimit)
        }

        val resultRef = alloc<CFTypeRefVar>()
        val status: OSStatus = SecItemCopyMatching(query.asCFDictionary(), resultRef.ptr)
        if (status == errSecItemNotFound) return@memScoped null
        if (status != errSecSuccess) return@memScoped null

        val data = resultRef.value as? NSData ?: return@memScoped null
        val raw = data.toByteArray()
        if (raw.isEmpty()) return@memScoped null
        runCatching { json.decodeFromString<SecureTokens>(raw.decodeToString()) }.getOrNull()
    }

    override suspend fun clear() {
        SecItemDelete(baseQuery().asCFDictionary())
    }

    private fun baseQuery(): NSMutableDictionary {
        return NSMutableDictionary.dictionaryWithCapacity(4u).apply {
            setSecurityValue(kSecClassGenericPassword, kSecClass)
            setSecurityValue(service.toNSString(), kSecAttrService)
            setSecurityValue(account.toNSString(), kSecAttrAccount)
        }
    }

    private companion object {
        private const val DEFAULT_SERVICE = "pl.cuyer.rusthub.secure_tokens"
        private const val DEFAULT_ACCOUNT = "rusthub.tokens.v1"
        private val DefaultJson = Json { ignoreUnknownKeys = true }
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun NSMutableDictionary.asCFDictionary(): CFDictionaryRef? {
    @Suppress("CAST_NEVER_SUCCEEDS", "UNCHECKED_CAST")
    return this as CFDictionaryRef?
}

private fun NSMutableDictionary.setSecurityValue(value: Any?, key: Any?) {
    setObject(value as Any, forKey = key as NSCopyingProtocol)
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun String.toNSString(): NSString = NSString.create(string = this) as NSString

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun String.toUtf8NSData(): NSData? =
    this.toNSString().dataUsingEncoding(NSUTF8StringEncoding)

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val length = this.length.toInt()
    if (length == 0) return ByteArray(0)
    val out = ByteArray(length)
    val source = this.bytes ?: return ByteArray(0)
    val byteSource = source.reinterpret<ByteVar>()
    for (i in 0 until length) {
        out[i] = byteSource[i]
    }
    return out
}
