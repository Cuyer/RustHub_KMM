@file:UseSerializers(ImmutableListSerializer::class)

package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import pl.cuyer.rusthub.domain.serialization.ImmutableListSerializer


@Serializable
@Immutable
data class ItemSummary(
    val id: Long,
    val name: String? = null,
    @SerialName("short_name")
    val shortName: String? = null,
    val image: String? = null,
    val categories: ImmutableList<ItemCategory> = persistentListOf(),
    val description: String? = null
)
