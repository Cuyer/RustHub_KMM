package pl.cuyer.rusthub.util

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.Runs
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class WorkManagerGuardTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()
    private val manager = mockk<WorkManager>(relaxed = true)

    @Before
    fun start() {
        WorkManagerGuard.resetForTesting()
        mockkObject(WorkManager.Companion)
        mockkObject(CrashReporter)
        every { CrashReporter.recordException(any()) } just Runs
    }

    @After
    fun stop() {
        unmockkObject(WorkManager.Companion)
        unmockkObject(CrashReporter)
        WorkManagerGuard.resetForTesting()
    }

    @Test
    fun healthyWorkManagerPassesThrough() {
        every { WorkManager.getInstance(any()) } returns manager
        assertSame(manager, WorkManagerGuard.getInstance(context))
    }

    @Test
    fun linkageErrorIsReportedOnceAndLaterCallsShortCircuit() {
        every { WorkManager.getInstance(any()) } throws
            NoSuchMethodError("No virtual method forNamespace(Ljava/lang/String;)Landroid/app/job/JobScheduler;")

        assertNull(WorkManagerGuard.getInstance(context))
        assertNull(WorkManagerGuard.getInstance(context))
        RaidReminderScheduler(context).restoreLocal()

        verify(exactly = 1) { CrashReporter.recordException(any()) }
        verify(exactly = 1) { WorkManager.getInstance(any()) }
    }

    @Test
    fun linkageErrorFromExplicitInitializeIsContained() {
        every { WorkManager.getInstance(any()) } throws IllegalStateException("not initialized")
        every { WorkManager.initialize(any(), any<Configuration>()) } throws
            NoSuchMethodError("No virtual method forNamespace(Ljava/lang/String;)Landroid/app/job/JobScheduler;")

        WorkManagerGuard.initialize(context, Configuration.Builder().build())
        WorkManagerGuard.initialize(context, Configuration.Builder().build())

        verify(exactly = 1) { CrashReporter.recordException(any()) }
        verify(exactly = 1) { WorkManager.initialize(any(), any<Configuration>()) }
    }
}
