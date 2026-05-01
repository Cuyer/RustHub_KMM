package pl.cuyer.rusthub.util

expect class RemoteConfig() {
    fun getBoolean(key: String): Boolean
    fun getLong(key: String): Long
    fun getString(key: String): String
}

object RemoteConfigKeys {
    const val GOOGLE_AUTH_ENABLED = "GOOGLE_AUTH_ENABLED"
    const val VK_AUTH_ENABLED = "VK_AUTH_ENABLED"
    const val FEATURE_SUBSCRIPTION_ENABLED = "FEATURE_SUBSCRIPTION_ENABLED"
    const val FEATURE_ADS_ENABLED = "FEATURE_ADS_ENABLED"
    const val ADS_SERVER_LIST_ENABLED = "ADS_SERVER_LIST_ENABLED"
    const val ADS_ITEM_LIST_ENABLED = "ADS_ITEM_LIST_ENABLED"
    const val ADS_MONUMENT_LIST_ENABLED = "ADS_MONUMENT_LIST_ENABLED"
    const val ADS_SERVER_DETAILS_ENABLED = "ADS_SERVER_DETAILS_ENABLED"
    const val ADS_ITEM_DETAILS_ENABLED = "ADS_ITEM_DETAILS_ENABLED"
    const val ADS_MONUMENT_DETAILS_ENABLED = "ADS_MONUMENT_DETAILS_ENABLED"
    const val ADS_POLICY_JSON = "ADS_POLICY_JSON"
}
