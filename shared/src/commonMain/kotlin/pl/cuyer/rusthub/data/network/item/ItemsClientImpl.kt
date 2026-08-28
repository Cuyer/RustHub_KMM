package pl.cuyer.rusthub.data.network.item

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.item.mapper.toDomain
import pl.cuyer.rusthub.data.network.item.model.ItemsResponseDto
import pl.cuyer.rusthub.data.network.item.model.ItemDetailsResponseDto
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.data.network.util.parallelMapLimited
import pl.cuyer.rusthub.data.network.util.appendNonNull
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemsResponse
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.toApiValue
import pl.cuyer.rusthub.domain.repository.item.ItemRepository

/**
 * Rows per request for the full-catalog sync.
 *
 * Halved from 100 after production socket timeouts on
 * `/items?page=N&size=100&language=ru`: the stack showed
 * `Http2Stream.takeHeaders`, so the 10 s socket timeout fired waiting for the
 * response *headers* — the backend had not started answering, rather than
 * stalling mid-body. Three of those in flight at once on one HTTP/2 connection
 * timed out together. A smaller page is cheaper for the backend to produce and
 * fits inside the timeout; the extra round trips are pipelined behind
 * [MAX_PAGE_CONCURRENCY] and cost far less than one lost catalog.
 */
private const val PAGE_SIZE = 50
private const val MAX_PAGE_CONCURRENCY = 3

class ItemsClientImpl(
    private val httpClient: HttpClient,
    json: Json
) : ItemRepository, BaseApiResponse(json) {

    override fun getItems(
        page: Int,
        size: Int,
        category: ItemCategory?,
        language: Language,
        searchQuery: String?
    ): Flow<Result<ItemsResponse>> {
        return safeApiCall<ItemsResponseDto> {
            httpClient.get("items") {
                url {
                    appendNonNull("page" to page)
                    appendNonNull("size" to size)
                    appendNonNull("category" to category?.name?.lowercase()?.replaceFirstChar { it.uppercase() })
                    appendNonNull("language" to language.toApiValue())
                    if (!searchQuery.isNullOrBlank()) parameters.append("name", searchQuery)
                }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override suspend fun getItems(language: Language): Result<List<ItemSummary>> {
        val firstPage = when (val res = fetchItemsPage(0, language)) {
            is Result.Success -> res.data.toDomain()
            is Result.Error -> return res
        }

        val items = firstPage.items.toMutableList()

        if (firstPage.totalPages > 1) {
            val pages = try {
                (1 until firstPage.totalPages)
                    .parallelMapLimited(MAX_PAGE_CONCURRENCY) { page ->
                        when (val res = fetchItemsPage(page, language)) {
                            is Result.Success -> page to res.data
                            // Thrown rather than collected so `coroutineScope`
                            // inside parallelMapLimited cancels the sibling
                            // pages. One failed page already loses the whole
                            // batch — the catch below returns the error and
                            // keeps none of it — so without this a 20-page
                            // catalog on a bad network spends every remaining
                            // page's full timeout-and-retry budget producing
                            // something nothing will read.
                            is Result.Error -> throw PageFetchException(res.exception)
                        }
                    }
            } catch (e: PageFetchException) {
                return Result.Error(e.failure)
            }

            pages.sortedBy { it.first }.forEach { (_, dto) ->
                items += dto.toDomain().items
            }
        }

        return Result.Success(items)
    }

    override fun getItemDetails(id: Long, language: Language): Flow<Result<RustItem>> {
        return safeApiCall<ItemDetailsResponseDto> {
            httpClient.get("items/details") {
                url {
                    appendNonNull("id" to id)
                    appendNonNull("language" to language.toApiValue())
                }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.item.toDomain())
                is Result.Error -> result
            }
        }
    }

    private suspend fun fetchItemsPage(page: Int, language: Language): Result<ItemsResponseDto> {
        return safeApiCall<ItemsResponseDto> {
            httpClient.get("items") {
                url {
                    parameters.append("page", page.toString())
                    parameters.append("size", PAGE_SIZE.toString())
                    appendNonNull("language" to language.toApiValue())
                }
            }
        }.first()
    }
}

/**
 * Carries a page failure out of [parallelMapLimited] so the remaining pages are
 * cancelled instead of running to completion. Never escapes
 * [ItemsClientImpl.getItems], which unwraps it back into a [Result.Error].
 */
private class PageFetchException(val failure: Throwable) : Exception(failure)
