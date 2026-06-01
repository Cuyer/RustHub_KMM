package pl.cuyer.rusthub.util

actual class RemoteConfig actual constructor() {
    actual suspend fun fetchAndActivate(): Boolean = false

    actual fun getBoolean(key: String): Boolean = when (key) {
        RemoteConfigKeys.VK_AUTH_ENABLED -> false
        else -> true
    }
    actual fun getLong(key: String): Long = 0L
    actual fun getString(key: String): String = ""
}
