package pl.cuyer.rusthub.data.network.electricity

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.electricity.mapper.toComponents
import pl.cuyer.rusthub.data.network.electricity.mapper.toStorageCatalog
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityCatalogResponseDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageResponseDto
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.data.network.util.appendNonNull
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.toApiValue
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository

class ElectricityCatalogClientImpl(
    private val httpClient: HttpClient,
    json: Json,
) : ElectricityCatalogRepository, BaseApiResponse(json) {

    override fun getCatalog(language: Language): Flow<Result<List<ElectricityComponent>>> {
        return safeApiCall<ElectricityCatalogResponseDto> {
            httpClient.get("items/io") {
                url { appendNonNull("language" to language.toApiValue()) }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toComponents())
                is Result.Error -> result
            }
        }
    }

    override fun getStorageCatalog(language: Language): Flow<Result<StorageCatalog>> {
        return safeApiCall<ElectricityStorageResponseDto> {
            httpClient.get("items/storage") {
                url { appendNonNull("language" to language.toApiValue()) }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toStorageCatalog())
                is Result.Error -> result
            }
        }
    }
}
