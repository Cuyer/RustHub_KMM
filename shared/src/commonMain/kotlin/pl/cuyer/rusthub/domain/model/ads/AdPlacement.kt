package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
enum class AdPlacement(
    val analyticsName: String
) {
    SERVER_LIST("server_list"),
    ITEM_LIST("item_list"),
    MONUMENT_LIST("monument_list"),
    SERVER_DETAILS("server_details"),
    ITEM_DETAILS("item_details"),
    MONUMENT_DETAILS("monument_details"),
}
