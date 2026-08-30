package pl.cuyer.rusthub.presentation.features.item

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.Language

@Immutable
sealed interface ItemAction {
    @Immutable
    data class OnItemClick(val id: Long, val name: String, val image: String? = null) : ItemAction
    @Immutable
    data class OnSearch(val query: String) : ItemAction
    @Immutable
    data class OnCategoryChange(val category: ItemCategory?) : ItemAction
    @Immutable
    data class OnLanguageChange(val language: Language) : ItemAction
    @Immutable
    data object OnRefresh : ItemAction

    /** Paging refresh finished; error is non-null when it failed. */
    data class OnRefreshSettled(val error: Throwable?) : ItemAction
    @Immutable
    data class OnError(val exception: Throwable) : ItemAction
    @Immutable
    data object OnClearSearchQuery : ItemAction
    @Immutable
    data object DeleteSearchQueries : ItemAction
    @Immutable
    data class DeleteSearchQueryByQuery(val query: String) : ItemAction
    @Immutable
    data object OnScrollConsumed : ItemAction
}
