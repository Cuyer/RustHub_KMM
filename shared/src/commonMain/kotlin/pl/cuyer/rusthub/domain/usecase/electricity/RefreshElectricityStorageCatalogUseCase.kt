package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityStorageCatalogDataSource

/**
 * Downloads the industrial parts' containers and items and swaps the offline copy for them.
 * Polish asks for English, as the io refresh does. A download with an empty list keeps the
 * old copy and is an error.
 */
class RefreshElectricityStorageCatalogUseCase(
    private val repository: ElectricityCatalogRepository,
    private val dataSource: ElectricityStorageCatalogDataSource,
) {
    suspend operator fun invoke(language: Language): Result<Unit> {
        val apiLanguage = if (language == Language.POLISH) Language.ENGLISH else language
        return when (val result = repository.getStorageCatalog(apiLanguage).first()) {
            is Result.Error -> result
            is Result.Success -> if (result.data.isEmpty) {
                Result.Error(IllegalStateException("The electricity storage lists came back empty"))
            } else {
                dataSource.replaceStorage(result.data)
                Result.Success(Unit)
            }
        }
    }
}
