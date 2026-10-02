package pl.cuyer.rusthub.data.local.backup

import android.content.Context
import android.util.AtomicFile
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.presentation.di.UserPreferencesSerializer
import java.io.File

/** A small, explicit allow-list. New preference fields do not automatically become portable. */
class PortablePreferencesBackup(context: Context) {
    private val current = File(context.filesDir, "datastore/user_preferences.pb")
    private val snapshot = File(context.filesDir, SNAPSHOT_PATH)
    private val serializer = UserPreferencesSerializer()

    suspend fun prepare() {
        discardSnapshot()
        val preferences = read(current) ?: return
        write(snapshot, preferences.portable())
    }

    suspend fun restore(): UserPreferencesProto {
        val preferences = read(snapshot)?.portable()
        if (preferences != null) write(current, preferences)
        return preferences ?: read(current) ?: serializer.defaultValue
    }

    fun discardSnapshot() = AtomicFile(snapshot).delete()

    private suspend fun read(file: File): UserPreferencesProto? {
        if (!file.isFile) return null
        require(file.length() <= MAX_BYTES) { "Preference snapshot is too large" }
        return AtomicFile(file).openRead().use { serializer.readFrom(it) }
    }

    private suspend fun write(file: File, preferences: UserPreferencesProto) {
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            serializer.writeTo(preferences, output)
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }

    private fun UserPreferencesProto.portable() = UserPreferencesProto(
        themeConfig = themeConfig,
        useDynamicColor = useDynamicColor,
        useSystemColors = useSystemColors,
        forceWipeReminders = forceWipeReminders,
        reviewPositiveInteractionCount = reviewPositiveInteractionCount,
        reviewLastPromptEpochMillis = reviewLastPromptEpochMillis,
        reviewOptedOut = reviewOptedOut,
    )

    companion object {
        const val SNAPSHOT_PATH = "backup/user_preferences.pb"
        private const val MAX_BYTES = 64 * 1024
    }
}
