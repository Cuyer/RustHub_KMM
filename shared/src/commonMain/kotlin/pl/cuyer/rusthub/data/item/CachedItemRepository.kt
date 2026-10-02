package pl.cuyer.rusthub.data.item

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.InternalServerErrorException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDetailsCacheDataSource
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * Refreshes online on every open. An offline visit or a temporary network failure may use the
 * last complete page, in the same language, without making authentication failures look successful.
 * Catalogue paging continues to use the existing remote mediator unchanged.
 */
class CachedItemRepository(
    private val remote: ItemRepository,
    private val cache: ItemDetailsCacheDataSource,
    private val isConnected: Flow<Boolean>,
) : ItemRepository by remote {
    override fun getItemDetails(id: Long, language: Language): Flow<Result<RustItem>> = flow {
        // The API has no Polish reference translation; share the English cache just as the
        // item-details use case and monument sync do, rather than creating misleading copies.
        val contentLanguage = if (language == Language.POLISH) Language.ENGLISH else language
        val explicitlyOffline = withTimeoutOrNull(500L) {
            isConnected.catch { error ->
                error.rethrowIfCancellation()
                emit(true) // An unavailable connectivity probe must not block a real request.
            }.firstOrNull()
        } == false
        if (explicitlyOffline) {
            cache.get(id, contentLanguage)?.let { cached ->
                emit(Result.Success(cached))
                return@flow
            }
        }

        remote.getItemDetails(id, contentLanguage)
            .catch { error ->
                error.rethrowIfCancellation()
                emit(Result.Error(error))
            }
            .collect { result ->
                when (result) {
                    is Result.Success -> {
                        cache.put(id, contentLanguage, result.data)
                        emit(result)
                    }
                    is Result.Error -> {
                        val cached = if (result.exception.allowsOfflineDetails()) {
                            cache.get(id, contentLanguage)
                        } else {
                            null
                        }
                        emit(cached?.let { Result.Success(it) } ?: result)
                    }
                }
            }
    }
}

private fun Throwable.allowsOfflineDetails(): Boolean =
    this is ConnectivityException || this is ServiceUnavailableException ||
        this is InternalServerErrorException
