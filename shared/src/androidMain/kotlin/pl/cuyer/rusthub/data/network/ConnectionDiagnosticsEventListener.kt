package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Protocol
import pl.cuyer.rusthub.util.CrashReporter
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val TAG = "conn_diag"

/** Calls faster than this are not worth a breadcrumb slot. See [logCall]. */
private const val SLOW_CALL_THRESHOLD_MS = 3_000L

private const val UNSET = -1L
private const val MAX_MESSAGE_CHARS = 120

/**
 * Records where an OkHttp call actually spent its time.
 *
 * [HttpDiagnosticsPlugin] can only see the HTTP phase as a single number, which
 * is why a production incident where every `/servers` call died at exactly
 * 30 005 ms had to be reconstructed by inference. OkHttp retries across routes
 * internally and swallows the per-route `ConnectTimeoutException`s, so the only
 * exception that ever surfaced was Ktor's request timeout — and a 30 s wall
 * looks identical whether DNS hung, connects were being blackholed, or the
 * server accepted and then went quiet. These callbacks name the phase directly.
 *
 * `queuedMs` is the other half: OkHttp dispatches through a queue capped at
 * `maxRequestsPerHost`, and every RustHub request targets one host, so calls
 * can burn their whole request timeout without ever reaching the network.
 *
 * One instance per call — see the `eventListenerFactory` in [HttpClientFactory].
 */
internal class ConnectionDiagnosticsEventListener : EventListener() {

    // OkHttp delivers these callbacks from whichever thread drives the call,
    // and not necessarily the same one throughout.
    @Volatile private var callMark: TimeMark? = null
    @Volatile private var dnsMark: TimeMark? = null
    @Volatile private var connectMark: TimeMark? = null

    @Volatile private var queuedMs = UNSET
    @Volatile private var dnsMs = UNSET
    @Volatile private var connectMs = UNSET
    @Volatile private var ttfbMs = UNSET
    @Volatile private var connectAttempts = 0
    @Volatile private var connectFailures = 0
    @Volatile private var canceled = false

    override fun callStart(call: Call) {
        callMark = TimeSource.Monotonic.markNow()
    }

    /**
     * `callStart` fires before the dispatcher queue, so the gap between it and
     * the first real work is the time spent waiting for a slot.
     */
    private fun markWorkStarted() {
        if (queuedMs == UNSET) queuedMs = elapsedSince(callMark)
    }

    override fun dnsStart(call: Call, domainName: String) {
        markWorkStarted()
        dnsMark = TimeSource.Monotonic.markNow()
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        dnsMs = elapsedSince(dnsMark)
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        markWorkStarted()
        connectAttempts++
        connectMark = TimeSource.Monotonic.markNow()
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        connectMs = accumulate(connectMs, connectMark)
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        connectFailures++
        // Cumulative across routes: a single failed route says little, three of
        // them adding up to the request timeout is the whole diagnosis.
        connectMs = accumulate(connectMs, connectMark)
    }

    override fun connectionAcquired(call: Call, connection: Connection) {
        // A pooled connection skips DNS and connect entirely.
        markWorkStarted()
    }

    override fun responseHeadersStart(call: Call) {
        ttfbMs = elapsedSince(callMark)
    }

    override fun canceled(call: Call) {
        canceled = true
    }

    override fun callEnd(call: Call) {
        val totalMs = elapsedSince(callMark)
        if (totalMs >= SLOW_CALL_THRESHOLD_MS) logCall(call, totalMs, outcome = "slow")
    }

    override fun callFailed(call: Call, ioe: IOException) {
        // `simpleName` survives minification for JDK exceptions but not for
        // library ones, so the message carries the detail — OkHttp's are
        // specific ("failed to connect to … after 10000ms") and host-only.
        val detail = ioe.message?.take(MAX_MESSAGE_CHARS)?.replace('\n', ' ')
        logCall(
            call = call,
            totalMs = elapsedSince(callMark),
            outcome = "failure=${ioe::class.simpleName} detail=$detail",
        )
    }

    /**
     * Only slow and failed calls are logged. `CrashReporter.log` writes into a
     * bounded breadcrumb buffer, so a line per call would evict exactly the
     * history an incident needs.
     */
    private fun logCall(call: Call, totalMs: Long, outcome: String) {
        val request = call.request()
        val message = "[conn_diag] method=${request.method} path=${request.url.encodedPath} " +
            "$outcome totalMs=$totalMs queuedMs=$queuedMs dnsMs=$dnsMs connectMs=$connectMs " +
            "connectAttempts=$connectAttempts connectFailures=$connectFailures " +
            "ttfbMs=$ttfbMs canceled=$canceled"
        Napier.w(tag = TAG, message = message)
        CrashReporter.log(message)
    }

    private fun elapsedSince(mark: TimeMark?): Long =
        mark?.elapsedNow()?.inWholeMilliseconds ?: UNSET

    private fun accumulate(current: Long, mark: TimeMark?): Long {
        val elapsed = elapsedSince(mark)
        if (elapsed == UNSET) return current
        return if (current == UNSET) elapsed else current + elapsed
    }
}
