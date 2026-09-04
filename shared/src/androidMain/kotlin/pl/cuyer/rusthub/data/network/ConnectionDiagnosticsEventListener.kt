package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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

    /**
     * Everything the callbacks record, as one immutable value. OkHttp delivers
     * them from whichever thread drives the call, and not necessarily the same
     * one throughout, so each callback folds its measurement in with one
     * atomic `update` and [logCall] reads one consistent snapshot.
     */
    private data class Phases(
        val callMark: TimeMark? = null,
        val dnsMark: TimeMark? = null,
        val connectMark: TimeMark? = null,
        val queuedMs: Long = UNSET,
        val dnsMs: Long = UNSET,
        val connectMs: Long = UNSET,
        val ttfbMs: Long = UNSET,
        val connectAttempts: Int = 0,
        val connectFailures: Int = 0,
        val canceled: Boolean = false,
    )

    private val phases = MutableStateFlow(Phases())

    override fun callStart(call: Call) {
        phases.update { it.copy(callMark = TimeSource.Monotonic.markNow()) }
    }

    /**
     * `callStart` fires before the dispatcher queue, so the gap between it and
     * the first real work is the time spent waiting for a slot.
     */
    private fun markWorkStarted() {
        phases.update {
            if (it.queuedMs == UNSET) it.copy(queuedMs = elapsedSince(it.callMark)) else it
        }
    }

    override fun dnsStart(call: Call, domainName: String) {
        markWorkStarted()
        phases.update { it.copy(dnsMark = TimeSource.Monotonic.markNow()) }
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        phases.update { it.copy(dnsMs = elapsedSince(it.dnsMark)) }
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        markWorkStarted()
        phases.update {
            it.copy(
                connectAttempts = it.connectAttempts + 1,
                connectMark = TimeSource.Monotonic.markNow(),
            )
        }
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        phases.update { it.copy(connectMs = accumulate(it.connectMs, it.connectMark)) }
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        // Cumulative across routes: a single failed route says little, three of
        // them adding up to the request timeout is the whole diagnosis.
        phases.update {
            it.copy(
                connectFailures = it.connectFailures + 1,
                connectMs = accumulate(it.connectMs, it.connectMark),
            )
        }
    }

    override fun connectionAcquired(call: Call, connection: Connection) {
        // A pooled connection skips DNS and connect entirely.
        markWorkStarted()
    }

    override fun responseHeadersStart(call: Call) {
        phases.update { it.copy(ttfbMs = elapsedSince(it.callMark)) }
    }

    override fun canceled(call: Call) {
        phases.update { it.copy(canceled = true) }
    }

    override fun callEnd(call: Call) {
        val totalMs = elapsedSince(phases.value.callMark)
        if (totalMs >= SLOW_CALL_THRESHOLD_MS) logCall(call, totalMs, outcome = "slow")
    }

    override fun callFailed(call: Call, ioe: IOException) {
        // `simpleName` survives minification for JDK exceptions but not for
        // library ones, so the message carries the detail — OkHttp's are
        // specific ("failed to connect to … after 10000ms") and host-only.
        val detail = ioe.message?.take(MAX_MESSAGE_CHARS)?.replace('\n', ' ')
        logCall(
            call = call,
            totalMs = elapsedSince(phases.value.callMark),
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
        val message = with(phases.value) {
            "[conn_diag] method=${request.method} path=${request.url.encodedPath} " +
                "$outcome totalMs=$totalMs queuedMs=$queuedMs dnsMs=$dnsMs connectMs=$connectMs " +
                "connectAttempts=$connectAttempts connectFailures=$connectFailures " +
                "ttfbMs=$ttfbMs canceled=$canceled"
        }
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
