package pl.cuyer.rusthub.presentation.features.item

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class ItemState(
    val searchQueries: ImmutableList<SearchQueryUi> = persistentListOf(),
    val selectedCategory: ItemCategory? = null,
    val language: Language = Language.ENGLISH,
    val isRefreshing: Boolean = false,
    /** Bumped to ask the screen to call refresh() on its LazyPagingItems. */
    val refreshTick: Int = 0,
    val isConnected: Boolean = true,
    val query: String = "",
    val scrollToIndex: Int? = null,
)
