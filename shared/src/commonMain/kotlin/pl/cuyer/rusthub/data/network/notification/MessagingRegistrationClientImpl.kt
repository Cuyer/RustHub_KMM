package pl.cuyer.rusthub.data.network.notification

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import pl.cuyer.rusthub.data.network.notification.model.FcmInstallationRequest
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class MessagingRegistrationClientImpl(
    private val httpClient: HttpClient
) : MessagingRegistrationRepository {
    override suspend fun registerInstallation(installationId: String): Boolean {
        return runCatching {
            val response = httpClient.post("fcm/installation") {
                setBody(FcmInstallationRequest(installationId))
            }
            val statusCode = response.status.value
            val success = isMessagingRegistrationSuccessful(statusCode)
            if (!success) {
                logRegistrationFailure(statusCode)
            }
            success
        }.getOrElse { throwable ->
            throwable.rethrowIfCancellation()
            Napier.w(
                tag = TAG,
                message = "FCM installation registration failed",
                throwable = throwable,
            )
            CrashReporter.recordException(throwable)
            false
        }
    }

    private fun logRegistrationFailure(statusCode: Int) {
        val message = "FCM installation registration failed status=$statusCode"
        Napier.w(tag = TAG, message = message)
        CrashReporter.log("[$TAG] registration_failed status=$statusCode")
    }

    private companion object {
        const val TAG = "MessagingRegistration"
    }
}

internal fun isMessagingRegistrationSuccessful(statusCode: Int): Boolean =
    statusCode in 200..299
