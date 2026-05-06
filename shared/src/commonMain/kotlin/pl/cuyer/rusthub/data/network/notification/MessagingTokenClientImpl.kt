package pl.cuyer.rusthub.data.network.notification

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import pl.cuyer.rusthub.data.network.notification.model.FcmTokenRequest
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.domain.repository.notification.MessagingTokenRepository
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class MessagingTokenClientImpl(
    private val httpClient: HttpClient
) : MessagingTokenRepository {
    override suspend fun registerToken(token: String): Boolean {
        return runCatching {
            val response = httpClient.post(NetworkConstants.BASE_URL + "fcm/token") {
                setBody(FcmTokenRequest(token))
            }
            val statusCode = response.status.value
            val success = isMessagingTokenRegistrationSuccessful(statusCode)
            if (!success) {
                logRegistrationFailure(statusCode)
            }
            success
        }.getOrElse { throwable ->
            throwable.rethrowIfCancellation()
            Napier.w(
                tag = TAG,
                message = "FCM token registration failed",
                throwable = throwable,
            )
            CrashReporter.recordException(throwable)
            false
        }
    }

    private fun logRegistrationFailure(statusCode: Int) {
        val message = "FCM token registration failed status=$statusCode"
        Napier.w(tag = TAG, message = message)
        CrashReporter.log("[$TAG] registration_failed status=$statusCode")
    }

    private companion object {
        const val TAG = "MessagingToken"
    }
}

internal fun isMessagingTokenRegistrationSuccessful(statusCode: Int): Boolean =
    statusCode in 200..299
