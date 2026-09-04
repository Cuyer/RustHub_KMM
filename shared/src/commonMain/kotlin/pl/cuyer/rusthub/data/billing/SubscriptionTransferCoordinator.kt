package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.ktx.awaitLogIn
import com.revenuecat.purchases.kmp.ktx.awaitSyncPurchases
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase

private const val TAG = "SubscriptionTransfer"

/**
 * The account a purchase belongs to, as RevenueCat needs to see it.
 *
 * [id] is the stable identifier Play purchases were already attributed with
 * ([pl.cuyer.rusthub.domain.model.User.obfuscatedId]), falling back to the
 * username. [provider] rides along because an anonymous → credentialed upgrade
 * can keep the same [id] while still being a genuine auth transition worth
 * re-asking the backend about.
 */
internal data class AuthIdentity(
    val id: String,
    val provider: AuthProvider,
)

/**
 * Whether moving from [previous] to [current] is a sign-in worth transferring
 * purchases for.
 *
 * [seen] is false until the first emission has been observed. That first
 * emission is a cold start restoring a session that already existed, not
 * somebody signing in — and treating it as one would drag `Purchases.configure`
 * onto the launch path of every returning user, which is precisely the cost
 * [RevenueCatInitializer] exists to avoid. A sign-out (`current == null`) is
 * not a transfer either; the identity stream handles the log-out.
 */
internal fun isSignInTransition(
    seen: Boolean,
    previous: AuthIdentity?,
    current: AuthIdentity?,
): Boolean = current != null && seen && previous != current

/**
 * Makes a subscription follow its owner across a sign-in, without the user
 * having to find the paywall for it to happen.
 *
 * Before this existed, RevenueCat was only ever brought up as a side effect of
 * a screen reading entitlements, so the identity binding that tells the
 * backend webhook *which account* a purchase belongs to happened whenever the
 * user next opened Settings or the paywall — if ever. Someone who bought PRO,
 * reinstalled, and signed back in was simply not PRO until they went looking.
 *
 * On an auth transition this runs, in order:
 *  1. `logIn` — binds the RevenueCat customer to our account id, transferring
 *     any purchase made while the customer was anonymous;
 *  2. `syncPurchases` — pushes the store's receipts to RevenueCat, whose
 *     webhook is what actually grants on the server;
 *  3. a `/me` refresh — pulls the server's verdict back down onto the local
 *     user row, which is the single source of truth every gate reads.
 *
 * Started once, from the one cold-start coordinator both hosts create
 * ([pl.cuyer.rusthub.presentation.features.startup.StartupViewModel]), rather
 * than pasted into the ten login/upgrade use cases: the account row changing
 * *is* the auth transition, whichever use case wrote it.
 */
class SubscriptionTransferCoordinator(
    private val getUserUseCase: GetUserUseCase,
    private val getProStatusUseCase: GetProStatusUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val initializer: RevenueCatInitializer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val started = MutableStateFlow(false)

    /**
     * Idempotent: the Android host recreates its startup view model on every
     * configuration change, and a second collector would re-run the transfer
     * for an identity that has not moved. The compare-and-set makes that hold
     * for two concurrent callers too, which a plain check-then-set would not.
     */
    fun start() {
        if (!started.compareAndSet(expect = false, update = true)) return
        var seen = false
        var previous: AuthIdentity? = null
        getUserUseCase()
            .map { user ->
                user?.let { AuthIdentity(it.obfuscatedId ?: it.username, it.provider) }
            }
            .distinctUntilChanged()
            .onEach { identity ->
                val isTransition = isSignInTransition(seen, previous, identity)
                seen = true
                previous = identity
                if (isTransition && identity != null) transfer(identity.id)
            }
            .launchIn(scope)
    }

    private suspend fun transfer(id: String) {
        // No store key (local builds) means the whole RevenueCat path is inert;
        // there is nothing to transfer and nothing to wait for.
        if (!initializer.ensureConfigured()) return
        // `awaitLogIn` with an id the SDK already holds is a no-op, so this
        // stays correct when RevenueCatIdentitySync — which binds identity for
        // the "SDK configured later" path — has already run for this account.
        runCatching { Purchases.sharedInstance.awaitLogIn(newAppUserID = id) }
            .onFailure { Napier.e(it) { "RC logIn failed for $id" } }
        runCatching { Purchases.sharedInstance.awaitSyncPurchases() }
            .onFailure { Napier.w(it) { "RC syncPurchases failed" } }
        // The webhook grants server-side a moment after the sync, so re-ask
        // until the server agrees rather than once and never again. Bounded:
        // a genuinely free account must not poll forever.
        repeat(REFRESH_ATTEMPTS) {
            runCatching { refreshUserUseCase().first() }
                .onFailure { Napier.w(it) { "User refresh after transfer failed" } }
            // PRO: done. UNKNOWN: the account row is gone (signed out
            // mid-transfer), so there is nothing left to wait for either.
            if (getProStatusUseCase().first().grantsProFeatures) return
            delay(REFRESH_BACKOFF_MS)
        }
        Napier.d(tag = TAG) { "Transfer for $id finished without a grant" }
    }
}

/**
 * Three tries over ~2s. Enough for the usual webhook latency, short enough
 * that a free account is not kept polling; every later change arrives through
 * the ordinary `/me` refresh and the entitlement mirror anyway.
 */
private const val REFRESH_ATTEMPTS = 3
private const val REFRESH_BACKOFF_MS = 700L
