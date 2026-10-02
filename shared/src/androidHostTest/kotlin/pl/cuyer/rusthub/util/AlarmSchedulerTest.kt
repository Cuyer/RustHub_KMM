@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.cuyer.rusthub.util

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import pl.cuyer.rusthub.domain.model.Raid
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AlarmSchedulerTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val alarms get() = shadowOf(manager).scheduledAlarms
    private val scheduler get() = AlarmScheduler(context)
    private val future = Clock.System.now() + 2.hours
    private val raid get() = Raid("raid-id", "Same name", future.toLocalDateTime(
        TimeZone.currentSystemDefault()), persistentListOf(), null, true)

    @Before fun reset() { ShadowAlarmManager.setCanScheduleExactAlarms(true) }

    @Test fun permittedAlarmIsExactAndWorksWhileIdle() {
        scheduler.schedule(raid)
        val alarm = alarms.single()
        assertEquals(future.toEpochMilliseconds(), alarm.triggerAtTime)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
    }

    @Test fun restoredDeviceWithoutExactAccessStillArmsAnInexactReminder() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.schedule(raid)
        assertEquals(ShadowAlarmManager.WINDOW_HEURISTIC, alarms.single().windowLengthMs)
        assertTrue(alarms.single().isAllowWhileIdle)
    }

    @Test fun grantingExactAccessUpgradesOneExistingAlarmWithoutDuplicates() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.schedule(raid)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scheduler.schedule(raid)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarms.single().windowLengthMs)
    }

    @Test fun repeatedRecoveryAndEditingReplaceTheSameRaidAlarm() {
        repeat(3) { scheduler.schedule(raid) }
        scheduler.schedule(raid.copy(name = "Renamed", dateTime =
            (future + 1.hours).toLocalDateTime(TimeZone.currentSystemDefault())))
        assertEquals((future + 1.hours).toEpochMilliseconds(), alarms.single().triggerAtTime)
        assertEquals("Renamed", shadowOf(alarms.single().operation).savedIntent
            .getStringExtra(RaidAlarmReceiver.EXTRA_NAME))
    }

    @Test fun identicalNamesStillProduceSeparateAlarmIdentities() {
        scheduler.schedule(raid)
        scheduler.schedule(raid.copy(id = "second-id"))
        assertEquals(2, alarms.size)
        scheduler.cancel(raid.copy(name = "Changed name"))
        assertEquals("second-id", shadowOf(alarms.single().operation).savedIntent
            .getStringExtra(RaidAlarmReceiver.EXTRA_RAID_ID))
    }

    @Test fun editingToThePastCancelsThePreviouslyArmedAlarm() {
        scheduler.schedule(raid)
        scheduler.schedule(raid.copy(dateTime = (Clock.System.now() - 1.hours)
            .toLocalDateTime(TimeZone.currentSystemDefault())))
        assertTrue(alarms.isEmpty())
    }

    @Test fun disablingReminderCancelsItWithoutSchedulingAnother() {
        scheduler.schedule(raid)
        scheduler.schedule(raid.copy(raidStartReminderEnabled = false))
        assertTrue(alarms.isEmpty())
    }

    @Test fun cancellationIsIdempotent() {
        scheduler.cancel(raid)
        scheduler.schedule(raid)
        repeat(2) { scheduler.cancel(raid) }
        assertTrue(alarms.isEmpty())
    }
    @Test fun permissionRaceFallsBackInsteadOfLosingTheReminder() {
        val platform = mockk<AlarmManager>(relaxed = true)
        every { platform.canScheduleExactAlarms() } returns true
        every { platform.setExactAndAllowWhileIdle(any(), any(), any()) } throws
            SecurityException("Access revoked")
        val wrapped = object : ContextWrapper(context) {
            override fun getSystemService(name: String): Any? =
                if (name == Context.ALARM_SERVICE) platform else super.getSystemService(name)
        }
        AlarmScheduler(wrapped).schedule(raid)
        verify(exactly = 1) { platform.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, future.toEpochMilliseconds(), any()) }
    }

    @Test @Config(sdk = [30])
    fun androidElevenDoesNotRequireTheNewExactAlarmPermission() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.schedule(raid)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarms.single().windowLengthMs)
    }

}
