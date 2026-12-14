package pl.cuyer.rusthub.data.network.electricity.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.data.network.item.model.ItemIoDto

/** `GET items/io`: every item with ports, in one unpaged response (thedome `getIoItems`). */
@Serializable
data class ElectricityCatalogResponseDto(
    val items: List<ElectricityCatalogItemDto> = emptyList(),
)

/**
 * One catalog row. The response also carries `categories`, which the planner ignores: its
 * palette groups come from the engine (spec §4), not from Rust's item categories.
 */
@Serializable
data class ElectricityCatalogItemDto(
    val id: Long,
    @SerialName("short_name")
    val shortName: String? = null,
    val name: String? = null,
    val image: String? = null,
    val io: ItemIoDto? = null,
)
