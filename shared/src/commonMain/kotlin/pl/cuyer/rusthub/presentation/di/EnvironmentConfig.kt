package pl.cuyer.rusthub.presentation.di

data class EnvironmentConfig(
    val baseUrl: String,
    val privacyPolicyUrl: String,
    val termsUrl: String,
    val useEncryptedDb: Boolean,
    val isDebug: Boolean,
)
