package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual object BuildType {
    actual val isDebug: Boolean
        get() = AndroidEnvironmentConfigHolder.getConfigOrNull()?.isDebug ?: false
}
