package pl.cuyer.rusthub.data.billing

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
 * App-lifetime singleton started by the Koin factory that selects the
 * RevenueCat repository; the scope deliberately outlives any screen.
 */
class RevenueCatIdentitySync(
    private val repository: RevenueCatBillingRepository,
    private val getUserUseCase: GetUserUseCase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        getUserUseCase()
            .map { user -> user?.let { it.obfuscatedId ?: it.username } }
            .distinctUntilChanged()
            .onEach { id ->
                runCatching {
                    if (id != null) repository.logIn(id) else repository.logOut()
                }.onFailure { Napier.e(it) { "RC identity sync failed" } }
            }
            .launchIn(scope)
    }
}
