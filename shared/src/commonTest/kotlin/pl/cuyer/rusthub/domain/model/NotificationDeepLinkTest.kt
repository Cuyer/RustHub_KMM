package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * `fromPathSegments` now has a second caller - `IosDeepLinkBridge`, which
 * reaches it from `NSURLComponents` rather than from Android's `Uri` - so the
 * shapes it accepts are pinned here rather than only exercised through
 * MainActivity.
 */
class NotificationDeepLinkTest {

    @Test
    fun parsesEveryTarget() {
        assertEquals(
            NotificationDeepLink.Server(id = 42L, name = "Rusty Moose"),
            NotificationDeepLink.fromPathSegments(listOf("server", "42"), name = "Rusty Moose")
        )
        assertEquals(
            NotificationDeepLink.Raid("raid-7"),
            NotificationDeepLink.fromPathSegments(listOf("raid", "raid-7"))
        )
        assertEquals(
            NotificationDeepLink.ConsoleServer("console-hash", "Bloodforge"),
            NotificationDeepLink.fromPathSegments(listOf("console-server", "console-hash"), name = "Bloodforge")
        )
        assertEquals(
            NotificationDeepLink.Servers,
            NotificationDeepLink.fromPathSegments(listOf("servers"))
        )
    }

    /**
     * Each of these has to yield null rather than a target, because both hosts
     * treat null as "ours, but names no destination" - the app opens and stays
     * where it is. A wrong non-null here would navigate somebody somewhere they
     * did not ask to go.
     *
     * The empty case is the one the website actually exercises: its "Open
     * RustHub" buttons hand over a bare `rusthub://open`, which decomposes to
     * no segments at all.
     */
    @Test
    fun refusesWhatItCannotResolve() {
        // `rusthub://open` - the website's handoff after it confirms an email
        // or resets a password.
        assertNull(NotificationDeepLink.fromPathSegments(emptyList()))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("server")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("server", "not-a-number")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("raid", "")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("console-server", "")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("nonsense", "1")))
    }
}
