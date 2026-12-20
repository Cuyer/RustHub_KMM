package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource

/**
 * Downloads the catalog and swaps the offline copy for it (spec §1). Polish asks for English,
 * since the API has no Polish catalog. An empty download keeps the old copy and is an error:
 * an empty catalog would turn every saved element into an unknown one.
 *
 * After a successful swap it refreshes the industrial storage lists too and ignores how that
 * went: the planner works without them, and only the industrial parts wait for them.
 */
class RefreshElectricityCatalogUseCase(
    private val repository: ElectricityCatalogRepository,
    private val dataSource: ElectricityCatalogDataSource,
    private val refreshStorage: RefreshElectricityStorageCatalogUseCase,
) {
    suspend operator fun invoke(language: Language): Result<Unit> {
        val apiLanguage = if (language == Language.POLISH) Language.ENGLISH else language
        return when (val result = repository.getCatalog(apiLanguage).first()) {
            is Result.Error -> result
            is Result.Success -> if (result.data.isEmpty()) {
                Result.Error(IllegalStateException("The electricity catalog came back empty"))
            } else {
                dataSource.replaceCatalog(result.data)
                refreshStorage(language)
                Result.Success(Unit)
            }
        }
    }
}
