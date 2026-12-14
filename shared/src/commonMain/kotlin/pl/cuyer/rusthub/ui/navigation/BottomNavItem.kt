package pl.cuyer.rusthub.ui.navigation

import dev.icerock.moko.resources.StringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.base_tab
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.farming
import pl.cuyer.rusthub.items
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.raids
import pl.cuyer.rusthub.servers
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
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
     * Farming's slot while the planner is on: Electricity | Farming behind one item. [root] is
     * only the first visit's segment; the bar opens the segment shown last
     * ([BaseSegment.rootKey]).
     */
    @Immutable
    data object Base : BottomNavKey {
        override val root = ElectricityPlans
        override val icon = Icons.Filled.Home
        override val labelResId = SharedRes.strings.base_tab
        override val testTag = TestTags.NAV_BASE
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

private val tabsWithFarming: ImmutableList<BottomNavKey> = listOf(
    BottomNavKey.Servers,
    BottomNavKey.Items,
    BottomNavKey.Monuments,
    BottomNavKey.Raids,
    BottomNavKey.Farming
).toImmutableList()

private val tabsWithBase: ImmutableList<BottomNavKey> = listOf(
    BottomNavKey.Servers,
    BottomNavKey.Items,
    BottomNavKey.Monuments,
    BottomNavKey.Raids,
    BottomNavKey.Base
).toImmutableList()

/** The bar: Base takes Farming's place while `ELECTRICITY_PLANNER_ENABLED` is on. */
fun bottomNavItems(plannerEnabled: Boolean): ImmutableList<BottomNavKey> =
    if (plannerEnabled) tabsWithBase else tabsWithFarming

/**
 * Every root that owns a back stack. Wider than the bar: Settings has no bar
 * item any more but still needs its own stack, otherwise opening it from the
 * gear would push it onto whichever tab the user was on. Both Base segments are
 * here whatever the flag says (plan Ruling 3), so the set of stacks never
 * depends on Remote Config; ElectricityPlans comes last, after the stacks that
 * existed before it.
 */
val topLevelNavKeys: ImmutableList<NavKey> =
    (tabsWithFarming.map { it.root } + BottomNavKey.Settings.root + ElectricityPlans)
        .toImmutableList()

/** The root each Base segment opens. */
fun BaseSegment.rootKey(): NavKey = when (this) {
    BaseSegment.ELECTRICITY -> ElectricityPlans
    BaseSegment.FARMING -> FarmingCalculator
}

/**
 * The bar item to highlight, or null when nothing should be selected. Settings
 * is absent on purpose: it left the bar to make room for Farming, so it lights
 * up no item even though it is still a top-level stack. Both Base segments
 * light Base; with the planner off they light Farming, so a stack restored
 * across a flag change still shows the bar.
 */
internal fun NavKey?.toBottomNavKey(plannerEnabled: Boolean): BottomNavKey? = when (this) {
    ServerList, is ServerDetails -> BottomNavKey.Servers
    ItemList, is ItemDetails -> BottomNavKey.Items
    MonumentList, is MonumentDetails -> BottomNavKey.Monuments
    RaidScheduler, is RaidForm -> BottomNavKey.Raids
    FarmingCalculator, ElectricityPlans, is ElectricityEditor ->
        if (plannerEnabled) BottomNavKey.Base else BottomNavKey.Farming
    else -> null
}
