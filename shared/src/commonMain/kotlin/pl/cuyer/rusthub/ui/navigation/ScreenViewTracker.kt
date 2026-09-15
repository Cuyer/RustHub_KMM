package pl.cuyer.rusthub.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey

/**
 * The destination last reported as a `screen_view`, so a destination is reported once per visit
 * rather than once per composition of [NavigationRoot].
 *
 * The root is composed again, with a fresh [NavigationState], after every Activity recreation on
 * Android (rotation, dark mode, the in-app language switch) and after every language switch on
 * iOS, where `RustHubRoot` keys it on the language. The tracker's `snapshotFlow` starts over each
 * time and reads the destination the user is already on, which reported it again: a cold start
 * and two rotations on the server list logged three `screen_view`s.
 *
 * A ViewModel of the host - the Activity, or the iOS root view controller - because that is the
 * lifetime wanted: it outlives recreation and the language key, but not the process, so a restore
 * after process death is reported like any other return visit. Keys are compared by equality,
 * not by screen name: `ServerDetails(1)` then `ServerDetails(2)`, or A, B and A again, are all
 * separate visits.
 */
internal class ScreenViewTracker : ViewModel() {
    private var lastReportedKey: NavKey? = null

    /** Whether [key] is a new destination; if it is, it becomes the last one reported. */
    fun shouldReport(key: NavKey): Boolean {
        if (key == lastReportedKey) return false
        lastReportedKey = key
        return true
    }
}
