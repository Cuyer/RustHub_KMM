package pl.cuyer.rusthub.presentation.features.monument

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class MonumentState(
    val isRefreshing: Boolean = true,
    val searchQueries: List<SearchQueryUi> = emptyList(),
    val selectedType: MonumentType? = null,
    val syncState: MonumentSyncState = MonumentSyncState.DONE,
    val query: String = "",
    val showAds: Boolean = false,
    val inlineAdInsertAfter: Int = 1,
)
