package pl.cuyer.rusthub.util

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason

/**
 * Prefix `AppCheckTokenProvider.android.kt` gives every detail it derives from
 * a `FirebaseException`. The only rate limit spelled that way is the SDK's own
 * "Too many attempts"; Play Integrity's arrives as `integrity:`.
 */
private const val APP_CHECK_SDK_DETAIL_PREFIX = "firebase:"

/**
 * Whether this failure earns a Crashlytics non-fatal.
 *
 * The default is yes — this filters a short list of outcomes that are known to
 * be ordinary, are already visible elsewhere, and whose volume buries the
 * failures that do need triage. Everything filtered here still leaves an
 * `[http_diag]` or `[app_check_diag]` breadcrumb on whatever crash *does* get
 * reported, so nothing is lost from a real investigation.
 *
 * **Applied by `CrashReporter.recordException` itself, on both platforms.** It
 * was originally applied only by [recordIfWorthReporting], which nothing but
 * `catchAndLog` routed through: roughly fifty direct calls to the reporter
 * bypassed it. Production non-fatals pulled on 2026-09-03 contained both of the
 * populations named below - App Check `preparing` and socket timeouts on
 * `/fcm/installation` - filed as defects in spite of this function. A policy
 * the sink does not enforce is not a policy, so the sink now enforces it and
 * callers cannot opt out.
 */
fun Throwable.isWorthReporting(): Boolean {
    return when (this) {
        is AppCheckUnavailableException -> when (reason) {
            // A mint that outlived its budget is the documented normal outcome
            // of a cold Play Integrity attestation, not a device problem: the
            // SDK keeps going and caches what it produces, so the next request
            // usually resolves App Check in ~0 ms. See
            // AppCheckFailureReason.PREPARING, which has said all along that
            // this must never be reported as a crash.
            AppCheckFailureReason.PREPARING -> false
            // The attestation endpoint could not be reached over the network,
            // which nothing in the app decides. The sessions that filed it say
            // so: every 1.8.23 report pulled on 2026-09-12 failed DNS for
            // api.rusthub.me and for Google's ad hosts in the same seconds, on
            // a VPN tunnel or a radio that had just dropped. App Check is
            // merely the first hop on the request path, so it is the one that
            // got named. The `[app_check_diag]` breadcrumb keeps the `io:`
            // detail and the analytics reason keeps the population visible;
            // a network that blocks Google outright is a product fact to read
            // there, not a defect to triage one session at a time.
            AppCheckFailureReason.ATTESTATION_UNREACHABLE -> false
            // "Too many attempts" is the Firebase SDK's own RetryManager
            // refusing to call out, which it does only after a failure this
            // process already saw and classified seconds earlier - a 403
            // verdict, a response it could not parse. Filing it again names
            // the symptom twice and the cause never: 2026-09-25 had three
            // reports in two seconds for one verdict. Play Integrity's own
            // throttle (`integrity:`) is a different population, the app
            // minting too often, and stays.
            AppCheckFailureReason.RATE_LIMITED ->
                !detail.startsWith(APP_CHECK_SDK_DETAIL_PREFIX)
            // Every other reason — a missing Play Store, a misconfigured
            // project, a backend that refused the token — is still reported.
            else -> true
        }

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

/**
 * Record [this] as a non-fatal, unless [isWorthReporting] says not to.
 *
 * Kept for the intent it states at the call site; the check is redundant now
 * that the reporter applies the same filter, and deliberately so - neither
 * layer is load-bearing on its own.
 */
fun Throwable.recordIfWorthReporting() {
    if (isWorthReporting()) CrashReporter.recordException(this)
}
