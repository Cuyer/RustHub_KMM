package pl.cuyer.rusthub.presentation.di

import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatformTools
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailViewModel
import pl.cuyer.rusthub.presentation.features.auth.credentials.CredentialsViewModel
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ChangePasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.upgrade.UpgradeViewModel
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsViewModel
import pl.cuyer.rusthub.presentation.features.item.ItemViewModel
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsViewModel
import pl.cuyer.rusthub.presentation.features.monument.MonumentViewModel
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidFormViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerViewModel
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsViewModel
import pl.cuyer.rusthub.presentation.features.server.ServerViewModel
import pl.cuyer.rusthub.presentation.features.settings.SettingsViewModel
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionViewModel
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

/**
 * Bridge between Swift `KoinDI` (in `iosApp/iosApp/Shared/KoinDI.swift`) and
 * the shared Koin graph.
 *
 * Each typed factory mirrors a registration in
 * `KoinInitializer.ios.kt#platformModule`. Add a new factory here whenever you
 * add a new VM registration in iOS Koin (Server / Raid blocks do this when
 * they register their VMs).
 *
 * The companion `koin` property is exposed so future blocks can do ad-hoc
 * lookups; prefer the typed factories below for anything that surfaces in
 * Swift.
 */
object KoinHelper {

    val koin: Koin
        get() = KoinPlatformTools.defaultContext().get()

    // --- No-arg factories -------------------------------------------------

    fun startup(): StartupViewModel = koin.get()

    fun onboarding(): OnboardingViewModel = koin.get()

    fun settings(): SettingsViewModel = koin.get()

    fun item(): ItemViewModel = koin.get()

    fun monument(): MonumentViewModel = koin.get()

    fun confirmEmail(): ConfirmEmailViewModel = koin.get()

    fun changePassword(): ChangePasswordViewModel = koin.get()

    fun deleteAccount(): DeleteAccountViewModel = koin.get()

    fun upgrade(): UpgradeViewModel = koin.get()

    // --- Parameterised factories -----------------------------------------

    fun credentials(
        email: String,
        exists: Boolean,
        provider: AuthProvider?
    ): CredentialsViewModel = koin.get { parametersOf(email, exists, provider) }

    fun resetPassword(email: String): ResetPasswordViewModel =
        koin.get { parametersOf(email) }

    fun itemDetails(id: Long, name: String?): ItemDetailsViewModel =
        koin.get { parametersOf(id, name) }

    fun monumentDetails(slug: String): MonumentDetailsViewModel =
        koin.get { parametersOf(slug) }

    // The factory destructures (plan, source); this helper has no source to pass.
    fun subscription(plan: SubscriptionPlan?): SubscriptionViewModel =
        koin.get { parametersOf(plan, null) }

    fun adPlacement(placement: AdPlacement): AdPlacementViewModel =
        koin.get { parametersOf(placement) }

    // --- Block 03: Server -------------------------------------------------

    fun server(): ServerViewModel = koin.get()

    fun serverDetails(id: Long, name: String): ServerDetailsViewModel =
        koin.get { parametersOf(id, name) }

    // --- Block 06: Raid ---------------------------------------------------

    fun raidScheduler(): RaidSchedulerViewModel = koin.get()

    fun raidForm(raid: Raid?): RaidFormViewModel =
        koin.get { parametersOf(raid) }

    fun raidDetail(raid: Raid): RaidDetailViewModel =
        koin.get { parametersOf(raid) }
}
