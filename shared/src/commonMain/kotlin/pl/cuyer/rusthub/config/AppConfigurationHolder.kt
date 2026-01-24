package pl.cuyer.rusthub.config

object AppConfigurationHolder {
    @Volatile
    var configuration: AppConfiguration? = null
}
