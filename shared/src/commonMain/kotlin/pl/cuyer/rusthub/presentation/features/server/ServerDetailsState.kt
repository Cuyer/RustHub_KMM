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
    /** The first-follow "Get the wipe alert" sheet, while it is up. */
    val wipeAlertPrompt: WipeAlertPrompt? = null,
    val showMap: Boolean = false,
    val isConnected: Boolean = true,
    val sections: ServerDetailsSectionsUi = ServerDetailsSectionsUi()
)

@Immutable
data class ServerDetailsSectionsUi(
    val wipeHero: ServerWipeHeroUi? = null,
    val generalInfo: ServerGeneralInfoSectionUi? = null,
    val settings: ServerDetailSectionUi? = null,
    val description: ServerDescriptionSectionUi? = null,
    val mapInfo: ServerMapInfoSectionUi? = null,
)

/**
 * The two facts a reader opens a server for, promoted out of the grid.
 *
 * Next wipe used to be the seventh of eleven identical cells and the player count existed only
 * inside the top bar's subtitle, which scrolls away with the bar. Both are answered here, once,
 * at full weight - and the cells they duplicate are dropped from the general-info grid so the
 * page never states the same fact twice at the same weight.
 *
 * Everything is pre-formatted in the view model so both platform hosts render identical strings
 * and neither needs date-formatting logic. Every field is independently nullable: a server with
 * no wipe schedule still gets the players half, and a server the API has no player count for
 * still gets the wipe half.
 */
@Immutable
data class ServerWipeHeroUi(
    /** "Next wipe", the eyebrow over [wipeValue]. */
    val wipeLabel: String,
    /** The countdown, e.g. "in 3 days" - the figure of the left half. */
    val wipeValue: String? = null,
    /** The wipe's calendar date, caption under [wipeValue]. */
    val wipeDate: String? = null,
    /**
     * Inside the last day before the wipe, when the hero escalates to the wipe accent. Mirrors
     * `ForceWipeUi.isImminent` so the two wipe surfaces in the app escalate at the same moment.
     */
    val isWipeImminent: Boolean = false,
    /** "Players". */
    val playersLabel: String,
    /** "134/200", or just "134" when the API reports no capacity. */
    val playersValue: String? = null,
    /** "Online" / "Offline", caption under [playersValue]. */
    val statusLabel: String? = null,
    val statusTone: ServerDetailValueTone = ServerDetailValueTone.DEFAULT,
    /** "Cycle", the eyebrow over the cycle rail. */
    val cycleLabel: String,
    /** How far through the current wipe cycle we are, `0f..1f`, or null when unknown. */
    val cycleProgress: Float? = null,
) {
    /** Nothing to promote means no hero: the sections below already carry whatever is known. */
    fun hasContent(): Boolean = wipeValue != null || playersValue != null
}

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
