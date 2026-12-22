package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ServerQuery(
    /** Only servers ranked this high or better. It narrows browsing: see [asRequestedFor]. */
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
    /**
     * Only servers Rust's browser marks Verified (`rust_premium` upstream; the
     * backend's `verified` param). Independent of [official] and [modded].
     */
    val verified: Boolean? = null,
    /**
     * Sort keys in priority order, sent as repeated `order` params. Empty means
     * the backend default (last wipe, descending). [Order.WIPE] and
     * [Order.NEXT_WIPE] never appear together — the sheet enforces it.
     */
    val orders: List<Order> = emptyList(),
    val filter: ServerFilter = ServerFilter.ALL,
) {
    companion object {
        /** What the list opens on and a reset returns to: the top 500, latest wipe first. */
        val Default = ServerQuery(ranking = 500)
    }
}

/**
 * These filters as the server list sends them. The ranking cap is for browsing every server, so it
 * never hides one the player follows. A search by name lifts it too, unless the player picked a cap
 * other than the one the list opens on.
 */
fun ServerQuery.asRequestedFor(searchQuery: String?): ServerQuery {
    val isDefaultCapOverSearch =
        ranking == ServerQuery.Default.ranking && !searchQuery.isNullOrBlank()
    return if (filter != ServerFilter.ALL || isDefaultCapOverSearch) copy(ranking = null) else this
}
