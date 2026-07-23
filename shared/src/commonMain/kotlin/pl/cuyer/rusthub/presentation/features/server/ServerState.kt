package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class ServerState(
    val filters: FilterUi? = null,
    val searchQueries: ImmutableList<SearchQueryUi> = persistentListOf(),
    val selectedFilter: ServerFilter = ServerFilter.ALL,
    val activeFiltersCount: Int = 0,
    val isLoadingFilters: Boolean = true,
    val isRefreshing: Boolean = false,
    val query: String = "",
    val isConnected: Boolean = true,
    val scrollToIndex: Int? = null,
    val resultCount: Int? = null,
)
