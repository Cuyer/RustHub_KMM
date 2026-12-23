package pl.cuyer.rusthub.data.local.payload

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.Difficulty
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Maps
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.WipeSchedule

/**
 * Stan ekranu filtrów (`ServerQuery`) zapisywany jako jeden blob JSON w
 * `filtersEntity.payload`. Cały rekord jest niezmiennie czytany "po `id`",
 * nigdy nie filtrowany po polach — pełnoprawne kolumny z 7 EnumColumnAdapter
 * były zwykłą pamięcią pod blob.
 */
@Serializable
data class FiltersPayload(
    val wipe: String? = null,
    val ranking: Long? = null,
    val modded: Boolean? = null,
    val playerCount: Long? = null,
    val map: Maps? = null,
    val flag: Flag? = null,
    val region: Region? = null,
    val groupLimit: Long? = null,
    val difficulty: Difficulty? = null,
    val wipeSchedule: WipeSchedule? = null,
    val official: Boolean? = null,
    val verified: Boolean? = null,
    /**
     * Legacy single sort written by builds predating multi-sort. Read-only:
     * new payloads write [orders] instead. Nullable so "never chosen" (old
     * builds omitted their WIPE default) stays distinguishable from a choice.
     */
    val order: Order? = null,
    val orders: List<Order>? = null,
    val filter: ServerFilter = ServerFilter.ALL,
    /** Which defaults the row was saved under; 0 (absent) is from before the top 500 opened it. */
    val defaultsVersion: Int = 0,
)
