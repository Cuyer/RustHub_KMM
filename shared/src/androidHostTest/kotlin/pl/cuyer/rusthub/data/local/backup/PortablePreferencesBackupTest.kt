package pl.cuyer.rusthub.data.local.backup

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.ThemeProto
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.presentation.di.UserPreferencesSerializer
import java.io.File
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class PortablePreferencesBackupTest {
    private lateinit var app: Application
    private val serializer = UserPreferencesSerializer()
    private val original get() = File(app.filesDir, "datastore/user_preferences.pb")
    private val snapshot get() = File(app.filesDir, PortablePreferencesBackup.SNAPSHOT_PATH)

    @Before
    fun setup() {
        app = RuntimeEnvironment.getApplication()
    }

    @Test
    fun roundTripPreservesChoicesButResetsDevicePromptsAndServerLimits() = runBlocking<Unit> {
        val preferences = UserPreferencesProto(
            themeConfig = ThemeProto.THEME_DARK,
            useDynamicColor = true,
            useSystemColors = false,
            forceWipeReminders = false,
            reviewPositiveInteractionCount = 8,
            reviewLastPromptEpochMillis = 123456,
            reviewOptedOut = true,
            wipeAlertPromptShown = true,
            widgetPinOffered = true,
            freeFavouritesLimit = 99,
            freeSubscriptionsLimit = 98,
            freeRaidsLimit = 97,
        )
        write(preferences)
        val backup = PortablePreferencesBackup(app)
        backup.prepare()
        // Preparing a backup must not mutate the source device's settings.
        assertEquals(preferences, original.inputStream().use { serializer.readFrom(it) })
        original.delete()
        val restored = backup.restore()
        assertEquals(preferences.copy(wipeAlertPromptShown = false, widgetPinOffered = false,
            freeFavouritesLimit = 0, freeSubscriptionsLimit = 0, freeRaidsLimit = 0), restored)
        assertEquals(restored, original.inputStream().use { serializer.readFrom(it) })
        assertEquals(restored, backup.restore()) // repeated callback is idempotent
        backup.discardSnapshot()
        assertFalse(snapshot.exists())
        assertTrue(original.exists())
    }

    @Test
    fun unknownFutureFieldsAreNotAutomaticallyBackedUp() = runBlocking<Unit> {
        write(UserPreferencesProto(themeConfig = ThemeProto.THEME_LIGHT))
        // Proto field 100, wire type 2: simulate a newly added device-local string. The number
        // sits far above the declared fields so a real new field never collides with it; its
        // tag, 100 shl 3 or 2 = 802, is the varint 0xA2 0x06.
        val secret = "future-device-secret"
        original.appendBytes(byteArrayOf(0xA2.toByte(), 0x06, secret.length.toByte()) + secret.toByteArray())
        PortablePreferencesBackup(app).prepare()
        assertFalse(snapshot.readBytes().toString(Charsets.ISO_8859_1).contains(secret))
        assertEquals(ThemeProto.THEME_LIGHT,
            snapshot.inputStream().use { serializer.readFrom(it) }.themeConfig)
    }

    @Test
    fun missingSourceDeletesStaleSnapshotAndLeavesFreshDefaults() = runBlocking<Unit> {
        snapshot.parentFile!!.mkdirs()
        snapshot.writeText("stale")
        val backup = PortablePreferencesBackup(app)
        backup.prepare()
        assertFalse(snapshot.exists())
        assertEquals(UserPreferencesProto(), backup.restore())
        assertFalse(original.exists())
    }

    @Test
    fun corruptSourceCannotLeaveAnOldSnapshotInTheNextBackup() = runBlocking<Unit> {
        write(UserPreferencesProto(reviewOptedOut = true))
        val backup = PortablePreferencesBackup(app)
        backup.prepare()
        original.writeBytes(byteArrayOf(0))
        assertFails { backup.prepare() }
        assertFalse(snapshot.exists())
    }

    private suspend fun write(preferences: UserPreferencesProto) {
        original.parentFile!!.mkdirs()
        original.outputStream().use { serializer.writeTo(preferences, it) }
    }
}
