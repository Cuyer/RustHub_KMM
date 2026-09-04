package pl.cuyer.rusthub.presentation.di

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

object AndroidEnvironmentConfigHolder {
    // Set once from Application.onCreate, read from any thread afterwards.
    private val environmentConfig = MutableStateFlow<EnvironmentConfig?>(null)

    fun initialize(config: EnvironmentConfig) {
        environmentConfig.update { config }
    }

    fun getConfigOrNull(): EnvironmentConfig? = environmentConfig.value

    fun requireConfig(): EnvironmentConfig {
        return checkNotNull(environmentConfig.value) {
            "EnvironmentConfig was not initialized. Initialize it from the Android app first."
        }
    }
}
