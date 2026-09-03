package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.Difficulty
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Maps
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.WipeSchedule
import pl.cuyer.rusthub.domain.model.WipeType
import kotlin.time.Instant
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
@Serializable
@Immutable
data class ServerInfoUi(
    val id: Long? = null,
    val name: String? = null,
    val wipe: Instant? = null,
    val ranking: Long? = null,
    val modded: Boolean? = null,
    val playerCount: Long? = null,
    val serverCapacity: Long? = null,
    val mapName: Maps? = null,
    val cycle: Double? = null,
    val serverFlag: Flag? = null,
    val region: Region? = null,
    val maxGroup: Long? = null,
    val difficulty: Difficulty? = null,
    val wipeSchedule: WipeSchedule? = null,
    val isOfficial: Boolean? = null,
    val serverIp: String? = null,
    val mapImage: String? = null,
    val description: String? = null,
    val serverStatus: ServerStatus? = null,
    val wipeType: WipeType? = null,
    val blueprints: Boolean? = null,
    val kits: Boolean? = null,
    val decay: Float? = null,
    val upkeep: Float? = null,
    val rates: Int? = null,
    val seed: Long? = null,
    val mapSize: Int? = null,
    val monuments: Int? = null,
    val averageFps: Long? = null,
    val lastWipe: String? = null,
    val nextWipe: String? = null,
    /**
     * The next wipe as an instant, beside the pre-formatted [nextWipe] string.
     *
     * The wipe hero on server details needs the countdown and the date as separate pieces - the
     * countdown is the figure, the date its caption - and it needs the raw instant to decide
     * whether the wipe is imminent and how far the cycle has run. Re-parsing "12 Sep 2026, 14:00
     * (in 3 days)" back out of [nextWipe] would depend on the locale's date format.
     */
    val nextWipeAt: Instant? = null,
    val nextMapWipe: String? = null,
    val pve: Boolean? = null,
    val website: String? = null,
    val isPremium: Boolean? = null,
    val mapUrl: String? = null,
    val headerImage: String? = null,
    val isFavorite: Boolean? = null,
    val isSubscribed: Boolean? = null
)
