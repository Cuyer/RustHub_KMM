package pl.cuyer.rusthub.domain.repository.item

import pl.cuyer.rusthub.domain.model.Language

interface ItemCatalogSyncCoordinator {
    suspend fun refresh(language: Language, force: Boolean = false)
}
