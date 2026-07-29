package pl.cuyer.rusthub.presentation.features.monument

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class MonumentState(
    val isRefreshing: Boolean = false,
    val searchQueries: ImmutableList<SearchQueryUi> = persistentListOf(),
    val selectedType: MonumentType? = null,
    val language: Language = Language.ENGLISH,
    val syncState: MonumentSyncState = MonumentSyncState.DONE,
    val query: String = "",
    val scrollToIndex: Int? = null,
)
