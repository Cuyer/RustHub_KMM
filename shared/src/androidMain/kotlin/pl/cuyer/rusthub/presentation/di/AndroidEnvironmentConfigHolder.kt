package pl.cuyer.rusthub.presentation.di

internal object AndroidEnvironmentConfigHolder {
    @Volatile
    private var environmentConfig: EnvironmentConfig? = null

    fun initialize(config: EnvironmentConfig) {
        environmentConfig = config
    }

    fun getConfigOrNull(): EnvironmentConfig? = environmentConfig

    fun requireConfig(): EnvironmentConfig {
        return checkNotNull(environmentConfig) {
            "EnvironmentConfig was not initialized. Initialize it from the Android app first."
        }
    }
}
