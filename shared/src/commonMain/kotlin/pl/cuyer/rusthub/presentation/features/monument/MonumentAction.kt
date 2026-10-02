package pl.cuyer.rusthub.presentation.features.monument

import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentType

sealed interface MonumentAction {
    data class OnMonumentClick(val slug: String) : MonumentAction
    data class OnSearch(val query: String) : MonumentAction
    data class OnTypeChange(val type: MonumentType?) : MonumentAction
    data class OnLanguageChange(val language: Language) : MonumentAction
    data object OnRefresh : MonumentAction
    data object OnForeground : MonumentAction
    data class OnError(val exception: Throwable) : MonumentAction
    data object OnClearSearchQuery : MonumentAction
    data object DeleteSearchQueries : MonumentAction
    data class DeleteSearchQueryByQuery(val query: String) : MonumentAction
    data object OnScrollConsumed : MonumentAction
}
