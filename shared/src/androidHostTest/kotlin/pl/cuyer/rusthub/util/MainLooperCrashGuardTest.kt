package pl.cuyer.rusthub.util

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class MainLooperCrashGuardTest {

    private fun tolerated(throwable: Throwable): Boolean =
        with(MainLooperCrashGuard) { throwable.isTolerated() }

    // The positive CannotDeliverBroadcast case is untestable here on purpose:
    // android.app.RemoteServiceException is hidden API, which is why the guard
    // matches it by name in the first place.

    @Test
    fun glanceTrampolineWithoutTargetIsTolerated() {
        val cause = IllegalArgumentException(
            "List adapter activity trampoline invoked without specifying target intent.",
        )
        val wrapped = RuntimeException(
            "Unable to start activity ComponentInfo{pl.cuyer.rusthub.android/" +
                "androidx.glance.appwidget.action.InvisibleActionTrampolineActivity}: $cause",
            cause,
        )
        assertTrue(tolerated(wrapped))
    }

    @Test
    fun glanceTrampolineWithoutTypeIsTolerated() {
        val wrapped = RuntimeException(
            "Unable to start activity",
            IllegalArgumentException("List adapter activity trampoline invoked without trampoline type"),
        )
        assertTrue(tolerated(wrapped))
    }

    @Test
    fun anythingElseStillRethrows() {
        assertFalse(tolerated(IllegalStateException("boom")))
        assertFalse(tolerated(IllegalArgumentException("some other argument problem")))
        assertFalse(tolerated(RuntimeException("can't deliver broadcast")))
        assertFalse(
            tolerated(
                RuntimeException(
                    "Unable to start activity",
                    IllegalStateException("List adapter activity trampoline invoked without target intent"),
                ),
            ),
        )
    }
}
