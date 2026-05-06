package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import pl.cuyer.rusthub.domain.model.User

object AuthLogoutLogger {
    private const val TAG = "RustHubLogout"

    fun debug(event: String, details: String = "") {
        val message = format(event, details)
        Napier.d(tag = TAG, message = message)
        CrashReporter.log("[$TAG] $message")
    }

    fun warn(event: String, details: String = "", throwable: Throwable? = null) {
        val message = format(event, details)
        Napier.w(tag = TAG, message = message, throwable = throwable)
        CrashReporter.log("[$TAG] WARN $message")
    }

    fun userSnapshot(user: User?): String {
        if (user == null) return "user=null"
        return "user=present provider=${user.provider} " +
            "emailConfirmed=${user.emailConfirmed} subscribed=${user.subscribed} " +
            "hasRefresh=${!user.refreshToken.isNullOrBlank()} " +
            "hasAccess=${user.accessToken.isNotBlank()}"
    }

    fun throwableSummary(throwable: Throwable): String {
        return "throwable=${throwable::class.simpleName} message=${throwable.message}"
    }

    private fun format(event: String, details: String): String {
        return if (details.isBlank()) event else "$event | $details"
    }
}
