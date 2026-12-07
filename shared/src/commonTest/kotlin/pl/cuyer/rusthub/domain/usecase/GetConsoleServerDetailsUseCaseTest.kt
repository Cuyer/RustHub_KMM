package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.sync.console.FakeConsoleServerCache
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GetConsoleServerDetailsUseCaseTest {
    private val repository = FakeConsoleServerRepository()
    private val cache = FakeConsoleServerCache()
    private val useCase = GetConsoleServerDetailsUseCase(repository, cache)

    private val cached = server(name = "Cached name")
    private val fresh = server(name = "Fresh name")

    @Test
    fun cachedRowIsEmittedBeforeTheNetworkAnswer() = runTest {
        cache.servers["hash"] = cached
        repository.server = Result.Success(fresh)

        assertEquals(listOf(Result.Success(cached), Result.Success(fresh)), useCase("hash").toList())
    }

    @Test
    fun freshAnswerIsStoredAndEmitted() = runTest {
        repository.server = Result.Success(fresh)

        assertEquals(listOf<Result<ConsoleServer>>(Result.Success(fresh)), useCase("hash").toList())
        assertEquals(listOf(fresh), cache.upserted)
    }

    @Test
    fun notFoundDeletesTheCachedRowAndEmitsTheError() = runTest {
        cache.servers["hash"] = cached
        val gone = NotFoundException("gone")
        repository.server = Result.Error(gone)

        assertEquals(listOf(Result.Success(cached), Result.Error(gone)), useCase("hash").toList())
        assertEquals(listOf("hash"), cache.deleted)
    }

    @Test
    fun networkFailureAfterACachedRowEmitsTheErrorLast() = runTest {
        cache.servers["hash"] = cached
        val offline = IllegalStateException("offline")
        repository.server = Result.Error(offline)

        assertEquals(listOf(Result.Success(cached), Result.Error(offline)), useCase("hash").toList())
        // A failed refresh keeps the row: it is what the screen shows offline.
        assertTrue(cache.deleted.isEmpty())
        assertTrue(cache.upserted.isEmpty())
    }

    private fun server(name: String) = ConsoleServer(hashId = "hash", name = name, platform = ConsolePlatform.PSN)
}
