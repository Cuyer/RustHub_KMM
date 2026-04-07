package pl.cuyer.rusthub.data.sync.item

import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.isFresh
import pl.cuyer.rusthub.domain.repository.item.ItemCatalogSyncCoordinator
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import pl.cuyer.rusthub.util.KeyedSingleFlightRunner
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class ItemCatalogSyncCoordinatorImpl(
    private val repository: ItemRepository,
    private val dataSource: ItemDataSource
) : ItemCatalogSyncCoordinator {
    private val runner = KeyedSingleFlightRunner<Unit>()

    override suspend fun refresh(language: Language, force: Boolean) {
        val normalizedLanguage = language.apiLanguage()
        runner.run("items:${normalizedLanguage.name}") {
            val metadata = dataSource.getSyncMetadata(normalizedLanguage)
            val isEmpty = dataSource.isEmpty(normalizedLanguage)
            val now = Clock.System.now()
            if (!force && !isEmpty && metadata != null && metadata.isFresh(24.hours, now)) {
                return@run
            }

            dataSource.markSyncing(normalizedLanguage)
            when (val result = repository.getItems(normalizedLanguage)) {
                is Result.Success -> dataSource.replaceItems(result.data, normalizedLanguage, now)
                is Result.Error -> {
                    dataSource.markFailed(normalizedLanguage)
                    throw result.exception
                }
            }
        }
    }
}

private fun Language.apiLanguage(): Language {
    return if (this == Language.POLISH) Language.ENGLISH else this
}
