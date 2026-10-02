package pl.cuyer.rusthub.data.item

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.local.item.encodeItemDetailsCache
import pl.cuyer.rusthub.domain.exception.ForbiddenException
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.exception.UnauthorizedException
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemsResponse
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDetailsCacheDataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CachedItemRepositoryTest {
    private val milk = RustItem(id = 7, name = "Milk", language = Language.ENGLISH)

    @Test
    fun openingOnlineSavesDetailsForAnOfflineVisitAfterRepositoryRecreation() = runBlocking {
        val cache = StoredCache()
        val remote = Remote(Result.Success(milk))
        val online = CachedItemRepository(remote, cache, flowOf(true))
        assertEquals(milk, online.getItemDetails(7, Language.ENGLISH).single().item())

        val unavailable = Remote(Result.Error(NetworkUnavailableException("offline")))
        val offline = CachedItemRepository(unavailable, cache, flowOf(false))
        assertEquals(milk, offline.getItemDetails(7, Language.ENGLISH).single().item())
        assertEquals(1, remote.calls.size)
        assertTrue(unavailable.calls.isEmpty(), "offline cache hit must not wait for HTTP timeout")
    }

    @Test
    fun anOnlineVisitRefreshesTheCachedPage() = runBlocking {
        val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
        val updated = milk.copy(description = "Updated after the monthly patch")
        val remote = Remote(Result.Success(updated))
        val repository = CachedItemRepository(remote, cache, flowOf(true))

        assertEquals(updated, repository.getItemDetails(7, Language.ENGLISH).single().item())
        assertEquals(updated, cache.get(7, Language.ENGLISH))
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun connectivityTimeoutAndKnownServiceOutagesUseTheSameLanguageCache() = runBlocking {
        for (error in listOf(
            NetworkUnavailableException("lost network"),
            TimeoutException("timed out"),
            ServiceUnavailableException("temporarily unavailable"),
        )) {
            val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
            val repository = CachedItemRepository(Remote(Result.Error(error)), cache, flowOf(true))

            assertEquals(milk, repository.getItemDetails(7, Language.ENGLISH).single().item())
        }
    }

    @Test
    fun authorizationNotFoundAndUnexpectedFailuresAreNeverDisguisedByCache() = runBlocking {
        for (error in listOf(
            UnauthorizedException("expired session"),
            ForbiddenException("access denied"),
            NotFoundException("removed item"),
            IllegalStateException("broken parser"),
        )) {
            val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
            val repository = CachedItemRepository(Remote(Result.Error(error)), cache, flowOf(true))

            val result = repository.getItemDetails(7, Language.ENGLISH).single()
            assertSame(error, assertIs<Result.Error>(result).exception)
            assertEquals(0, cache.readCount)
        }
    }

    @Test
    fun aMissingTranslationNeverFallsBackToAnotherLanguage() = runBlocking {
        val error = NetworkUnavailableException("offline")
        val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
        val repository = CachedItemRepository(Remote(Result.Error(error)), cache, flowOf(false))

        val result = repository.getItemDetails(7, Language.GERMAN).single()
        assertSame(error, assertIs<Result.Error>(result).exception)
    }

    @Test
    fun polishUsesTheApisEnglishFallbackWithoutCreatingDuplicateCacheEntries() = runBlocking {
        val cache = StoredCache()
        val remote = Remote(Result.Success(milk))
        val online = CachedItemRepository(remote, cache, flowOf(true))
        online.getItemDetails(7, Language.POLISH).single()

        assertEquals(listOf(7L to Language.ENGLISH), remote.calls)
        val offline = CachedItemRepository(remote, cache, flowOf(false))
        assertEquals(milk, offline.getItemDetails(7, Language.POLISH).single().item())
        assertEquals(1, remote.calls.size)
        assertEquals(setOf(7L to Language.ENGLISH), cache.payloads.keys)
    }

    @Test
    fun independentLanguageVariantsRemainAvailable() = runBlocking {
        val german = milk.copy(name = "Milch", language = Language.GERMAN)
        val cache = StoredCache().apply {
            put(7, Language.ENGLISH, milk)
            put(7, Language.GERMAN, german)
        }
        val repository = CachedItemRepository(Remote(Result.Success(milk)), cache, flowOf(false))

        assertEquals(milk, repository.getItemDetails(7, Language.ENGLISH).single().item())
        assertEquals(german, repository.getItemDetails(7, Language.GERMAN).single().item())
    }

    @Test
    fun aFalseConnectivityProbeDoesNotPreventLoadingAnUncachedItem() = runBlocking {
        val remote = Remote(Result.Success(milk))
        val repository = CachedItemRepository(remote, StoredCache(), flowOf(false))

        assertEquals(milk, repository.getItemDetails(7, Language.ENGLISH).single().item())
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun cancellationIsPropagatedInsteadOfReturningCachedData() = runBlocking {
        val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
        val remote = Remote(Result.Success(milk)).apply {
            thrown = CancellationException("navigation changed")
        }
        val repository = CachedItemRepository(remote, cache, flowOf(true))

        assertFailsWith<CancellationException> {
            repository.getItemDetails(7, Language.ENGLISH).single()
        }
        assertEquals(0, cache.readCount)
    }

    @Test
    fun anUnwrappedConnectivityExceptionStillFallsBack() = runBlocking {
        val cache = StoredCache().apply { put(7, Language.ENGLISH, milk) }
        val remote = Remote(Result.Success(milk)).apply {
            thrown = NetworkUnavailableException("connection lost")
        }
        val repository = CachedItemRepository(remote, cache, flowOf(true))

        assertEquals(milk, repository.getItemDetails(7, Language.ENGLISH).single().item())
    }

    private fun Result<RustItem>.item(): RustItem = assertIs<Result.Success<RustItem>>(this).data

    private class Remote(var result: Result<RustItem>) : ItemRepository {
        val calls = mutableListOf<Pair<Long, Language>>()
        var thrown: Throwable? = null

        override fun getItemDetails(id: Long, language: Language): Flow<Result<RustItem>> = flow {
            calls += id to language
            thrown?.let { throw it }
            emit(result)
        }

        override fun getItems(
            page: Int,
            size: Int,
            category: ItemCategory?,
            language: Language,
            searchQuery: String?,
        ): Flow<Result<ItemsResponse>> = error("details must not download the catalogue")
    }

    private class StoredCache : ItemDetailsCacheDataSource {
        val payloads = mutableMapOf<Pair<Long, Language>, String>()
        var readCount = 0

        override suspend fun get(id: Long, language: Language): RustItem? {
            readCount += 1
            return payloads[id to language]?.let { Json.decodeFromString<RustItem>(it) }
        }

        override suspend fun put(id: Long, language: Language, item: RustItem) {
            item.encodeItemDetailsCache(id, language, Json)?.let { payloads[id to language] = it }
        }
    }
}
