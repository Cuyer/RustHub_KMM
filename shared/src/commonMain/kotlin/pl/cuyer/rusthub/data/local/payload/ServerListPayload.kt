package pl.cuyer.rusthub.data.local.payload

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.Difficulty
import pl.cuyer.rusthub.domain.model.Maps
import pl.cuyer.rusthub.domain.model.WipeSchedule
import pl.cuyer.rusthub.domain.model.WipeType

/**
 * Pola serwera używane przy renderowaniu wiersza listy / mapowaniu na
 * [pl.cuyer.rusthub.presentation.model.ServerListItemUi].
 *
 * Trzymane jako jeden blob JSON w kolumnie `serverEntity.list_payload` —
 * dzięki temu paged query nie musi czytać `detail_payload`, a dodanie nowego
 * pola nie wymaga zmian schematu/migracji.
 *
 * Wartości czasu (wipe) trzymamy w formacie ISO-8601, parsowanie do
 * [kotlin.time.Instant] odbywa się leniwie przy mapowaniu na `ServerInfo`.
 */
@Serializable
data class ServerListPayload(
    val wipe: String? = null,
    val ranking: Long? = null,
    val modded: Boolean? = null,
    val playerCount: Long? = null,
    val serverCapacity: Long? = null,
    val mapName: Maps? = null,
    val cycle: Double? = null,
    val isOfficial: Boolean? = null,
    val difficulty: Difficulty? = null,
    val wipeSchedule: WipeSchedule? = null,
    val wipeType: WipeType? = null,
)
