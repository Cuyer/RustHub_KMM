@file:UseSerializers(ImmutableListSerializer::class)

package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import pl.cuyer.rusthub.domain.serialization.ImmutableListSerializer

@Serializable
@Immutable
data class Raid(
    val id: String,
    val name: String,
    val dateTime: LocalDateTime,
    val steamIds: ImmutableList<String>,
    val description: String?,
    val raidStartReminderEnabled: Boolean = false,
    val presenceOfflineToOnlineEnabled: Boolean = false,
    val presenceOnlineToOfflineEnabled: Boolean = false,
)
