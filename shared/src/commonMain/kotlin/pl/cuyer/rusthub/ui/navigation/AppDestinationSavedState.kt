package pl.cuyer.rusthub.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import pl.cuyer.rusthub.presentation.navigation.About
import pl.cuyer.rusthub.presentation.navigation.ChangePassword
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.DeleteAccount
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.RaidDetail
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ResetPassword
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount

/**
 * Back-stack save/restore needs every AppDestination registered for NavKey
 * polymorphism — reflection-free platforms (iOS) throw at startup otherwise,
 * and Android throws in onSaveInstanceState as soon as one is on a stack.
 * All 25 carry @SerialName, so wire format is stable; AppDestinationSavedStateTest
 * fails when a destination is declared but not registered here.
 */
val appDestinationSavedStateConfiguration: SavedStateConfiguration =
    SavedStateConfiguration {
        serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
                subclass(Onboarding::class)
                subclass(Credentials::class)
                subclass(ServerList::class)
                subclass(Settings::class)
                subclass(ChangePassword::class)
                subclass(DeleteAccount::class)
                subclass(UpgradeAccount::class)
                subclass(ConfirmEmail::class)
                subclass(ServerDetails::class)
                subclass(ConsoleServerDetails::class)
                subclass(ItemList::class)
                subclass(ItemDetails::class)
                subclass(MonumentList::class)
                subclass(MonumentDetails::class)
                subclass(RaidScheduler::class)
                subclass(RaidForm::class)
                subclass(RaidDetail::class)
                subclass(FarmingCalculator::class)
                subclass(ElectricityPlans::class)
                subclass(ElectricityEditor::class)
                subclass(PrivacyPolicy::class)
                subclass(ResetPassword::class)
                subclass(Terms::class)
                subclass(About::class)
                subclass(Subscription::class)
            }
        }
    }
