package pl.cuyer.rusthub.util

import android.app.Activity
import android.app.Application
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Play's fix-it dialog runs in Play's own Activity and reports its result before
 * that Activity has finished and ours has resumed. A sign-in retried at that
 * moment found no Activity in front, and Google sign-in failed right after Play
 * said the device was fixed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ActivityProviderAwaitResumedTest {
    private lateinit var app: Application
    private lateinit var activities: ActivityProvider

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        activities = ActivityProvider(app)
    }

    @Test
    fun awaitResumedActivityReturnsOursOnceItIsBackInFront() = runTest {
        val controller = Robolectric.buildActivity(AwaitResumedTestActivity::class.java).setup()
        controller.pause()
        assertNull(activities.resumedActivity())

        val waiting = async { activities.awaitResumedActivity(timeoutMillis = 3_000L) }
        runCurrent()
        assertFalse(waiting.isCompleted)

        controller.resume()

        assertSame(controller.get(), waiting.await())
    }

    @Test
    fun awaitResumedActivityReturnsAtOnceWhenOursIsAlreadyInFront() = runTest {
        val controller = Robolectric.buildActivity(AwaitResumedTestActivity::class.java).setup()

        assertSame(controller.get(), activities.awaitResumedActivity(timeoutMillis = 3_000L))
    }

    @Test
    fun awaitResumedActivityGivesUpAfterTheTimeout() = runTest {
        Robolectric.buildActivity(AwaitResumedTestActivity::class.java).setup().pause()

        val waiting = async { activities.awaitResumedActivity(timeoutMillis = 3_000L) }
        advanceTimeBy(3_001L)

        assertNull(waiting.await())
    }
}

class AwaitResumedTestActivity : Activity()
