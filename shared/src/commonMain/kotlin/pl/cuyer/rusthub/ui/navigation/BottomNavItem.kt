package pl.cuyer.rusthub.ui.navigation

import dev.icerock.moko.resources.StringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.farming
import pl.cuyer.rusthub.items
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.raids
import pl.cuyer.rusthub.servers
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings as SettingsNav

@Immutable
sealed interface BottomNavKey {
    val root: NavKey
    val icon: ImageVector
    val labelResId: StringResource

    /**
     * Stable identifier used by UIAutomator (baseline-profile generators,
     * macrobenchmarks) to switch tabs without relying on the localized
     * content description of the icon.
     */
    val testTag: String

    @Immutable
    data object Servers : BottomNavKey {
        override val root = ServerList
        override val icon = Icons.AutoMirrored.Filled.List
        override val labelResId = SharedRes.strings.servers
        override val testTag = TestTags.NAV_SERVERS
    }

    @Immutable
    data object Items : BottomNavKey {
        override val root = ItemList
        override val icon = Icons.Filled.Inventory
        override val labelResId = SharedRes.strings.items
        override val testTag = TestTags.NAV_ITEMS
    }

    @Immutable
    data object Monuments : BottomNavKey {
        override val root = MonumentList
        override val icon = Icons.Filled.AccountBalance
        override val labelResId = SharedRes.strings.monuments
        override val testTag = TestTags.NAV_MONUMENTS
    }

    @Immutable
    data object Raids : BottomNavKey {
        override val root = RaidScheduler
        override val icon = Icons.Filled.Event
        override val labelResId = SharedRes.strings.raids
        override val testTag = TestTags.NAV_RAIDS
    }

    @Immutable
    data object Farming : BottomNavKey {
        override val root = FarmingCalculator
        override val icon = Icons.Filled.Grass
        override val labelResId = SharedRes.strings.farming
        override val testTag = TestTags.NAV_FARMING
    }

    /**
     * Not a bar item — the bar is capped at five and Farming took the last
     * slot. Kept as a [BottomNavKey] because Settings is still a top-level
     * destination with its own back stack; it is reached from the top-bar gear
     * instead.
     */
    @Immutable
    data object Settings : BottomNavKey {
        override val root = SettingsNav
        override val icon = Icons.Filled.Settings
        override val labelResId = SharedRes.strings.settings
        override val testTag = TestTags.NAV_SETTINGS
    }
}

val bottomNavItems: ImmutableList<BottomNavKey> = listOf(
    BottomNavKey.Servers,
    BottomNavKey.Items,
    BottomNavKey.Monuments,
    BottomNavKey.Raids,
    BottomNavKey.Farming
).toImmutableList()

/**
 * Every root that owns a back stack. Wider than [bottomNavItems]: Settings has
 * no bar item any more but still needs its own stack, otherwise opening it
 * from the gear would push it onto whichever tab the user was on.
 */
val topLevelNavKeys: ImmutableList<NavKey> =
    (bottomNavItems.map { it.root } + BottomNavKey.Settings.root).toImmutableList()
