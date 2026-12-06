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
    /** Marked Verified in Rust's server browser; drawn as its own badge, not a label. */
    val isVerified: Boolean = false,
    val labels: ImmutableList<String> = persistentListOf(),
    val details: ImmutableList<DetailUi> = persistentListOf(),
    val isFavourite: Boolean = false,
    val isSubscribed: Boolean = false
)
