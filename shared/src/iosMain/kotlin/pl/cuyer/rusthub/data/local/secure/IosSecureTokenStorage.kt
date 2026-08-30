@file:OptIn(ExperimentalForeignApi::class)

package pl.cuyer.rusthub.data.local.secure

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFIndex
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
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

/**
 * Keychain-backed [SecureTokenStorage].
 *
 * Dictionaries are built with CoreFoundation directly (`CFDictionaryCreate` +
 * `CFBridgingRetain` for values), mirroring multiplatform-settings'
 * KeychainSettings. The previous implementation cast `NSMutableDictionary`
 * to `CFDictionaryRef` with a plain Kotlin `as`, which Kotlin/Native rejects at
 * runtime (`NSDictionaryAsKMap cannot be cast to CPointer`) — so every save
 * threw, the session never persisted, and sign-in appeared to do nothing.
 */
class IosSecureTokenStorage(
    private val service: String = DEFAULT_SERVICE,
    private val account: String = DEFAULT_ACCOUNT,
    private val json: Json = DefaultJson,
) : SecureTokenStorage {

    override suspend fun save(tokens: SecureTokens) {
        val payload = json.encodeToString(tokens)
        val data = payload.toUtf8NSData() ?: return
        val dataRef = CFBridgingRetain(data)

        try {
            // Update first: the common case once a record exists.
            val updateStatus = cfDictionaryOf(
                kSecClass to kSecClassGenericPassword,
                kSecAttrService to serviceRef,
                kSecAttrAccount to accountRef,
            ) { query ->
                cfDictionaryOf(kSecValueData to dataRef) { attrs ->
                    SecItemUpdate(query, attrs)
                }
            }

            if (updateStatus == errSecItemNotFound) {
                cfDictionaryOf(
                    kSecClass to kSecClassGenericPassword,
                    kSecAttrService to serviceRef,
                    kSecAttrAccount to accountRef,
                    kSecValueData to dataRef,
                    kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
                ) { addQuery ->
                    SecItemAdd(addQuery, null)
                }
            }
        } finally {
            if (dataRef != null) CFRelease(dataRef)
        }
    }

    override suspend fun load(): SecureTokens? = memScoped {
        val resultVar = alloc<CFTypeRefVar>()
        val status = cfDictionaryOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceRef,
            kSecAttrAccount to accountRef,
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne,
        ) { query ->
            SecItemCopyMatching(query, resultVar.ptr)
        }
        if (status != errSecSuccess) return@memScoped null

        // CFBridgingRelease transfers ownership of the +1 result to ARC.
        val data = CFBridgingRelease(resultVar.value) as? NSData ?: return@memScoped null
        val raw = data.toByteArray()
        if (raw.isEmpty()) return@memScoped null
        runCatching { json.decodeFromString<SecureTokens>(raw.decodeToString()) }.getOrNull()
    }

    override suspend fun clear() {
        cfDictionaryOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceRef,
            kSecAttrAccount to accountRef,
        ) { query ->
            SecItemDelete(query)
        }
    }

    // Retained once for the storage's lifetime; the strings never change.
    private val serviceRef: CFTypeRef? = CFBridgingRetain(service.toNSString())
    private val accountRef: CFTypeRef? = CFBridgingRetain(account.toNSString())

    private companion object {
        private const val DEFAULT_SERVICE = "pl.cuyer.rusthub.secure_tokens"
        private const val DEFAULT_ACCOUNT = "rusthub.tokens.v1"
        private val DefaultJson = Json { ignoreUnknownKeys = true }
    }
}

/** Builds a CF dictionary, runs [block], releases the dictionary. */
private inline fun <T> cfDictionaryOf(
    vararg entries: Pair<CFTypeRef?, CFTypeRef?>,
    block: (CFDictionaryRef?) -> T,
): T = memScoped {
    val size = entries.size
    val keys = allocArrayOf(*Array(size) { entries[it].first })
    val values = allocArrayOf(*Array(size) { entries[it].second })
    val dict = CFDictionaryCreate(
        kCFAllocatorDefault,
        keys.reinterpret(),
        values.reinterpret(),
        size.convert<CFIndex>(),
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr,
    )
    try {
        block(dict)
    } finally {
        if (dict != null) CFRelease(dict)
    }
}

private fun String.toNSString(): NSString = NSString.create(string = this)

private fun String.toUtf8NSData(): NSData? =
    toNSString().dataUsingEncoding(NSUTF8StringEncoding)

private fun NSData.toByteArray(): ByteArray {
    val length = this.length.toInt()
    if (length == 0) return ByteArray(0)
    val out = ByteArray(length)
    val source = bytes?.reinterpret<kotlinx.cinterop.ByteVar>() ?: return ByteArray(0)
    for (i in 0 until length) out[i] = source[i]
    return out
}
