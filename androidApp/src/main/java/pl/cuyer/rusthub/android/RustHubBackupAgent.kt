package pl.cuyer.rusthub.android

import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.data.local.backup.BackgroundRestoreRuntime
import pl.cuyer.rusthub.data.local.backup.RestoreCredentialsBackupAgent

class RustHubBackupAgent : RestoreCredentialsBackupAgent() {
    override suspend fun restoreSession(preferences: UserPreferencesProto) {
        BackgroundRestoreRuntime(applicationContext, BuildConfig.BASE_URL, BuildConfig.DEBUG)
            .restore(preferences)
    }
}
