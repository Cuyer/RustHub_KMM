package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.andSwitch
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.waterPump
import pl.cuyer.rusthub.domain.model.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ElectricityCatalogUseCasesTest {
    private val cache = FakeCatalogDataSource(listOf(andSwitch))

    private fun refresh(repository: FakeCatalogRepository) = RefreshElectricityCatalogUseCase(
        repository,
        cache,
        RefreshElectricityStorageCatalogUseCase(repository, FakeStorageCatalogDataSource()),
    )

    @Test
    fun `refresh asks in English for Polish`() = runBlocking {
        val repository = FakeCatalogRepository(Result.Success(listOf(waterPump)))

        refresh(repository)(Language.POLISH)

        assertEquals(listOf(Language.ENGLISH), repository.asked)
    }

    @Test
    fun `refresh replaces the cache with the download`() = runBlocking {
        val repository = FakeCatalogRepository(Result.Success(listOf(waterPump)))

        val result = refresh(repository)(Language.ENGLISH)

        assertEquals(Result.Success(Unit), result)
        assertEquals(listOf(waterPump), cache.cached)
    }

    @Test
    fun `an empty download leaves the cache alone`() = runBlocking {
        val repository = FakeCatalogRepository(Result.Success(emptyList()))

        val result = refresh(repository)(Language.ENGLISH)

        assertIs<Result.Error>(result)
        assertEquals(listOf(andSwitch), cache.cached)
    }

    @Test
    fun `a failed download leaves the cache alone`() = runBlocking {
        val failure = Result.Error(IllegalStateException("offline"))
        val repository = FakeCatalogRepository(failure)

        val result = refresh(repository)(Language.ENGLISH)

        assertEquals(failure, result)
        assertEquals(listOf(andSwitch), cache.cached)
    }
}
