package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.ktx.awaitLogIn
import com.revenuecat.purchases.kmp.ktx.awaitLogOut
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase

/**
 * Keeps the RevenueCat customer tied to the signed-in RustHub account so the
 * backend webhook sees our id as `app_user_id` instead of an anonymous one.
 * Uses [pl.cuyer.rusthub.domain.model.User.obfuscatedId] — the same stable id
 * Play purchases were already attributed with — falling back to the username.
 *
 * App-lifetime singleton started by [RevenueCatInitializer] once the SDK is
 * configured; the scope deliberately outlives any screen. Talks to
 * `Purchases` directly rather than through [RevenueCatBillingRepository] so
 * the repository can depend on the initializer without a DI cycle.
 *
 * This covers the "SDK configured after the sign-in" case — a returning user
 * whose session was restored at launch and who later opens the paywall. The
 * sign-in *itself* is handled by [SubscriptionTransferCoordinator], which also
 * syncs purchases and re-asks the backend; the two overlap only in the `logIn`
 * call, which is a no-op when the id has not moved.
 */
class RevenueCatIdentitySync(
    private val getUserUseCase: GetUserUseCase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        var loggedIn = false
        getUserUseCase()
            .map { user -> user?.let { it.obfuscatedId ?: it.username } }
            .distinctUntilChanged()
            .onEach { id ->
                runCatching {
                    when {
                        id != null -> {
                            Purchases.sharedInstance.awaitLogIn(newAppUserID = id)
                            loggedIn = true
                        }
                        // Only log out after a real log-in — RevenueCat treats
                        // logOut on an anonymous customer as an error.
                        loggedIn -> {
                            Purchases.sharedInstance.awaitLogOut()
                            loggedIn = false
                        }
                    }
                }.onFailure { Napier.e(it) { "RC identity sync failed" } }
            }
            .launchIn(scope)
    }
}
