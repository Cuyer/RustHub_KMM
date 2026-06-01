package pl.cuyer.rusthub.presentation.features.server

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import androidx.compose.runtime.Immutable

@Immutable
data class ServerDetailsState(
    val details: ServerInfoUi? = null,
    val isLoading: Boolean = true,
    val serverId: Long? = null,
    val serverName: String? = null,
    val showNotificationInfo: Boolean = false,
    val showMap: Boolean = false,
    val isConnected: Boolean = true,
    val sections: ServerDetailsSectionsUi = ServerDetailsSectionsUi()
)

@Immutable
data class ServerDetailsSectionsUi(
    val generalInfo: ServerGeneralInfoSectionUi? = null,
    val settings: ServerDetailSectionUi? = null,
    val description: ServerDescriptionSectionUi? = null,
    val mapInfo: ServerMapInfoSectionUi? = null,
)

@Immutable
enum class ServerDetailValueTone {
    DEFAULT,
    SUCCESS,
    ERROR
}

@Immutable
data class ServerDetailCellUi(
    val label: String,
    val value: String,
    val tone: ServerDetailValueTone = ServerDetailValueTone.DEFAULT,
    val flag: Flag? = null,
)

@Immutable
data class ServerLinkUi(
    val label: String,
    val website: String,
    val alias: String? = null,
)

@Immutable
data class ServerGeneralInfoSectionUi(
    val title: String,
    val headerImage: String? = null,
    val cells: ImmutableList<ServerDetailCellUi> = persistentListOf(),
    val ipAddress: String? = null,
    val website: ServerLinkUi? = null,
)

@Immutable
data class ServerDetailSectionUi(
    val title: String,
    val cells: ImmutableList<ServerDetailCellUi> = persistentListOf(),
)

@Immutable
data class ServerDescriptionSectionUi(
    val title: String,
    val html: String,
)

@Immutable
data class ServerMapInfoSectionUi(
    val title: String,
    val cells: ImmutableList<ServerDetailCellUi> = persistentListOf(),
    val mapUrl: ServerLinkUi? = null,
    val mapImage: String? = null,
)
