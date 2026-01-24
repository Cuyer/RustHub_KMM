package pl.cuyer.rusthub.config

interface AppConfiguration {
    val debuggable: Boolean
    val baseUrl: String
    val privacyPolicyUrl: String
    val termsUrl: String
    val useEncryptedDb: Boolean
}
