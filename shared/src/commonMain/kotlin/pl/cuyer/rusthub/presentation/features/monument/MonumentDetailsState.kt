package pl.cuyer.rusthub.presentation.features.monument

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.presentation.model.DetailUi

@Immutable
data class MonumentDetailsState(
    val monument: Monument? = null,
    val isLoading: Boolean = true,
    val slug: String? = null,
    val attributeDetails: ImmutableList<DetailUi> = persistentListOf(),
)
