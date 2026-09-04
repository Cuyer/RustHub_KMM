package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Container capacity and access rules. An object rather than a list — an item
 * either is a container or it is not.
 */
@Serializable
data class ItemStorageDto(
    val slots: Int? = null,
    val lockable: Boolean? = null,
    @SerialName("storage_monitor") val storageMonitor: Boolean? = null,
    @SerialName("storage_adaptor") val storageAdaptor: Boolean? = null,
    @SerialName("adaptor_sockets") val adaptorSockets: Int? = null,
    @SerialName("build_privilege") val buildPrivilege: Boolean? = null,
    @SerialName("loot_dropped_percent") val lootDroppedPercent: Double? = null,
)
