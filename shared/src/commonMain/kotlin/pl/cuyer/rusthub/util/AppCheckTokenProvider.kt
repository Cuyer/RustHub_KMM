package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.AppCheckTokenResult

/**
 * Provides Firebase App Check tokens.
 *
 * Returns [AppCheckTokenResult] rather than a nullable token so a failure
 * arrives with the reason attached. The provider deliberately does not surface
 * anything to the user itself: it runs on every outgoing request, including
 * background sync, and the caller is the only one that knows whether a person
 * is waiting on this request.
 */
expect class AppCheckTokenProvider() {

    /**
     * Mint (or return a cached) App Check token, spending at most [budgetMs].
     *
     * [budgetMs] is a **total** ceiling across every attempt and every backoff
     * this call makes, not a per-attempt one. It used to be neither: the caller
     * wrapped the whole provider in its own timeout while the provider ran its
     * own three-attempt retry loop with fixed 1 s and 2 s backoffs inside it, so
     * the two budgets fought and the retry loop could never finish. Play
     * Integrity's middle leg alone measured 7.3 s on a Galaxy A53 against an
     * 8 s outer budget, which means the second attempt was never once reached
     * for the transient-network case the loop was written for — it only ever
     * spent budget sleeping. Attempts are now subordinate to the budget: one is
     * started only when what remains can actually pay for it.
     *
     * Returns [AppCheckTokenResult.InFlight] — not a failure — when [budgetMs]
     * runs out with the mint still running.
     *
     * [forceRefresh] discards whatever the SDK has cached and mints anew. Only
     * for a token the backend has just rejected: a forced mint is the full
     * attestation chain and Play throttles it per device, so the request-time
     * fetch never forces and the resend path rate limits it.
     */
    suspend fun currentToken(budgetMs: Long, forceRefresh: Boolean = false): AppCheckTokenResult

    /**
     * Start a token mint that nobody waits on.
     *
     * App Check's own refresher does not run in this app unless it is armed
     * (see the platform hosts), and even when armed it is foreground-only. Warm
     * covers what it cannot: a cold process pays the mint off the critical path
     * so the first real request finds a cached token instead of paying for one
     * in front of the user.
     *
     * Deliberately not `suspend`. Anything that awaits this has misunderstood
     * it — the whole point is that the cost is paid by nobody.
     */
    fun warm()
}
