package pl.cuyer.rusthub.presentation.features.item

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.presentation.model.DetailUi

@Immutable
data class ItemDetailsState(
    val item: RustItem? = null,
    val isLoading: Boolean = true,
    val id: Long? = null,
    val name: String? = null,
    val tableRecipeDetails: ImmutableList<DetailUi> = persistentListOf(),
)
