package pl.cuyer.rusthub.data.local.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.util.rethrowIfCancellation

/** Android runs this with a base Application and no providers, Activity, or foreground Koin graph. */
abstract class RestoreCredentialsBackupAgent : BackupAgent() {
    protected abstract suspend fun restoreSession(preferences: UserPreferencesProto)
    protected open val restoreBudgetMillis: Long = 20_000L

    // fullBackupOnly preserves Auto Backup. These key/value callbacks are unused.
    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput?,
        newState: ParcelFileDescriptor?,
    ) = Unit

    override fun onRestore(
        data: BackupDataInput?,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?,
    ) = Unit

    override fun onFullBackup(data: FullBackupDataOutput) {
        val preferences = PortablePreferencesBackup(this)
        val clones = PortableCloneLibraryBackup(this)
        try {
            runBlocking(Dispatchers.IO) {
                try {
                    preferences.prepare()
                } catch (error: Exception) {
                    error.rethrowIfCancellation()
                    logDeferred("Settings backup", error)
                }
                try {
                    clones.prepare()
                } catch (error: Exception) {
                    error.rethrowIfCancellation()
                    logDeferred("Clone library backup", error)
                }
            }
            // Retains the framework's XML allow-list, exclusions, and transport conditions.
            super.onFullBackup(data)
        } finally {
            preferences.discardSnapshot()
            clones.discardSnapshot()
        }
    }

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        val backup = PortablePreferencesBackup(this)
        val clones = PortableCloneLibraryBackup(this)
        try {
            runBlocking(Dispatchers.IO) {
                withTimeout(restoreBudgetMillis) {
                    val preferences = try {
                        backup.restore()
                    } catch (error: Exception) {
                        error.rethrowIfCancellation()
                        logDeferred("Settings restore", error)
                        UserPreferencesProto()
                    }
                    try {
                        clones.restore()
                    } catch (error: Exception) {
                        error.rethrowIfCancellation()
                        logDeferred("Clone library restore", error)
                    }
                    restoreSession(preferences)
                }
            }
        } catch (error: Exception) {
            // Complete before returning: Android may immediately terminate this process.
            // The launcher retries credential/network failures, with no UI in this callback.
            logDeferred("Background sign-in", error)
        } finally {
            backup.discardSnapshot()
            clones.discardSnapshot()
        }
    }

    private fun logDeferred(operation: String, error: Exception) {
        // Never log proofs, tokens, or account data.
        Log.i("RustHubBackup", "$operation deferred: ${error.javaClass.simpleName}")
    }
}
