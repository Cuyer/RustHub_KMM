package pl.cuyer.rusthub.util

import org.koin.core.component.KoinComponent
import pl.cuyer.rusthub.config.AppConfiguration
import pl.cuyer.rusthub.config.AppConfigurationHolder

actual object BuildType : KoinComponent {
    private fun resolveConfiguration(): AppConfiguration? {
        AppConfigurationHolder.configuration?.let { return it }
        return runCatching { getKoin().get<AppConfiguration>() }.getOrNull()
    }

    actual val isDebug: Boolean
        get() = resolveConfiguration()?.debuggable ?: false
}
