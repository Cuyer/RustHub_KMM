package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.Flag

@Immutable
data class ServerListItemUi(
    val id: Long? = null,
    val name: String = "",
    val serverIp: String? = null,
    val flag: Flag? = null,
    val isOnline: Boolean = false,
    val labels: ImmutableList<String> = persistentListOf(),
    val details: ImmutableList<DetailUi> = persistentListOf(),
    val isFavourite: Boolean = false,
    val isSubscribed: Boolean = false
)
