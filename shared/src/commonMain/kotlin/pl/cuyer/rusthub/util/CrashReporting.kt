package pl.cuyer.rusthub.util

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason

/**
 * Whether this failure earns a Crashlytics non-fatal.
 *
 * The default is yes — this filters a short list of outcomes that are known to
 * be ordinary, are already visible elsewhere, and whose volume buries the
 * failures that do need triage. Everything filtered here still leaves an
 * `[http_diag]` or `[app_check_diag]` breadcrumb on whatever crash *does* get
 * reported, so nothing is lost from a real investigation.
 */
fun Throwable.isWorthReporting(): Boolean {
    return when (this) {
        // A mint that outlived its budget is the documented normal outcome of a
        // cold Play Integrity attestation, not a device problem: the SDK keeps
        // going and caches what it produces, so the next request usually
        // resolves App Check in ~0 ms. See AppCheckFailureReason.PREPARING,
        // which has said all along that this must never be reported as a crash.
        // Every other reason — a missing Play Store, an unreachable attestation
        // endpoint, a misconfigured project — is still reported.
        is AppCheckUnavailableException -> reason != AppCheckFailureReason.PREPARING

        // Transport timeouts, raw from the engine and after ApiExceptionMapper
        // has folded them into the domain type. A timeout says the network or
        // the backend was slow; it carries no stack worth reading, and both
        // HttpDiagnosticsPlugin and Firebase Performance already record every
        // request outcome with the URL and the elapsed time. Deliberately not
        // extended to IOException at large — an SSL or protocol failure looks
        // like connectivity noise and is not.
        is HttpRequestTimeoutException,
        is ConnectTimeoutException,
        is SocketTimeoutException,
        is TimeoutException -> false

        else -> true
    }
}

/** Record [this] as a non-fatal, unless [isWorthReporting] says not to. */
fun Throwable.recordIfWorthReporting() {
    if (isWorthReporting()) CrashReporter.recordException(this)
}
