package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ServerQuery(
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
    val filter: ServerFilter = ServerFilter.ALL)