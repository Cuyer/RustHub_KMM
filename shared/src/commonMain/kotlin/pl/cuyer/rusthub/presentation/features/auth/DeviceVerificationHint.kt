package pl.cuyer.rusthub.presentation.features.auth

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How long a sign-in call runs before the screen says it is verifying the device. The
 * sign-in routes wait up to a minute for a Play Integrity token (`TOKEN_BUDGET_MILLIS`);
 * a bare spinner for that long reads as a hang, while a quick sign-in should never
 * flash the message.
 */
const val DEVICE_VERIFICATION_HINT_AFTER_MILLIS = 3_000L

/**
 * Runs [block], a sign-in call on an attested route. If it is still running after
 * [afterMillis], [onChange] is told `true`; when it ends, however it ends, [onChange] is
 * told `false`.
 */
suspend fun <T> withDeviceVerificationHint(
    onChange: (Boolean) -> Unit,
    afterMillis: Long = DEVICE_VERIFICATION_HINT_AFTER_MILLIS,
    block: suspend () -> T,
): T = coroutineScope {
    val hint = launch {
        delay(afterMillis)
        onChange(true)
    }
    try {
        block()
    } finally {
        hint.cancel()
        onChange(false)
    }
}
