package pl.cuyer.rusthub.android

import pl.cuyer.rusthub.android.config.AndroidAppConfiguration
import pl.cuyer.rusthub.config.AppConfiguration
import pl.cuyer.rusthub.presentation.di.RustHubApplication

class AndroidRustHubApplication : RustHubApplication() {
    override fun provideAppConfiguration(): AppConfiguration = AndroidAppConfiguration()
}
