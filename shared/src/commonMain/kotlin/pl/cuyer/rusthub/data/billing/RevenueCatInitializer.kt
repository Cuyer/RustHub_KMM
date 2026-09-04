package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesConfiguration
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.SharedBuildConfig

/**
 * Brings RevenueCat up the first time something actually needs it, instead of
 * on the cold-start path.
 *
 * `Purchases.configure` is not cheap: it builds the whole orchestrator graph
 * (backend, device cache, identity, subscriber attributes, offerings,
 * diagnostics, events, offline entitlements, …) and synchronously opens the
 * Play Billing connection. Doing that during `initKoin` put ~2.9k
 * `com.revenuecat` and ~330 `com.android.billingclient` rules into the
 * generated **startup** profile, where every rule competes for space in the
 * primary dex (see `docs/baseline-profiles-runbook.md` §8) — and it delayed
 * `koinReady`, which the splash screen is held on.
 *
 * Nothing between launch and the server list needs entitlements: the account's
 * `subscribed` flag is server-maintained and read from the local auth row, and
 * the RevenueCat stream is only the client-side mirror. So configuration is
 * deferred to the first real use — the paywall, Settings, or any collector of
 * [pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase].
 *
 * With no store key baked in (local builds) this stays inert and every caller
 * sees [ensureConfigured] answer `false`, exactly as before.
 *
 * Deferring loses no lifecycle events. `Purchases.configure` registers its
 * `AppLifecycleHandler` — a `DefaultLifecycleObserver` — on
 * `ProcessLifecycleOwner`, and `LifecycleRegistry.addObserver` walks a newly
 * added observer up to the registry's current state before returning. Adding
 * it while the process is already foregrounded therefore dispatches
 * `ON_START` immediately, so `onAppForegrounded()` (cache refresh, pending
 * transactions, diagnostics) still runs; every later foreground/background
 * transition arrives normally.
 */
class RevenueCatInitializer(
    private val entitlementSync: RevenueCatEntitlementSync,
    private val identitySync: RevenueCatIdentitySync,
    private val apiKey: String = SharedBuildConfig.REVENUECAT_API_KEY,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()

    /**
     * True once [ensureConfigured] has run the SDK bring-up to completion.
     * Set under [mutex] but read off it on the fast path, hence a
     * [MutableStateFlow] rather than a plain field.
     */
    private val configured = MutableStateFlow(false)

    /** False on builds with no store key — the RevenueCat path stays inert. */
    val isEnabled: Boolean get() = apiKey.isNotBlank()

    /**
     * Configures RevenueCat and starts the entitlement/identity streams, once.
     * Returns whether RevenueCat is usable; callers must treat `false` as
     * "no store" rather than as an error.
     *
     * Safe to call from any thread: the SDK posts its own main-thread work
     * (lifecycle registration) to the main looper itself.
     */
    suspend fun ensureConfigured(): Boolean {
        if (!isEnabled) return false
        if (configured.value) return true
        mutex.withLock {
            if (configured.value) return true
            val ok = runCatching {
                // `isConfigured` guards the case where the host app (or a
                // previous process-wide call) already brought the SDK up.
                if (!Purchases.isConfigured) {
                    Purchases.configure(PurchasesConfiguration(apiKey = apiKey))
                    Napier.i { "RevenueCat configured (key ${apiKey.take(5)}…)" }
                }
            }.onFailure { Napier.e(it) { "RevenueCat configure failed" } }.isSuccess
            if (!ok) return false
            // Both start()s touch `Purchases.sharedInstance`, so they can only
            // run after configure succeeded.
            entitlementSync.start()
            identitySync.start()
            configured.update { true }
        }
        return true
    }

    /**
     * Fire-and-forget variant for stream collectors, which must not have their
     * first emission delayed by SDK bring-up. The stream stays cold-value
     * correct: the entitlement mirror pushes real data once it lands.
     */
    fun ensureConfiguredAsync() {
        if (!isEnabled || configured.value) return
        scope.launch { ensureConfigured() }
    }
}
