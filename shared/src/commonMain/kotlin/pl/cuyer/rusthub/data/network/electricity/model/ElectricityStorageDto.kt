package pl.cuyer.rusthub.data.network.electricity.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET items/storage`: adaptor containers and every item (thedome `getStorageItems`). */
@Serializable
data class ElectricityStorageResponseDto(
    val containers: List<ElectricityStorageContainerDto> = emptyList(),
    val items: List<ElectricityStorageItemDto> = emptyList(),
)

@Serializable
data class ElectricityStorageContainerDto(
    val id: Long,
    @SerialName("short_name")
    val shortName: String? = null,
    val name: String? = null,
    val image: String? = null,
    val slots: Int? = null,
    @SerialName("adaptor_sockets")
    val adaptorSockets: Int? = null,
)

/** `categories` stays text: a category this version does not know must not fail the list. */
@Serializable
data class ElectricityStorageItemDto(
    val id: Long,
    @SerialName("short_name")
    val shortName: String? = null,
    val name: String? = null,
    val image: String? = null,
    @SerialName("stack_size")
    val stackSize: Int? = null,
    val categories: List<String> = emptyList(),
)
