package pl.cuyer.rusthub.presentation.features.auth

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeviceVerificationHintTest {

    @Test
    fun aQuickSignInNeverShowsTheHint() = runBlocking {
        val changes = mutableListOf<Boolean>()
        val result = withDeviceVerificationHint(onChange = { changes += it }, afterMillis = 200) {
            delay(10)
            "done"
        }
        assertEquals("done", result)
        assertEquals(listOf(false), changes)
    }

    @Test
    fun aSlowSignInShowsTheHintUntilItEnds() = runBlocking {
        val changes = mutableListOf<Boolean>()
        withDeviceVerificationHint(onChange = { changes += it }, afterMillis = 20) {
            delay(200)
        }
        assertEquals(listOf(true, false), changes)
    }

    @Test
    fun theHintIsClearedWhenTheCallFails() = runBlocking {
        val changes = mutableListOf<Boolean>()
        assertFailsWith<IllegalStateException> {
            withDeviceVerificationHint(onChange = { changes += it }, afterMillis = 20) {
                delay(100)
                error("boom")
            }
        }
        assertEquals(listOf(true, false), changes)
    }
}
