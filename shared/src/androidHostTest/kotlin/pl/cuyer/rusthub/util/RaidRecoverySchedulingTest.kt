package pl.cuyer.rusthub.util

import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import io.mockk.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import pl.cuyer.rusthub.work.RaidAlarmRestoreWorker
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class RaidRecoverySchedulingTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()
    private val manager = mockk<WorkManager>(relaxed = true)
    private val requests = mutableListOf<OneTimeWorkRequest>()

    @Before fun start() {
        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns manager
        every { manager.enqueueUniqueWork(any<String>(), any<ExistingWorkPolicy>(),
            capture(requests)) } returns mockk(relaxed = true)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }
    @After fun stop() { unmockkObject(WorkManager.Companion) }

    @Test fun everySupportedSystemRecoveryEventQueuesLocalAndNetworkWorkSeparately() {
        BootCompletedReceiver.RECOVERY_ACTIONS.forEach { action ->
            requests.clear()
            BootCompletedReceiver().onReceive(context, Intent(action))
            assertEquals(2, requests.size)
            assertEquals(NetworkType.NOT_REQUIRED, requests[0].workSpec.constraints
                .requiredNetworkType)
            assertFalse(requests[0].workSpec.input.getBoolean(
                RaidAlarmRestoreWorker.REFRESH_REMOTE, false))
            assertEquals(NetworkType.CONNECTED, requests[1].workSpec.constraints
                .requiredNetworkType)
            assertTrue(requests[1].workSpec.input.getBoolean(
                RaidAlarmRestoreWorker.REFRESH_REMOTE, false))
        }
    }

    @Test fun revokedAccessAndUnrelatedBroadcastCannotStartRecovery() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        BootCompletedReceiver().onReceive(context,
            Intent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED))
        BootCompletedReceiver().onReceive(context, Intent("unrelated"))
        assertTrue(requests.isEmpty())
    }

    @Test fun bootWithoutExactPermissionStillQueuesRecovery() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        BootCompletedReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(2, requests.size)
    }

    @Test fun foregroundRefreshKeepsAnExistingRetryAndLocalRecoveryReplacesStaleRuns() {
        val scheduler = RaidReminderScheduler(context)
        scheduler.refresh()
        scheduler.restoreLocal()
        verify { manager.enqueueUniqueWork(RaidReminderScheduler.SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP, any<OneTimeWorkRequest>()) }
        verify { manager.enqueueUniqueWork(RaidReminderScheduler.LOCAL_WORK_NAME,
            ExistingWorkPolicy.REPLACE, any<OneTimeWorkRequest>()) }
    }
}
