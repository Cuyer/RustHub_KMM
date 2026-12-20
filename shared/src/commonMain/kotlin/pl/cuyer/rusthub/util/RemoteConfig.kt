package pl.cuyer.rusthub.util

/**
 * Firebase Remote Config, kept as a skeleton: the app reads no parameters today (owner,
 * 2026-12-20). To add one, name it in [RemoteConfigKeys], give it an in-app default in both
 * actuals' `IN_APP_DEFAULTS`, and read it with [getBoolean], [getLong] or [getString].
 */
expect class RemoteConfig() {
    suspend fun fetchAndActivate(): Boolean
    fun getBoolean(key: String): Boolean
    fun getLong(key: String): Long
    fun getString(key: String): String
}

/** The parameters the app reads. None today. */
object RemoteConfigKeys
