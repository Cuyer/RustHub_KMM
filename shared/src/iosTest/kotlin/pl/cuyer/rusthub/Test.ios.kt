package pl.cuyer.rusthub

import kotlin.test.Test
import kotlin.test.assertTrue

class IosPlatformTest {

    @Test
    fun platformIdentifiesIos() {
        assertTrue(getPlatform().name.contains("iOS"), "Check iOS is mentioned")
    }
}
