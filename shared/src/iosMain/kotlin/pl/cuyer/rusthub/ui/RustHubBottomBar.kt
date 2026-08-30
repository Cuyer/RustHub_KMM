package pl.cuyer.rusthub.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings

/**
 * iOS bottom bar. Android ships Servers/Items/Monuments/Raids/Farming with
 * Settings behind the top-bar gear; here Raids and Farming are absent until
 * their screens are ported, and Settings takes a slot because no top bar
 * exists yet. Converges on Android's set as ports land.
 */
internal enum class IosTab(
    val root: NavKey,
    val icon: ImageVector,
    val label: StringResource,
) {
    Servers(ServerList, Icons.AutoMirrored.Filled.List, SharedRes.strings.servers),
    Items(ItemList, Icons.Filled.Inventory, SharedRes.strings.items),
    Monuments(MonumentList, Icons.Filled.AccountBalance, SharedRes.strings.monuments),
    SettingsTab(Settings, Icons.Filled.Settings, SharedRes.strings.settings),
}

internal fun NavKey?.toIosTab(): IosTab? = when (this) {
    ServerList, is ServerDetails -> IosTab.Servers
    ItemList, is ItemDetails -> IosTab.Items
    MonumentList, is MonumentDetails -> IosTab.Monuments
    Settings -> IosTab.SettingsTab
    else -> null
}

@Composable
internal fun RustHubBottomBar(
    current: IosTab?,
    onSelect: (IosTab) -> Unit,
) {
    NavigationBar {
        IosTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = stringRes(tab.label)) },
                label = { Text(stringRes(tab.label)) },
            )
        }
    }
}
