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
            NotificationDeepLink.Servers,
            NotificationDeepLink.fromPathSegments(listOf("servers"))
        )
    }

    /**
     * Each of these has to yield null rather than a target, because the bridge
     * treats null as "ours, but names no destination" - the app opens and stays
     * where it is. A wrong non-null here would navigate somebody somewhere they
     * did not ask to go.
     */
    @Test
    fun refusesWhatItCannotResolve() {
        assertNull(NotificationDeepLink.fromPathSegments(emptyList()))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("server")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("server", "not-a-number")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("raid", "")))
        assertNull(NotificationDeepLink.fromPathSegments(listOf("nonsense", "1")))
    }
}
